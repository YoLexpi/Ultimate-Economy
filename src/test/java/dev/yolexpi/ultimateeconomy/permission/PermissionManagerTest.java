package dev.yolexpi.ultimateeconomy.permission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PermissionManagerTest {
    private static final Set<String> CATALOG = Set.of(
            "*",
            "ultimateeconomy.*",
            "ultimateeconomy.features.manage",
            "ultimateeconomy.permissions.manage",
            "ultimateeconomy.maintenance.bypass",
            "minecraft.command.gamemode",
            "minecraft.command.help",
            "custom.node",
            "other.node"
    );

    @TempDir
    Path tempDir;

    private static Logger quietLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        return logger;
    }

    @Test
    void createsDefaultFileWithRanksPresetsAndDefaultRank() throws Exception {
        PermissionManager manager = new PermissionManager(tempDir, quietLogger());

        assertTrue(Files.exists(tempDir.resolve("permissions.yml")));
        String content = Files.readString(tempDir.resolve("permissions.yml"));
        assertTrue(content.contains("Permission")); // header
        assertTrue(content.contains("Preset Admin"));

        List<PermissionManager.Rank> ranks = manager.getRanks();
        assertEquals(List.of("default", "vip", "moderator", "admin"),
                ranks.stream().map(PermissionManager.Rank::id).toList());
        assertEquals(List.of("Default", "VIP", "Moderator", "Admin"),
                ranks.stream().map(PermissionManager.Rank::displayName).toList());
        PermissionManager.Rank admin = manager.findRank("Admin").orElseThrow();
        assertEquals("admin", admin.id());
        assertEquals("#FF5555", admin.color());
        assertEquals(Map.of("*", true), admin.permissions());

        PermissionManager.Rank moderator = manager.findRank("moderator").orElseThrow();
        assertEquals(true, moderator.permissions().get("ultimateeconomy.features.manage"));
        assertEquals(true, moderator.permissions().get("ultimateeconomy.permissions.manage"));
        assertEquals(true, moderator.permissions().get("ultimateeconomy.maintenance.bypass"));

        List<PermissionManager.Preset> presets = manager.getPresets();
        assertEquals(List.of("player", "moderator", "admin"),
                presets.stream().map(PermissionManager.Preset::id).toList());
        assertEquals("Preset Admin", manager.findPreset("admin").orElseThrow().displayName());
        assertEquals("admin", manager.findPreset("Preset Admin").orElseThrow().targetRank());

        assertTrue(manager.allConfiguredNodes().contains("*"));
        assertTrue(manager.allConfiguredNodes().contains("ultimateeconomy.permissions.manage"));
    }

    @Test
    void resolvesTargetsWithPrefixesAndRankPriority() {
        PermissionManager manager = new PermissionManager(tempDir, quietLogger());

        PermissionManager.Target adminRank = manager.resolveTarget("Admin").orElseThrow();
        assertEquals(PermissionManager.TargetKind.RANK, adminRank.kind());
        assertEquals("admin", adminRank.key());

        PermissionManager.Target prefixedRank = manager.resolveTarget("rank:vip").orElseThrow();
        assertEquals(PermissionManager.TargetKind.RANK, prefixedRank.kind());
        assertEquals("vip", prefixedRank.key());

        PermissionManager.Target steve = manager.resolveTarget("Steve").orElseThrow();
        assertEquals(PermissionManager.TargetKind.PLAYER, steve.kind());
        assertEquals("steve", steve.key());
        assertEquals("Steve", steve.displayName());

        // A rank wins over a player with the same name unless player: is used.
        PermissionManager.Target playerAdmin = manager.resolveTarget("player:Admin").orElseThrow();
        assertEquals(PermissionManager.TargetKind.PLAYER, playerAdmin.kind());
        assertEquals("admin", playerAdmin.key());
        assertEquals("Admin", playerAdmin.displayName());

        assertTrue(manager.resolveTarget("not a valid target!").isEmpty());
        assertTrue(manager.resolveTarget("player:bad name").isEmpty());
        assertTrue(manager.resolveTarget("rank:missing").isEmpty());
        assertTrue(manager.resolveTarget("").isEmpty());
    }

    @Test
    void evaluatesWildcardsSpecificityAndPlayerLayers() throws Exception {
        Files.writeString(tempDir.resolve("permissions.yml"), """
                default-rank: default
                ranks:
                  default:
                    name: Default
                    color: "#AAAAAA"
                    permissions:
                    - ultimateeconomy.features.manage: true
                    - minecraft.command.gamemode: false
                  vip:
                    name: VIP
                    color: "#55FFFF"
                    permissions:
                    - "ultimateeconomy.*": true
                    - ultimateeconomy.features.manage: false
                  admin:
                    name: Admin
                    color: "#FF5555"
                    permissions:
                    - "*": true
                    - "ultimateeconomy.*": false
                    - ultimateeconomy.permissions.manage: true
                    - minecraft.command.gamemode: false
                presets:
                  admin:
                    name: Preset Admin
                    rank: admin
                    permissions:
                    - "*": true
                players:
                  Steve:
                    name: Steve
                    rank: vip
                    permissions:
                    - minecraft.command.gamemode: true
                    - custom.node: false
                  Alex:
                    name: Alex
                    permissions:
                    - custom.node: true
                """, StandardCharsets.UTF_8);

        PermissionManager manager = new PermissionManager(tempDir, quietLogger());

        Map<String, Boolean> admin = manager.effectiveRankPermissions("admin", CATALOG);
        assertEquals(true, admin.get("other.node")); // from *
        assertEquals(false, admin.get("ultimateeconomy.features.manage")); // from ultimateeconomy.*
        assertEquals(false, admin.get("ultimateeconomy.*")); // exact deny beats *
        assertEquals(true, admin.get("ultimateeconomy.permissions.manage")); // exact grant beats *
        assertEquals(false, admin.get("minecraft.command.gamemode")); // exact deny

        Map<String, Boolean> defaultRank = manager.effectiveRankPermissions("default", CATALOG);
        assertEquals(true, defaultRank.get("ultimateeconomy.features.manage"));
        assertEquals(false, defaultRank.get("minecraft.command.gamemode"));
        assertFalse(defaultRank.getOrDefault("other.node", false));

        Map<String, Boolean> steve = manager.effectivePlayerPermissions("steve", CATALOG);
        assertEquals(false, steve.get("ultimateeconomy.features.manage")); // VIP exact deny beats default grant
        assertEquals(true, steve.get("ultimateeconomy.permissions.manage")); // VIP wildcard
        assertFalse(steve.getOrDefault("minecraft.command.help", false)); // VIP wildcard does not match vanilla
        assertEquals(true, steve.get("minecraft.command.gamemode")); // direct grant beats default deny
        assertEquals(false, steve.get("custom.node")); // direct deny
        assertFalse(steve.getOrDefault("other.node", false));

        Map<String, Boolean> alex = manager.effectivePlayerPermissions("Alex", CATALOG);
        assertEquals(true, alex.get("ultimateeconomy.features.manage")); // default layer
        assertEquals(false, alex.get("minecraft.command.gamemode")); // default deny
        assertEquals(true, alex.get("custom.node")); // direct grant

        assertEquals(Map.of(), manager.effectiveRankPermissions("missing", CATALOG));
    }

    @Test
    void toggleAndSetRankPermissionsSaveAndReload() throws Exception {
        PermissionManager manager = new PermissionManager(tempDir, quietLogger());
        Set<String> catalog = Set.of("*", "ultimateeconomy.features.manage", "minecraft.command.gamemode");

        // Admin starts with *: true, so the first toggle stores an explicit deny.
        assertFalse(manager.toggleRankPermission("admin", "minecraft.command.gamemode", catalog));
        Map<String, Boolean> afterFirstToggle = manager.effectiveRankPermissions("admin", catalog);
        assertEquals(false, afterFirstToggle.get("minecraft.command.gamemode"));
        assertEquals(true, afterFirstToggle.get("ultimateeconomy.features.manage"));
        assertEquals(false, manager.findRank("admin").orElseThrow().permissions().get("minecraft.command.gamemode"));

        PermissionManager reloaded = new PermissionManager(tempDir, quietLogger());
        assertEquals(false, reloaded.effectiveRankPermissions("admin", catalog)
                .get("minecraft.command.gamemode"));

        // Toggling again stores explicit true and removes the old false.
        assertTrue(reloaded.toggleRankPermission("admin", "minecraft.command.gamemode", catalog));
        assertEquals(true, reloaded.effectiveRankPermissions("admin", catalog)
                .get("minecraft.command.gamemode"));
        assertTrue(reloaded.findRank("admin").orElseThrow().permissions().get("minecraft.command.gamemode"));

        assertTrue(reloaded.setRankPermission("vip", "ultimateeconomy.*", true));
        assertFalse(reloaded.setRankPermission("vip", "ultimateeconomy.*", true)); // unchanged
        assertEquals(true, reloaded.effectiveRankPermissions("vip", catalog)
                .get("ultimateeconomy.features.manage"));
        assertFalse(reloaded.effectiveRankPermissions("vip", catalog)
                .getOrDefault("minecraft.command.gamemode", false));
    }

    @Test
    void playerPermissionsAndRankAssignmentsLayerAndPersist() {
        PermissionManager manager = new PermissionManager(tempDir, quietLogger());
        Set<String> catalog = Set.of("custom.node", "other.node", "minecraft.command.help");
        assertEquals(true, manager.setPlayerPermission("Steve", "custom.node", true));
        assertEquals(true, manager.setPlayerRank("Steve", "vip"));
        assertEquals("vip", manager.findPlayer("steve").orElseThrow().rank());
        assertEquals("Steve", manager.findPlayer("steve").orElseThrow().name());

        PermissionManager reloaded = new PermissionManager(tempDir, quietLogger());
        PermissionManager.PlayerEntry steve = reloaded.findPlayer("STEVE").orElseThrow();
        assertEquals("vip", steve.rank());
        assertEquals(true, steve.permissions().get("custom.node"));
        assertEquals(true, reloaded.effectivePlayerPermissions("Steve", catalog).get("custom.node"));

        // Clearing the rank keeps direct permissions.
        assertTrue(reloaded.setPlayerRank("Steve", "none"));
        assertEquals(null, reloaded.findPlayer("steve").orElseThrow().rank());
        assertEquals(true, reloaded.findPlayer("steve").orElseThrow().permissions().get("custom.node"));

        assertTrue(reloaded.setPlayerRank("Alex", "vip"));
        assertEquals("vip", reloaded.findPlayer("alex").orElseThrow().rank());
        assertTrue(reloaded.setPlayerRank("Alex", "none"));
        assertTrue(reloaded.findPlayer("alex").isEmpty()); // nothing left to store

        assertFalse(reloaded.setPlayerRank("Nobody", "none"));
        assertThrows(IllegalArgumentException.class, () -> reloaded.setPlayerRank("Steve", "missing"));
        assertThrows(IllegalArgumentException.class, () -> reloaded.setPlayerPermission("Steve", "bad node", true));
        assertThrows(IllegalArgumentException.class, () -> reloaded.setRankPermission("missing", "custom.node", true));
    }

    @Test
    void applyPresetReplacesTargetPermissionsAndKeepsExistingRankIdentity() throws Exception {
        PermissionManager manager = new PermissionManager(tempDir, quietLogger());

        // Preset Admin targets the existing admin rank (which already has *: true).
        manager.setRankPermission("admin", "custom.node", true);
        assertEquals("admin", manager.applyPreset("Preset Admin"));
        PermissionManager.Rank admin = manager.findRank("admin").orElseThrow();
        assertEquals("Admin", admin.displayName());
        assertEquals("#FF5555", admin.color());
        assertEquals(Map.of("*", true), admin.permissions()); // extra custom.node was removed

        // Preset Moderator replaces the moderator rank while keeping its name and color.
        manager.setRankPermission("moderator", "custom.node", true);
        assertEquals("moderator", manager.applyPreset("moderator"));
        PermissionManager.Rank moderator = manager.findRank("moderator").orElseThrow();
        assertEquals("Moderator", moderator.displayName());
        assertEquals("#FFAA00", moderator.color());
        assertFalse(moderator.permissions().containsKey("custom.node"));
        assertEquals(3, moderator.permissions().size());

        // A preset whose target rank does not exist creates the rank.
        Path presetDir = tempDir.resolve("preset");
        Files.createDirectories(presetDir);
        Files.writeString(presetDir.resolve("permissions.yml"), """
                default-rank: main
                ranks:
                  main:
                    name: Main
                    color: "#AAAAAA"
                    permissions: []
                presets:
                  helper:
                    name: Preset Helper
                    rank: helper
                    color: "#00FFAA"
                    permissions:
                    - ultimateeconomy.permissions.manage: true
                players: {}
                """, StandardCharsets.UTF_8);
        PermissionManager custom = new PermissionManager(presetDir, quietLogger());
        assertEquals("helper", custom.applyPreset("helper"));
        PermissionManager.Rank created = custom.findRank("helper").orElseThrow();
        assertEquals("Helper", created.displayName());
        assertEquals("#00FFAA", created.color());
        assertEquals(Map.of("ultimateeconomy.permissions.manage", true), created.permissions());
        assertThrows(IllegalArgumentException.class, () -> custom.applyPreset("missing"));

        PermissionManager reloaded = new PermissionManager(tempDir, quietLogger());
        assertEquals(Map.of("*", true), reloaded.findRank("admin").orElseThrow().permissions());
        assertFalse(reloaded.findRank("moderator").orElseThrow().permissions().containsKey("custom.node"));
    }

    @Test
    void savesPrefixCollidingNodesWithoutLosingData() throws Exception {
        PermissionManager manager = new PermissionManager(tempDir, quietLogger());
        manager.setRankPermission("default", "foo", true);
        manager.setRankPermission("default", "foo.bar", true);
        manager.setRankPermission("default", "minecraft.command.gamemode", false);
        manager.setRankPermission("default", "foo.bar.baz", false);

        PermissionManager reloaded = new PermissionManager(tempDir, quietLogger());
        Map<String, Boolean> permissions = reloaded.findRank("default").orElseThrow().permissions();
        assertEquals(true, permissions.get("foo"));
        assertEquals(true, permissions.get("foo.bar"));
        assertEquals(false, permissions.get("foo.bar.baz"));
        assertEquals(false, permissions.get("minecraft.command.gamemode"));
    }

    @Test
    void loadsHandEditedMapFormatAndSkipsInvalidEntries() throws Exception {
        Files.writeString(tempDir.resolve("permissions.yml"), """
                default-rank: missing
                ranks:
                  vip:
                    name: "&aVIP"
                    color: "not-a-color"
                    permissions:
                      "special.node": true
                      "broken": "maybe"
                      "bad node": true
                players:
                  Steve:
                    name: Steve
                    rank: unknown
                    permissions:
                      "minecraft.command.help": false
                """, StandardCharsets.UTF_8);

        PermissionManager manager = new PermissionManager(tempDir, quietLogger());

        assertEquals(1, manager.getRanks().size());
        PermissionManager.Rank vip = manager.findRank("vip").orElseThrow();
        assertEquals("VIP", vip.displayName()); // color codes stripped
        assertEquals("#AAAAAA", vip.color()); // invalid color falls back
        assertEquals(Map.of("special.node", true), vip.permissions());

        PermissionManager.PlayerEntry steve = manager.findPlayer("Steve").orElseThrow();
        assertEquals(null, steve.rank()); // unknown rank ignored
        assertEquals(Map.of("minecraft.command.help", false), steve.permissions());

        // Missing default rank falls back to the first valid rank, which is inherited by players.
        Map<String, Boolean> effective = manager.effectivePlayerPermissions("Steve", Set.of("special.node"));
        assertEquals(true, effective.get("special.node"));
    }

    @Test
    void fallsBackToDefaultsWhenFileIsMissingRanksOrBroken() throws Exception {
        Files.writeString(tempDir.resolve("permissions.yml"), "ranks: []\n", StandardCharsets.UTF_8);
        PermissionManager empty = new PermissionManager(tempDir, quietLogger());
        assertEquals(4, empty.getRanks().size());
        assertEquals("admin", empty.findRank("admin").orElseThrow().id());

        Path brokenDir = tempDir.resolve("broken");
        Files.createDirectories(brokenDir);
        Files.writeString(brokenDir.resolve("permissions.yml"), "ranks: [broken\n", StandardCharsets.UTF_8);
        PermissionManager broken = new PermissionManager(brokenDir, quietLogger());
        assertEquals(4, broken.getRanks().size());
        assertEquals(3, broken.getPresets().size());
        // The broken user file is preserved instead of being overwritten.
        assertTrue(Files.readString(brokenDir.resolve("permissions.yml")).contains("ranks: [broken"));
    }

    @Test
    void expandLayerHandlesNestedWildcardsAndExactNodes() {
        Map<String, Boolean> layer = Map.of(
                "*", false,
                "a.*", true,
                "a.b.*", false,
                "a.b.c", true
        );
        Set<String> catalog = Set.of("x.y", "a.b.c", "a.b.d", "a.c");
        Map<String, Boolean> expanded = PermissionManager.expandLayer(layer, catalog);
        assertEquals(false, expanded.get("x.y")); // *
        assertEquals(true, expanded.get("a.b.c")); // exact a.b.c wins
        assertEquals(false, expanded.get("a.b.d")); // a.b.* overrides a.*
        assertEquals(true, expanded.get("a.c")); // a.*
    }

    @Test
    void presetsAndPlayerLayersSupportWildcards() throws Exception {
        Files.writeString(tempDir.resolve("permissions.yml"), """
                default-rank: default
                ranks:
                  default:
                    name: Default
                    color: "#AAAAAA"
                    permissions: []
                  helper:
                    name: Helper
                    color: "#00FFAA"
                    permissions: []
                presets:
                  helper:
                    name: Preset Helper
                    rank: helper
                    color: "#00FFAA"
                    permissions:
                    - "custom.*": true
                players:
                  BuildTeam:
                    name: BuildTeam
                    rank: helper
                    permissions:
                    - build.place: false
                """, StandardCharsets.UTF_8);

        PermissionManager manager = new PermissionManager(tempDir, quietLogger());
        assertEquals("helper", manager.applyPreset("Preset Helper"));
        PermissionManager.Rank helper = manager.findRank("helper").orElseThrow();
        assertEquals("Helper", helper.displayName());
        assertEquals("#00FFAA", helper.color());
        assertEquals(Map.of("custom.*", true), helper.permissions());

        Set<String> catalog = Set.of("custom.one", "custom.two", "build.place");
        Map<String, Boolean> effective = manager.effectivePlayerPermissions("BuildTeam", catalog);
        assertEquals(true, effective.get("custom.one"));
        assertEquals(true, effective.get("custom.two"));
        assertEquals(false, effective.get("build.place"));
    }
}
