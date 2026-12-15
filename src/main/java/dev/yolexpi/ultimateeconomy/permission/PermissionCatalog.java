package dev.yolexpi.ultimateeconomy.permission;

import dev.yolexpi.ultimateeconomy.feature.Feature;
import dev.yolexpi.ultimateeconomy.feature.FeatureService;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.permissions.Permission;
import org.bukkit.plugin.Plugin;

/**
 * Builds the list of every permission the server currently knows about:
 * registered plugin permissions and children, plugin.yml permissions, command
 * permissions, Ultimate Economy's own nodes, namespace wildcards and any node
 * configured in permissions.yml.
 */
public final class PermissionCatalog {
    private PermissionCatalog() {
    }

    public static TreeSet<String> collect(Plugin plugin, FeatureService featureService, PermissionManager manager) {
        TreeSet<String> nodes = new TreeSet<>();
        nodes.add("*");

        addOwnNodes(nodes, featureService);

        for (Permission permission : Bukkit.getPluginManager().getPermissions()) {
            addPermission(nodes, permission, new java.util.HashSet<>());
        }
        for (Plugin loaded : Bukkit.getPluginManager().getPlugins()) {
            String pluginName = loaded.getName() == null ? "" : loaded.getName().toLowerCase(Locale.ROOT);
            if (!pluginName.isEmpty()) {
                nodes.add(pluginName + ".*");
            }
            try {
                for (Permission permission : loaded.getDescription().getPermissions()) {
                    addPermission(nodes, permission, new java.util.HashSet<>());
                }
            } catch (RuntimeException ignored) {
                // A broken third-party plugin description must not stop the catalog.
            }
        }

        Set<Command> seenCommands = Collections.newSetFromMap(new IdentityHashMap<>());
        try {
            for (Command command : Bukkit.getCommandMap().getKnownCommands().values()) {
                if (command == null || !seenCommands.add(command)) {
                    continue;
                }
                String permission = command.getPermission();
                if (permission != null && !permission.isBlank()) {
                    nodes.add(PermissionRules.normalizeNode(permission));
                }
            }
        } catch (RuntimeException ignored) {
            // Keep the other sources if the command map is unavailable.
        }
        nodes.add("minecraft.*");
        nodes.add("minecraft.command.*");
        nodes.add("bukkit.*");
        nodes.add("bukkit.command.*");

        for (String configured : manager.allConfiguredNodes()) {
            String node = PermissionRules.normalizeNode(configured);
            if (node.isEmpty()) {
                continue;
            }
            nodes.add(node);
            String wildcard = PermissionRules.wildcardFor(node);
            if (wildcard != null) {
                nodes.add(wildcard);
            }
        }

        nodes.removeIf(node -> node.isBlank() || !PermissionRules.isValidNode(node));
        return nodes;
    }

    private static void addOwnNodes(Set<String> nodes, FeatureService featureService) {
        nodes.add(PermissionNodes.ADMIN);
        nodes.add(PermissionNodes.MANAGE_FEATURES);
        nodes.add(PermissionNodes.MANAGE_PERMISSIONS);
        nodes.add(PermissionNodes.MAINTENANCE_BYPASS);
        nodes.add(PermissionNodes.MAINTENANCE_BYPASS + ".*");
        for (Feature feature : featureService.getFeatures()) {
            nodes.add(PermissionNodes.maintenanceBypass(feature.id()));
        }
    }

    private static void addPermission(Set<String> nodes, Permission permission, Set<String> visited) {
        if (permission == null) {
            return;
        }
        String name = PermissionRules.normalizeNode(permission.getName());
        if (!name.isEmpty() && visited.add(name)) {
            nodes.add(name);
        }
        for (String child : permission.getChildren().keySet()) {
            String normalizedChild = PermissionRules.normalizeNode(child);
            if (normalizedChild.isEmpty()) {
                continue;
            }
            nodes.add(normalizedChild);
            Permission registered = Bukkit.getPluginManager().getPermission(child);
            if (registered != null && !visited.contains(PermissionRules.normalizeNode(registered.getName()))) {
                addPermission(nodes, registered, visited);
            }
        }
    }
}
