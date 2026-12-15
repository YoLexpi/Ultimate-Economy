package dev.yolexpi.ultimateeconomy.command;

import dev.yolexpi.ultimateeconomy.feature.FeatureCommand;
import dev.yolexpi.ultimateeconomy.message.Messages;
import dev.yolexpi.ultimateeconomy.money.MoneyFormat;
import dev.yolexpi.ultimateeconomy.money.MoneyService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class BalanceCommand implements FeatureCommand {
    private final MoneyService moneyService;
    private final Messages messages;

    public BalanceCommand(MoneyService moneyService, Messages messages) {
        this.moneyService = Objects.requireNonNull(moneyService, "moneyService");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    @Override
    public String name() {
        return "bal";
    }

    @Override
    public void execute(CommandSender sender, String label, String[] args) {
        if (args.length > 1) {
            sender.sendMessage(messages.text("balance.usage"));
            return;
        }
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(messages.text("balance.only-players"));
                return;
            }
            moneyService.rememberName(player.getUniqueId(), player.getName());
            sendOwnBalance(sender, player.getUniqueId(), player.getName());
            return;
        }

        String requested = args[0];
        Player online = findOnline(requested);
        UUID targetId;
        String displayName;
        if (online != null) {
            targetId = online.getUniqueId();
            displayName = online.getName();
            moneyService.rememberName(targetId, displayName);
        } else {
            Optional<UUID> stored = moneyService.findUuidByName(requested);
            if (stored.isEmpty()) {
                sender.sendMessage(messages.text("balance.not-found", "player", requested));
                return;
            }
            targetId = stored.get();
            displayName = moneyService.getName(targetId).orElse(requested);
        }

        if (sender instanceof Player player && player.getUniqueId().equals(targetId)) {
            sendOwnBalance(sender, targetId, displayName);
            return;
        }
        String money = MoneyFormat.detailed(moneyService.getBalance(targetId));
        sender.sendMessage(messages.text("balance.other",
                "player", displayName,
                "money", money));
    }

    private void sendOwnBalance(CommandSender sender, UUID playerId, String playerName) {
        String money = MoneyFormat.detailed(moneyService.getBalance(playerId));
        sender.sendMessage(messages.text("balance.self",
                "player", playerName,
                "money", money));
    }

    private static Player findOnline(String name) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().equalsIgnoreCase(name)) {
                return player;
            }
        }
        return null;
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> names = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                names.add(player.getName());
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }
}
