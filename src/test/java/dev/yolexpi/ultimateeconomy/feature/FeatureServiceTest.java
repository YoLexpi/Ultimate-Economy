package dev.yolexpi.ultimateeconomy.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.yolexpi.ultimateeconomy.message.Messages;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureServiceTest {
    @TempDir
    Path tempDir;

    private FeatureStateStore store;
    private RecordingRegistrar registrar;
    private Messages messages;
    private FeatureService service;
    private Logger logger;

    @BeforeEach
    void setUp() {
        logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        store = new FeatureStateStore(tempDir, logger);
        messages = new Messages(tempDir, logger);
        registrar = new RecordingRegistrar();
        service = new FeatureService(store, registrar, messages, logger);
    }

    private static FeatureCommand command(String name) {
        return command(name, null);
    }

    private static FeatureCommand command(String name, String permission) {
        return new FeatureCommand() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String permission() {
                return permission;
            }

            @Override
            public void execute(CommandSender sender, String label, String[] args) {
            }
        };
    }

    private static Feature feature(String id, FeatureCommand... commands) {
        Feature.Builder builder = Feature.builder(id, "Test Feature", "A short description.", Material.CHEST);
        for (FeatureCommand command : commands) {
            builder.command(command);
        }
        return builder.build();
    }

    private static Set<String> permissions(String... nodes) {
        return Set.of(nodes);
    }

    @Test
    void registerEnabledFeatureRegistersCommandsAndPersists() throws Exception {
        Feature shop = feature("shop-feature", command("shop"));

        service.register(shop);

        assertEquals(List.of("shop"), registrar.registered);
        assertTrue(registrar.unregistered.isEmpty());
        assertEquals(FeatureState.ENABLED, service.getState("shop-feature"));
        assertEquals(List.of(shop), service.getFeatures());
        assertEquals(1, registrar.syncCount);
        assertEquals(java.util.Map.of("shop-feature", FeatureState.ENABLED), store.load());
    }

    @Test
    void maintenanceKeepsCommandsAndBlocksPlayersUnlessBypassed() {
        Feature feature = feature("shop-feature", command("shop"));
        service.register(feature);
        int syncsBefore = registrar.syncCount;

        FeatureState state = service.setState("shop-feature", FeatureState.MAINTENANCE);

        assertEquals(FeatureState.MAINTENANCE, state);
        assertEquals(List.of("shop"), registrar.registered);
        assertTrue(registrar.unregistered.isEmpty());
        assertEquals(syncsBefore + 1, registrar.syncCount);

        FeatureCommand command = feature.commands().get(0);
        assertEquals(FeatureService.Access.MAINTENANCE,
                service.checkAccess(feature, command, permissions("unrelated.permission")::contains));
        assertEquals(FeatureService.Access.ALLOWED,
                service.checkAccess(feature, command, permissions("ultimateeconomy.admin")::contains));
        assertEquals(FeatureService.Access.ALLOWED,
                service.checkAccess(feature, command, permissions("ultimateeconomy.maintenance.bypass")::contains));
        assertEquals(FeatureService.Access.ALLOWED,
                service.checkAccess(feature, command, permissions("ultimateeconomy.maintenance.bypass.shop-feature")::contains));
    }

    @Test
    void disableRemovesCommandsAndEnableRestoresThem() {
        Feature feature = feature("shop-feature", command("shop"));
        service.register(feature);

        service.setState("shop-feature", FeatureState.DISABLED);

        assertEquals(List.of("shop-feature"), registrar.unregistered);
        assertEquals(FeatureService.Access.DISABLED,
                service.checkAccess(feature, feature.commands().get(0), permissions("ultimateeconomy.admin")::contains));

        service.setState("shop-feature", FeatureState.ENABLED);

        assertEquals(2, registrar.registered.size());
        assertEquals("shop", registrar.registered.get(1));
        assertEquals(FeatureService.Access.ALLOWED,
                service.checkAccess(feature, feature.commands().get(0), permissions()::contains));
    }

    @Test
    void toggleHelpersSwitchStatesOnAndOff() {
        service.register(feature("shop-feature", command("shop")));

        assertEquals(FeatureState.DISABLED, service.toggleDisabled("shop-feature"));
        assertEquals(FeatureState.ENABLED, service.toggleDisabled("shop-feature"));
        assertEquals(FeatureState.MAINTENANCE, service.toggleMaintenance("shop-feature"));
        assertEquals(FeatureState.ENABLED, service.toggleMaintenance("shop-feature"));
    }

    @Test
    void maintenanceFromDisabledRestoresCommandsInMaintenance() {
        Feature feature = feature("shop-feature", command("shop"));
        service.register(feature);
        service.toggleDisabled("shop-feature");
        assertEquals(List.of("shop-feature"), registrar.unregistered);

        FeatureState state = service.toggleMaintenance("shop-feature");

        assertEquals(FeatureState.MAINTENANCE, state);
        assertEquals(2, registrar.registered.size());
        assertEquals(FeatureService.Access.MAINTENANCE,
                service.checkAccess(feature, feature.commands().get(0), permissions()::contains));
    }

    @Test
    void commandPermissionIsCheckedAfterMaintenanceBypass() {
        Feature feature = feature("shop-feature", command("shop", "test.shop.use"));
        service.register(feature);
        FeatureCommand command = feature.commands().get(0);

        assertEquals(FeatureService.Access.NO_PERMISSION,
                service.checkAccess(feature, command, permissions()::contains));
        assertEquals(FeatureService.Access.ALLOWED,
                service.checkAccess(feature, command, permissions("test.shop.use")::contains));

        service.setState("shop-feature", FeatureState.MAINTENANCE);

        assertEquals(FeatureService.Access.NO_PERMISSION,
                service.checkAccess(feature, command, permissions("ultimateeconomy.admin")::contains));
        assertEquals(FeatureService.Access.ALLOWED,
                service.checkAccess(feature, command,
                        permissions("ultimateeconomy.admin", "test.shop.use")::contains));
    }

    @Test
    void statePersistsAcrossReload() {
        Feature feature = feature("shop-feature", command("shop"));
        service.register(feature);
        service.setState("shop-feature", FeatureState.DISABLED);

        RecordingRegistrar reloadedRegistrar = new RecordingRegistrar();
        FeatureService reloaded = new FeatureService(new FeatureStateStore(tempDir, logger), reloadedRegistrar,
                new Messages(tempDir, logger), logger);
        reloaded.register(feature("shop-feature", command("shop")));

        assertEquals(FeatureState.DISABLED, reloaded.getState("shop-feature"));
        assertTrue(reloadedRegistrar.registered.isEmpty());
    }

    @Test
    void defaultStateIsUsedWhenNothingStored() {
        Feature feature = Feature.builder("shop-feature", "Shop", "Short description.", Material.EMERALD)
                .defaultState(FeatureState.MAINTENANCE)
                .command(command("shop"))
                .build();

        service.register(feature);

        assertEquals(FeatureState.MAINTENANCE, service.getState("shop-feature"));
        assertEquals(List.of("shop"), registrar.registered);
    }

    @Test
    void rejectsDuplicateFeatureIdsAndCommandConflicts() {
        service.register(feature("first", command("shared")));

        assertThrows(IllegalArgumentException.class, () -> service.register(feature("first", command("other"))));
        assertThrows(IllegalArgumentException.class, () -> service.register(feature("second", command("shared"))));
        assertNull(service.getFeature("second"));
        assertEquals(1, service.getFeatures().size());
    }

    @Test
    void rejectsAliasConflicts() {
        FeatureCommand first = new FeatureCommand() {
            @Override
            public String name() {
                return "shop";
            }

            @Override
            public List<String> aliases() {
                return List.of("store");
            }

            @Override
            public void execute(CommandSender sender, String label, String[] args) {
            }
        };
        service.register(feature("first", first));

        assertThrows(IllegalArgumentException.class, () -> service.register(feature("second", command("store"))));
    }

    @Test
    void registrationOrderIsPreserved() {
        service.register(feature("charlie"));
        service.register(feature("alpha"));
        service.register(feature("bravo"));

        assertEquals(List.of("charlie", "alpha", "bravo"),
                service.getFeatures().stream().map(Feature::id).toList());
    }

    @Test
    void unknownFeatureLookupsFail() {
        assertThrows(IllegalArgumentException.class, () -> service.getState("missing"));
        assertThrows(IllegalArgumentException.class, () -> service.setState("missing", FeatureState.DISABLED));
    }

    @Test
    void stateListenersReceiveEachChangeOnce() {
        service.register(feature("scoreboard"));
        List<String> events = new ArrayList<>();
        FeatureStateListener listener = (feature, previous, next) ->
                events.add(feature.id() + ":" + previous + "->" + next);
        service.addStateListener(listener);

        service.setState("scoreboard", FeatureState.MAINTENANCE);
        service.setState("scoreboard", FeatureState.MAINTENANCE);
        service.setState("scoreboard", FeatureState.DISABLED);

        assertEquals(List.of(
                "scoreboard:ENABLED->MAINTENANCE",
                "scoreboard:MAINTENANCE->DISABLED"), events);
        service.removeStateListener(listener);
        service.setState("scoreboard", FeatureState.ENABLED);
        assertEquals(2, events.size());
    }

    @Test
    void maintenanceMessageCanBeCustomizedAndKeepsDefaultShape() throws Exception {
        Feature feature = feature("shop-feature", command("shop"));
        service.register(feature);
        service.setState("shop-feature", FeatureState.MAINTENANCE);
        List<String> inbox = new ArrayList<>();

        service.dispatch(feature, feature.commands().get(0), sender(Set.of(), inbox), "shop", new String[0]);
        assertEquals(List.of("\u00A7eTest Feature \u00A7cin Maintenance"), inbox);

        Path customDir = tempDir.resolve("custom");
        Files.createDirectories(customDir);
        Files.writeString(customDir.resolve(Messages.FILE_NAME),
                "feature:\n  maintenance: \"&c%feature% is paused\"\n", StandardCharsets.UTF_8);
        Messages customMessages = new Messages(customDir, logger);
        FeatureService customService = new FeatureService(new FeatureStateStore(customDir, logger),
                new RecordingRegistrar(), customMessages, logger);
        Feature customFeature = feature("shop-feature", command("shop"));
        customService.register(customFeature);
        customService.setState("shop-feature", FeatureState.MAINTENANCE);
        List<String> customInbox = new ArrayList<>();

        customService.dispatch(customFeature, customFeature.commands().get(0),
                sender(Set.of(), customInbox), "shop", new String[0]);
        assertEquals(List.of("\u00A7cTest Feature is paused"), customInbox);
    }

    @Test
    void bypassCheckUsesCentralPermissionNodes() {
        Feature feature = feature("scoreboard");
        service.register(feature);

        assertTrue(service.canBypassMaintenance(feature, sender(Set.of("ultimateeconomy.admin"), new ArrayList<>())));
        assertTrue(service.canBypassMaintenance(feature, sender(Set.of("ultimateeconomy.maintenance.bypass"), new ArrayList<>())));
        assertTrue(service.canBypassMaintenance(feature, sender(Set.of("ultimateeconomy.maintenance.bypass.scoreboard"), new ArrayList<>())));
        assertTrue(!service.canBypassMaintenance(feature, sender(Set.of("ultimateeconomy.features.manage"), new ArrayList<>())));
    }

    private static CommandSender sender(Set<String> permissions, List<String> inbox) {
        return (CommandSender) Proxy.newProxyInstance(
                FeatureServiceTest.class.getClassLoader(),
                new Class<?>[]{CommandSender.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("hasPermission") && args != null && args.length == 1
                            && args[0] instanceof String node) {
                        return permissions.contains(node);
                    }
                    if (method.getName().equals("sendMessage") && args != null && args.length == 1
                            && args[0] instanceof String message) {
                        inbox.add(message);
                        return null;
                    }
                    if (method.getName().equals("getName") || method.getName().equals("getDisplayName")) {
                        return "Tester";
                    }
                    if (method.getName().equals("toString")) {
                        return "TestSender";
                    }
                    if (method.getName().equals("hashCode")) {
                        return 0;
                    }
                    if (method.getName().equals("equals")) {
                        return proxy == args[0];
                    }
                    Class<?> type = method.getReturnType();
                    if (type == boolean.class) {
                        return false;
                    }
                    if (type == int.class) {
                        return 0;
                    }
                    return null;
                });
    }

    private static final class RecordingRegistrar implements FeatureCommandRegistrar {
        private final List<String> registered = new ArrayList<>();
        private final List<String> unregistered = new ArrayList<>();
        private int syncCount;

        @Override
        public void register(Feature feature, FeatureCommand command, FeatureDispatcher dispatcher) {
            registered.add(command.name());
        }

        @Override
        public void unregister(Feature feature) {
            unregistered.add(feature.id());
        }

        @Override
        public void syncCommands() {
            syncCount++;
        }
    }
}
