package dev.yolexpi.ultimateeconomy.permission;

import org.bukkit.command.CommandSender;

/**
 * Central permission nodes. When the plugin's own permission manager is added,
 * update this class so every feature uses the same checks.
 */
public final class PermissionNodes {
    public static final String ADMIN = "ultimateeconomy.admin";
    public static final String MANAGE_FEATURES = "ultimateeconomy.features.manage";
    public static final String MAINTENANCE_BYPASS = "ultimateeconomy.maintenance.bypass";
    private static final String MAINTENANCE_BYPASS_PREFIX = MAINTENANCE_BYPASS + ".";

    private PermissionNodes() {
    }

    public static String maintenanceBypass(String featureId) {
        return MAINTENANCE_BYPASS_PREFIX + featureId;
    }

    public static boolean canManageFeatures(CommandSender sender) {
        return sender.hasPermission(MANAGE_FEATURES) || sender.hasPermission(ADMIN);
    }
}
