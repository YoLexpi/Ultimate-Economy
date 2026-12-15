package dev.yolexpi.ultimateeconomy.scoreboard;

import org.bukkit.entity.Player;

/**
 * Resolves placeholders in scoreboard text for one player.
 */
@FunctionalInterface
public interface PlaceholderResolver {
    String apply(Player player, String text);
}
