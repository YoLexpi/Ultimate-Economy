package dev.yolexpi.ultimateeconomy.feature;

import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

/**
 * A Bukkit command backed by a FeatureCommand. It is registered and removed
 * by BukkitFeatureCommandRegistrar when a feature changes state.
 */
final class ManagedFeatureCommand extends Command {
    private final Feature feature;
    private final FeatureCommand definition;
    private final FeatureDispatcher dispatcher;

    ManagedFeatureCommand(Feature feature, FeatureCommand definition, FeatureDispatcher dispatcher) {
        super(definition.name(), "", "/" + definition.name(), definition.aliases());
        this.feature = feature;
        this.definition = definition;
        this.dispatcher = dispatcher;
    }

    @Override
    public boolean execute(CommandSender sender, String commandLabel, String[] args) {
        dispatcher.dispatch(feature, definition, sender, commandLabel, args);
        return true;
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String alias, String[] args) throws IllegalArgumentException {
        return dispatcher.tabComplete(feature, definition, sender, alias, args);
    }
}
