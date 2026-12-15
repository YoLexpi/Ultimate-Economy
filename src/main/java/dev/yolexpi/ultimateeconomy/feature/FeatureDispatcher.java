package dev.yolexpi.ultimateeconomy.feature;

import java.util.List;
import org.bukkit.command.CommandSender;

public interface FeatureDispatcher {
    void dispatch(Feature feature, FeatureCommand command, CommandSender sender, String label, String[] args);

    List<String> tabComplete(Feature feature, FeatureCommand command, CommandSender sender, String alias, String[] args);
}
