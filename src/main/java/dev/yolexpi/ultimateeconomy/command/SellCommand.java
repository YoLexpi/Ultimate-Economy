package dev.yolexpi.ultimateeconomy.command;

import dev.yolexpi.ultimateeconomy.feature.FeatureCommand;
import dev.yolexpi.ultimateeconomy.message.Messages;
import dev.yolexpi.ultimateeconomy.money.SellService;
import java.util.Objects;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class SellCommand implements FeatureCommand {
    private final SellService sellService;
    private final Messages messages;

    public SellCommand(SellService sellService, Messages messages) {
        this.sellService = Objects.requireNonNull(sellService, "sellService");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    @Override
    public String name() {
        return "sell";
    }

    @Override
    public void execute(CommandSender sender, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(messages.text("sell.only-players"));
            return;
        }
        if (args.length > 0) {
            sender.sendMessage(messages.text("sell.usage"));
            return;
        }
        sellService.open(player);
    }
}
