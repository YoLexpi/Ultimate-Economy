package dev.yolexpi.ultimateeconomy.money;

import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Links the player's UUID to their account on join and makes sure their name
 * and balance are on disk when they leave.
 */
public final class MoneyJoinListener implements Listener {
    private final MoneyService moneyService;

    public MoneyJoinListener(MoneyService moneyService) {
        this.moneyService = Objects.requireNonNull(moneyService, "moneyService");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        moneyService.rememberName(player.getUniqueId(), player.getName());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        moneyService.rememberName(player.getUniqueId(), player.getName());
        moneyService.saveIfDirty();
    }
}
