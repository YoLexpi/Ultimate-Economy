package dev.yolexpi.ultimateeconomy.scoreboard;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;

/**
 * Only loaded when PlaceholderAPI is installed and enabled.
 */
final class PlaceholderApiResolver implements PlaceholderResolver {
    @Override
    public String apply(Player player, String text) {
        return PlaceholderAPI.setPlaceholders(player, text);
    }
}
