package dev.yolexpi.ultimateeconomy.money;

import dev.yolexpi.ultimateeconomy.gui.ItemStacks;
import dev.yolexpi.ultimateeconomy.message.Messages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/**
 * Opens the /sell menu and turns its contents into money.
 */
@SuppressWarnings("deprecation") // Legacy String inventory titles stay compatible with Adventure 4 and 5.
public final class SellService {
    public static final int SIZE = 54;
    public static final int BUTTON_SLOT = 53;

    private final Plugin plugin;
    private final MoneyService moneyService;
    private final SellPrices prices;
    private final Messages messages;
    private final Map<UUID, SellSession> sessions = new HashMap<>();

    public SellService(Plugin plugin, MoneyService moneyService, SellPrices prices, Messages messages) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.moneyService = Objects.requireNonNull(moneyService, "moneyService");
        this.prices = Objects.requireNonNull(prices, "prices");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    public void open(Player player) {
        Objects.requireNonNull(player, "player");
        SellMenuHolder holder = new SellMenuHolder(player.getUniqueId());
        Inventory inventory = Bukkit.createInventory(holder, SIZE, messages.text("sell.title"));
        holder.inventory(inventory);
        updateButton(inventory);
        player.openInventory(inventory);
        sessions.put(player.getUniqueId(), new SellSession(holder, inventory));
    }

    public boolean isSellable(ItemStack item) {
        return !isEmpty(item) && prices.isSellable(item.getType());
    }

    public void notifyUnsellable(Player player) {
        player.sendMessage(messages.text("sell.unsellable"));
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.6f, 1.2f);
    }

    /**
     * Sells every item in the menu and keeps the menu open.
     */
    public void clickButton(Player player, Inventory inventory) {
        long total = 0;
        boolean hadItems = false;
        boolean hadUnsellable = false;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (slot == BUTTON_SLOT) {
                continue;
            }
            ItemStack item = inventory.getItem(slot);
            if (isEmpty(item)) {
                continue;
            }
            hadItems = true;
            long price = prices.price(item.getType());
            if (price <= 0) {
                hadUnsellable = true;
                continue;
            }
            total = addSaturated(total, multiplySaturated(price, item.getAmount()));
            inventory.setItem(slot, null);
        }
        updateButton(inventory);

        if (total > 0) {
            moneyService.addBalance(player.getUniqueId(), total);
            notifySold(player, total);
        } else if (!hadItems || !hadUnsellable) {
            player.sendMessage(messages.text("sell.nothing"));
        }
    }

    /**
     * Called once when the menu closes (E, ESC, quit or plugin shutdown).
     */
    public void finish(UUID playerId, Player player, Inventory inventory, boolean notify) {
        long total = 0;
        List<ItemStack> returned = new ArrayList<>();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (slot == BUTTON_SLOT) {
                continue;
            }
            ItemStack item = inventory.getItem(slot);
            if (isEmpty(item)) {
                continue;
            }
            inventory.setItem(slot, null);
            long price = prices.price(item.getType());
            if (price <= 0) {
                returned.add(item);
                continue;
            }
            total = addSaturated(total, multiplySaturated(price, item.getAmount()));
        }
        inventory.setItem(BUTTON_SLOT, null);

        if (total > 0) {
            moneyService.addBalance(playerId, total);
            if (notify && player != null && player.isOnline()) {
                notifySold(player, total);
            }
        }
        returnItems(player, returned);
    }

    public void handleClose(Player player, SellMenuHolder holder, Inventory inventory) {
        if (!holder.markFinished()) {
            return;
        }
        SellSession session = sessions.get(player.getUniqueId());
        if (session != null && session.holder == holder) {
            sessions.remove(player.getUniqueId());
        }
        finish(player.getUniqueId(), player, inventory, true);
    }

    public void handleQuit(Player player) {
        SellSession session = sessions.remove(player.getUniqueId());
        if (session == null || !session.holder.markFinished()) {
            return;
        }
        finish(player.getUniqueId(), player, session.inventory, false);
    }

    /**
     * Sells everything still inside open menus before the plugin turns off.
     */
    public void shutdown() {
        List<SellSession> open = new ArrayList<>(sessions.values());
        sessions.clear();
        for (SellSession session : open) {
            if (!session.holder.markFinished()) {
                continue;
            }
            finish(session.holder.playerId(), null, session.inventory, false);
        }
    }

    public void refreshNextTick(Player player, Inventory inventory, SellMenuHolder holder) {
        if (!plugin.isEnabled()) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (holder.isFinished() || !player.isOnline()) {
                return;
            }
            if (player.getOpenInventory().getTopInventory() != inventory) {
                return;
            }
            updateButton(inventory);
        });
    }

    public long totalValue(Inventory inventory) {
        long total = 0;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (slot == BUTTON_SLOT) {
                continue;
            }
            ItemStack item = inventory.getItem(slot);
            if (isEmpty(item)) {
                continue;
            }
            long price = prices.price(item.getType());
            if (price <= 0) {
                continue;
            }
            total = addSaturated(total, multiplySaturated(price, item.getAmount()));
        }
        return total;
    }

    void updateButton(Inventory inventory) {
        long total = totalValue(inventory);
        List<String> lore = messages.lines("sell.button.lore", "money", MoneyFormat.detailed(total));
        inventory.setItem(BUTTON_SLOT, ItemStacks.item(Material.LIME_STAINED_GLASS_PANE,
                messages.text("sell.button.name"), lore));
    }

    private void notifySold(Player player, long total) {
        player.sendMessage(messages.text("sell.sold", "money", MoneyFormat.detailed(total)));
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.4f);
    }

    private void returnItems(Player player, List<ItemStack> items) {
        if (items.isEmpty()) {
            return;
        }
        if (player == null || player.getWorld() == null) {
            plugin.getLogger().log(Level.WARNING,
                    "Could not return " + items.size() + " unsellable item stack(s) because the player was unavailable.");
            return;
        }
        for (ItemStack item : items) {
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }
    }

    private static boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir() || item.getAmount() <= 0;
    }

    private static long multiplySaturated(long price, int amount) {
        if (price <= 0 || amount <= 0) {
            return 0;
        }
        if (price > Long.MAX_VALUE / amount) {
            return Long.MAX_VALUE;
        }
        return price * amount;
    }

    private static long addSaturated(long left, long right) {
        if (right > Long.MAX_VALUE - left) {
            return Long.MAX_VALUE;
        }
        return left + right;
    }

    private static final class SellSession {
        private final SellMenuHolder holder;
        private final Inventory inventory;

        private SellSession(SellMenuHolder holder, Inventory inventory) {
            this.holder = holder;
            this.inventory = inventory;
        }
    }
}
