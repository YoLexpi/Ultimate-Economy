package dev.yolexpi.ultimateeconomy.money;

import java.util.Objects;
import java.util.UUID;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * Marks the double chest inventory used by /sell.
 */
public final class SellMenuHolder implements InventoryHolder {
    private final UUID playerId;
    private Inventory inventory;
    private boolean finished;

    SellMenuHolder(UUID playerId) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
    }

    public UUID playerId() {
        return playerId;
    }

    void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /**
     * Returns true only once, so the menu contents are sold exactly one time.
     */
    boolean markFinished() {
        if (finished) {
            return false;
        }
        finished = true;
        return true;
    }

    boolean isFinished() {
        return finished;
    }
}
