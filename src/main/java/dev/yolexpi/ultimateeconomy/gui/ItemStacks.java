package dev.yolexpi.ultimateeconomy.gui;

import dev.yolexpi.ultimateeconomy.util.Text;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class ItemStacks {
    private ItemStacks() {
    }

    @SuppressWarnings("deprecation")
    public static ItemStack item(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Text.color(name));
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(Text.colorLines(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack filler() {
        return item(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
    }
}
