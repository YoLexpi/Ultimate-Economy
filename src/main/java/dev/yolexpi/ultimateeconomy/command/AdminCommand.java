package dev.yolexpi.ultimateeconomy.command;

import dev.yolexpi.ultimateeconomy.UltimateEconomyPlugin;
import dev.yolexpi.ultimateeconomy.message.Messages;
import dev.yolexpi.ultimateeconomy.permission.PermissionNodes;
import dev.yolexpi.ultimateeconomy.permission.PermissionService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class AdminCommand implements CommandExecutor, TabCompleter {
    private final UltimateEconomyPlugin plugin;
    private final Messages messages;

    public AdminCommand(UltimateEconomyPlugin plugin, Messages messages) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!PermissionNodes.canManageFeatures(sender) && !PermissionNodes.canManagePermissions(sender)) {
                sender.sendMessage(messages.text("command.no-permission"));
                return true;
            }
            sendHelp(sender);
            return true;
        }

        if (args[0].equalsIgnoreCase("features")) {
            if (!PermissionNodes.canManageFeatures(sender)) {
                sender.sendMessage(messages.text("command.no-permission"));
                return true;
            }
            if (args.length > 1) {
                sender.sendMessage(messages.text("command.usage-features"));
                return true;
            }
            if (!(sender instanceof Player player)) {
                sender.sendMessage(messages.text("command.only-players"));
                return true;
            }
            plugin.getFeatureMenu().openMain(player);
            return true;
        }

        if (args[0].equalsIgnoreCase("perms")) {
            PermissionService permissionService = plugin.getPermissionService();
            if (permissionService == null) {
                sender.sendMessage(messages.text("permissions.error"));
                return true;
            }
            permissionService.handleCommand(sender, Arrays.copyOfRange(args, 1, args.length));
            return true;
        }

        sender.sendMessage(messages.text("command.unknown-subcommand"));
        return true;
    }

    private void sendHelp(CommandSender sender) {
        for (String line : messages.lines("command.help")) {
            sender.sendMessage(line);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> options = new ArrayList<>();
            if (PermissionNodes.canManageFeatures(sender) && "features".startsWith(prefix)) {
                options.add("features");
            }
            PermissionService permissionService = plugin.getPermissionService();
            if (permissionService != null && PermissionNodes.canManagePermissions(sender)
                    && "perms".startsWith(prefix)) {
                options.add("perms");
            }
            return options;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("perms")) {
            PermissionService permissionService = plugin.getPermissionService();
            if (permissionService != null && PermissionNodes.canManagePermissions(sender)) {
                return permissionService.tabComplete(sender, Arrays.copyOfRange(args, 1, args.length));
            }
        }
        return List.of();
    }
}
