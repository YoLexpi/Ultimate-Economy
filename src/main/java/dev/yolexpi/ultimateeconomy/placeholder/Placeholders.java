package dev.yolexpi.ultimateeconomy.placeholder;

import java.util.Objects;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Creates the PlaceholderAPI resolver when PlaceholderAPI is installed.
 * The PlaceholderAPI class is only loaded when the plugin is present.
 */
public final class Placeholders {
    private Placeholders() {
    }

    public static PlaceholderResolver create(Plugin plugin, String owner) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(owner, "owner");
        if (plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            plugin.getLogger().info("PlaceholderAPI found. " + owner + " placeholders will update live.");
            return new ApiResolver();
        }
        plugin.getLogger().info("PlaceholderAPI not found. Only built-in placeholders like %ue_money% are resolved.");
        return (player, text) -> text;
    }

    private static final class ApiResolver implements PlaceholderResolver {
        @Override
        public String apply(Player player, String text) {
            return PlaceholderAPI.setPlaceholders(player, text);
        }
    }
}
