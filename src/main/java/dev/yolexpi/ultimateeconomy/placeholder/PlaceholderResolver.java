package dev.yolexpi.ultimateeconomy.placeholder;

import org.bukkit.entity.Player;

/**
 * Resolves placeholders in display text for one player.
 */
@FunctionalInterface
public interface PlaceholderResolver {
    String apply(Player player, String text);
}
