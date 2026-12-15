package dev.yolexpi.ultimateeconomy.permission;

import dev.yolexpi.ultimateeconomy.feature.Feature;
import dev.yolexpi.ultimateeconomy.feature.FeatureService;
import dev.yolexpi.ultimateeconomy.feature.FeatureState;
import dev.yolexpi.ultimateeconomy.feature.FeatureStateListener;
import dev.yolexpi.ultimateeconomy.message.Messages;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.Plugin;

/**
 * Applies managed ranks and direct permissions to online players through
 * PermissionAttachment, gates /ue perms and handles the CLI and dialog.
 */
public final class PermissionService implements Listener {
    public static final String FEATURE_ID = "permissions";

    private final Plugin plugin;
    private final FeatureService featureService;
    private final PermissionManager manager;
    private final Messages messages;
    private final PermissionDialog dialog;
    private final Map<UUID, PermissionAttachment> attachments = new HashMap<>();
    private FeatureStateListener stateListener;

    public PermissionService(Plugin plugin, FeatureService featureService, PermissionManager manager,
                             Messages messages) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.featureService = Objects.requireNonNull(featureService, "featureService");
        this.manager = Objects.requireNonNull(manager, "manager");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.dialog = new PermissionDialog(this, manager, messages);
    }

    public void start() {
        stateListener = (feature, previous, next) -> {
            if (FEATURE_ID.equals(feature.id())) {
                refreshAll();
            }
        };
        featureService.addStateListener(stateListener);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        refreshAll();
    }

    public void shutdown() {
        if (stateListener != null) {
            featureService.removeStateListener(stateListener);
            stateListener = null;
        }
        HandlerList.unregisterAll(this);
        for (Player player : new ArrayList<>(plugin.getServer().getOnlinePlayers())) {
            removeAttachment(player);
        }
        attachments.clear();
    }

    public PermissionManager getManager() {
        return manager;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        applyTo(event.getPlayer(), catalog());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        removeAttachment(event.getPlayer());
    }

    public Set<String> catalog() {
        return PermissionCatalog.collect(plugin, featureService, manager);
    }

    private boolean isAttachmentActive() {
        Feature feature = featureService.getFeature(FEATURE_ID);
        return feature == null || featureService.getState(feature) != FeatureState.DISABLED;
    }

    public FeatureService.Access checkAccess(CommandSender sender) {
        Objects.requireNonNull(sender, "sender");
        Feature feature = featureService.getFeature(FEATURE_ID);
        if (feature != null) {
            FeatureState state = featureService.getState(feature);
            if (state == FeatureState.DISABLED) {
                return FeatureService.Access.DISABLED;
            }
            if (state == FeatureState.MAINTENANCE && !featureService.canBypassMaintenance(feature, sender)) {
                return FeatureService.Access.MAINTENANCE;
            }
        }
        if (!PermissionNodes.canManagePermissions(sender)) {
            return FeatureService.Access.NO_PERMISSION;
        }
        return FeatureService.Access.ALLOWED;
    }

    public void sendAccessError(CommandSender sender, FeatureService.Access access) {
        switch (access) {
            case DISABLED -> sender.sendMessage(messages.text("permissions.disabled"));
            case MAINTENANCE -> sender.sendMessage(messages.text("permissions.maintenance"));
            case NO_PERMISSION -> sender.sendMessage(messages.text("permissions.no-permission"));
            case ALLOWED -> {
            }
        }
    }

    public void openDialog(Player player) {
        FeatureService.Access access = checkAccess(player);
        if (access != FeatureService.Access.ALLOWED) {
            sendAccessError(player, access);
            return;
        }
        try {
            dialog.openDashboard(player);
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING,
                    "Could not open the permission dialog for " + player.getName() + ".", exception);
            player.sendMessage(messages.text("permissions.error"));
        }
    }

    void runDialogAction(Player player, Runnable action) {
        Runnable guarded = () -> {
            if (!plugin.isEnabled() || !player.isOnline()) {
                return;
            }
            FeatureService.Access access = checkAccess(player);
            if (access != FeatureService.Access.ALLOWED) {
                sendAccessError(player, access);
                player.closeDialog();
                return;
            }
            try {
                action.run();
            } catch (RuntimeException exception) {
                plugin.getLogger().log(Level.SEVERE,
                        "Permission dialog action failed for " + player.getName() + ".", exception);
                player.sendMessage(messages.text("permissions.error"));
            }
        };
        if (plugin.getServer().isPrimaryThread()) {
            guarded.run();
        } else {
            plugin.getServer().getScheduler().runTask(plugin, guarded);
        }
    }

    public void refreshAll() {
        refreshAll(catalog());
    }

    private void refreshAll(Set<String> catalog) {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            applyTo(player, catalog);
        }
    }

    private void applyTo(Player player, Set<String> catalog) {
        removeAttachment(player);
        if (!isAttachmentActive()) {
            return;
        }
        Map<String, Boolean> effective = manager.effectivePlayerPermissions(player.getName(), catalog);
        if (effective.isEmpty()) {
            return;
        }
        PermissionAttachment attachment = player.addAttachment(plugin);
        if (attachment == null) {
            return;
        }
        for (Map.Entry<String, Boolean> entry : effective.entrySet()) {
            attachment.setPermission(entry.getKey(), entry.getValue());
        }
        attachments.put(player.getUniqueId(), attachment);
    }

    private void removeAttachment(Player player) {
        PermissionAttachment attachment = attachments.remove(player.getUniqueId());
        if (attachment == null) {
            return;
        }
        try {
            player.removeAttachment(attachment);
        } catch (IllegalArgumentException ignored) {
            // The player or another plugin already removed it.
        }
    }

    public boolean toggleRankPermission(String rankId, String node) {
        Set<String> catalog = catalog();
        boolean value = manager.toggleRankPermission(rankId, node, catalog);
        refreshAll(catalog);
        return value;
    }

    public void setRankPermission(String rankId, String node, boolean value) {
        manager.setRankPermission(rankId, node, value);
        refreshAll();
    }

    public void setPlayerPermission(String playerName, String node, boolean value) {
        manager.setPlayerPermission(playerName, node, value);
        refreshAll();
    }

    public void setPlayerRank(String playerName, String rankIdOrNull) {
        manager.setPlayerRank(playerName, rankIdOrNull);
        refreshAll();
    }

    public String applyPreset(String presetId) {
        String rankId = manager.applyPreset(presetId);
        refreshAll();
        return rankId;
    }

    public void handleCommand(CommandSender sender, String[] args) {
        FeatureService.Access access = checkAccess(sender);
        if (access != FeatureService.Access.ALLOWED) {
            sendAccessError(sender, access);
            return;
        }
        if (args == null || args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(messages.text("permissions.only-players"));
                return;
            }
            openDialog(player);
            return;
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("rank")) {
            handleRankCommand(sender, args[0], args[2]);
            return;
        }
        if (args.length != 3) {
            sender.sendMessage(messages.text(args.length == 2 && args[1].equalsIgnoreCase("rank")
                    ? "permissions.usage-rank" : "permissions.usage"));
            return;
        }
        handleSetCommand(sender, args[0], args[1], args[2]);
    }

    private void handleSetCommand(CommandSender sender, String targetRaw, String nodeRaw, String valueRaw) {
        Optional<PermissionManager.Target> resolved = manager.resolveTarget(targetRaw);
        if (resolved.isEmpty()) {
            sender.sendMessage(messages.text("permissions.unknown-target", "target", targetRaw));
            return;
        }
        String node = PermissionRules.normalizeNode(nodeRaw);
        if (!PermissionRules.isValidNode(node)) {
            sender.sendMessage(messages.text("permissions.invalid-permission", "permission", nodeRaw));
            return;
        }
        Boolean value = parseBoolean(valueRaw);
        if (value == null) {
            sender.sendMessage(messages.text("permissions.invalid-value"));
            return;
        }
        PermissionManager.Target target = resolved.get();
        try {
            if (target.kind() == PermissionManager.TargetKind.RANK) {
                setRankPermission(target.key(), node, value);
            } else {
                setPlayerPermission(target.displayName(), node, value);
            }
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not update a permission from /ue perms.", exception);
            sender.sendMessage(messages.text("permissions.error"));
            return;
        }
        sender.sendMessage(messages.text(value ? "permissions.set-true" : "permissions.set-false",
                "permission", node, "target", target.displayName()));
    }

    private void handleRankCommand(CommandSender sender, String targetRaw, String rankRaw) {
        Optional<PermissionManager.Target> resolved = manager.resolveTarget(targetRaw);
        if (resolved.isEmpty()) {
            sender.sendMessage(messages.text("permissions.unknown-target", "target", targetRaw));
            return;
        }
        PermissionManager.Target target = resolved.get();
        if (target.kind() != PermissionManager.TargetKind.PLAYER) {
            sender.sendMessage(messages.text("permissions.usage-rank"));
            return;
        }
        boolean clearing = rankRaw.equalsIgnoreCase("none");
        PermissionManager.Rank rank = null;
        if (!clearing) {
            Optional<PermissionManager.Rank> found = manager.findRank(rankRaw);
            if (found.isEmpty()) {
                sender.sendMessage(messages.text("permissions.unknown-rank", "rank", rankRaw));
                return;
            }
            rank = found.get();
        }
        try {
            setPlayerRank(target.displayName(), clearing ? null : rank.id());
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not set a player rank from /ue perms.", exception);
            sender.sendMessage(messages.text("permissions.error"));
            return;
        }
        if (clearing) {
            sender.sendMessage(messages.text("permissions.rank-cleared", "player", target.displayName()));
        } else {
            sender.sendMessage(messages.text("permissions.rank-set",
                    "player", target.displayName(), "rank", rank.displayName()));
        }
    }

    private static Boolean parseBoolean(String raw) {
        if (raw == null) {
            return null;
        }
        if (raw.equalsIgnoreCase("true")) {
            return true;
        }
        if (raw.equalsIgnoreCase("false")) {
            return false;
        }
        return null;
    }

    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (checkAccess(sender) != FeatureService.Access.ALLOWED) {
            return List.of();
        }
        if (args == null || args.length == 0) {
            return List.of();
        }
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            for (PermissionManager.Rank rank : manager.getRanks()) {
                options.add(rank.id());
                if (!rank.displayName().equalsIgnoreCase(rank.id())) {
                    options.add(rank.displayName());
                }
            }
            for (Player online : plugin.getServer().getOnlinePlayers()) {
                options.add(online.getName());
            }
            for (PermissionManager.PlayerEntry entry : managerEntries()) {
                options.add(entry.name());
            }
            return filterPrefix(options, args[0]);
        }
        if (args.length == 2) {
            Optional<PermissionManager.Target> target = manager.resolveTarget(args[0]);
            List<String> options = new ArrayList<>();
            if (target.isPresent() && target.get().kind() == PermissionManager.TargetKind.PLAYER) {
                options.add("rank");
            }
            options.addAll(catalog());
            return filterPrefix(options, args[1]);
        }
        if (args.length == 3) {
            if (args[1].equalsIgnoreCase("rank")) {
                Optional<PermissionManager.Target> target = manager.resolveTarget(args[0]);
                if (target.isEmpty() || target.get().kind() != PermissionManager.TargetKind.PLAYER) {
                    return List.of();
                }
                List<String> options = new ArrayList<>();
                options.add("none");
                for (PermissionManager.Rank rank : manager.getRanks()) {
                    options.add(rank.id());
                }
                return filterPrefix(options, args[2]);
            }
            return filterPrefix(List.of("true", "false"), args[2]);
        }
        return List.of();
    }

    private List<PermissionManager.PlayerEntry> managerEntries() {
        List<PermissionManager.PlayerEntry> entries = new ArrayList<>();
        for (Player online : plugin.getServer().getOnlinePlayers()) {
            Optional<PermissionManager.PlayerEntry> entry = manager.findPlayer(online.getName());
            entry.ifPresent(entries::add);
        }
        return entries;
    }

    private static List<String> filterPrefix(Collection<String> options, String rawPrefix) {
        String prefix = rawPrefix == null ? "" : rawPrefix.toLowerCase(Locale.ROOT);
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String option : options) {
            if (option == null) {
                continue;
            }
            if (option.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                result.add(option);
                if (result.size() >= 100) {
                    break;
                }
            }
        }
        return new ArrayList<>(result);
    }
}
