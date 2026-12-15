package dev.yolexpi.ultimateeconomy.money;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * Lets players place items in the /sell menu, sells on a button click, and
 * sells whatever is left when the menu closes.
 */
public final class SellMenuListener implements Listener {
    private final SellService sellService;

    public SellMenuListener(SellService sellService) {
        this.sellService = sellService;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof SellMenuHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            event.setCancelled(true);
            return;
        }

        int rawSlot = event.getRawSlot();
        if (rawSlot == SellService.BUTTON_SLOT) {
            event.setCancelled(true);
            sellService.clickButton(player, top);
            return;
        }

        boolean topClick = rawSlot >= 0 && rawSlot < top.getSize();
        if (topClick) {
            if (!allowTopClick(event, player)) {
                return;
            }
            sellService.refreshNextTick(player, top, holder);
            return;
        }

        if (rawSlot >= 0 && event.isShiftClick()) {
            ItemStack item = event.getCurrentItem();
            if (!isEmpty(item)) {
                if (!sellService.isSellable(item)) {
                    event.setCancelled(true);
                    sellService.notifyUnsellable(player);
                    return;
                }
                sellService.refreshNextTick(player, top, holder);
            }
        }
    }

    private boolean allowTopClick(InventoryClickEvent event, Player player) {
        ClickType clickType = event.getClick();
        if (clickType == ClickType.DROP || clickType == ClickType.CONTROL_DROP
                || clickType == ClickType.UNKNOWN) {
            event.setCancelled(true);
            return false;
        }
        if (clickType == ClickType.NUMBER_KEY) {
            int hotbarButton = event.getHotbarButton();
            if (hotbarButton >= 0) {
                ItemStack incoming = player.getInventory().getItem(hotbarButton);
                if (blockIncoming(event, player, incoming)) {
                    return false;
                }
            }
            return true;
        }
        if (clickType == ClickType.SWAP_OFFHAND) {
            ItemStack incoming = player.getInventory().getItemInOffHand();
            return !blockIncoming(event, player, incoming);
        }
        if (clickType == ClickType.SHIFT_LEFT || clickType == ClickType.SHIFT_RIGHT
                || clickType == ClickType.DOUBLE_CLICK || clickType == ClickType.CREATIVE) {
            return true;
        }
        ItemStack cursor = event.getCursor();
        return !blockIncoming(event, player, cursor);
    }

    private boolean blockIncoming(InventoryClickEvent event, Player player, ItemStack incoming) {
        if (isEmpty(incoming) || sellService.isSellable(incoming)) {
            return false;
        }
        event.setCancelled(true);
        sellService.notifyUnsellable(player);
        return true;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof SellMenuHolder holder)) {
            return;
        }
        boolean touchesTop = false;
        for (int slot : event.getRawSlots()) {
            if (slot >= 0 && slot < top.getSize()) {
                touchesTop = true;
                if (slot == SellService.BUTTON_SLOT) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
        if (!touchesTop) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            event.setCancelled(true);
            return;
        }
        ItemStack cursor = event.getOldCursor();
        if (!isEmpty(cursor) && !sellService.isSellable(cursor)) {
            event.setCancelled(true);
            sellService.notifyUnsellable(player);
            return;
        }
        sellService.refreshNextTick(player, top, holder);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof SellMenuHolder holder)) {
            return;
        }
        if (event.getPlayer() instanceof Player player) {
            sellService.handleClose(player, holder, top);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        sellService.handleQuit(event.getPlayer());
    }

    private static boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir() || item.getAmount() <= 0;
    }
}
