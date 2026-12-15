package dev.yolexpi.ultimateeconomy.feature;

import java.util.List;
import org.bukkit.command.CommandSender;

/**
 * A command owned by a feature. The feature service registers it, removes it
 * when the feature is disabled, and blocks it during maintenance.
 */
public interface FeatureCommand {
    String name();

    default List<String> aliases() {
        return List.of();
    }

    /**
     * Optional permission required to run this command. Null means everyone
     * may run it while the feature is enabled.
     */
    default String permission() {
        return null;
    }

    void execute(CommandSender sender, String label, String[] args);

    default List<String> tabComplete(CommandSender sender, String alias, String[] args) {
        return List.of();
    }
}
