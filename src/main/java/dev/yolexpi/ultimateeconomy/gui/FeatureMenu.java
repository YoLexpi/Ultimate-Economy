package dev.yolexpi.ultimateeconomy.gui;

import dev.yolexpi.ultimateeconomy.feature.Feature;
import dev.yolexpi.ultimateeconomy.feature.FeatureService;
import dev.yolexpi.ultimateeconomy.feature.FeatureState;
import dev.yolexpi.ultimateeconomy.message.Messages;
import dev.yolexpi.ultimateeconomy.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * Builds and refreshes the /ue features chest menus.
 */
@SuppressWarnings("deprecation") // Legacy String menus stay compatible with Adventure 4 and 5.
public final class FeatureMenu {
    public static final int PAGE_SIZE = 28;

    static final int MAIN_SIZE = 54;
    static final int DETAIL_SIZE = 27;

    static final int HEADER_SLOT = 4;
    static final int EMPTY_SLOT = 22;
    static final int PREVIOUS_SLOT = 45;
    static final int PAGE_SLOT = 49;
    static final int NEXT_SLOT = 53;

    static final int DETAIL_INFO_SLOT = 4;
    static final int DETAIL_MAINTENANCE_SLOT = 11;
    static final int DETAIL_DISABLE_SLOT = 15;
    static final int DETAIL_BACK_SLOT = 22;

    private static final int[] CONTENT_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private final FeatureService featureService;
    private final Messages messages;

    public FeatureMenu(FeatureService featureService, Messages messages) {
        this.featureService = Objects.requireNonNull(featureService, "featureService");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    public void openMain(Player player) {
        openMain(player, 0);
    }

    public void openMain(Player player, int requestedPage) {
        int page = clampPage(requestedPage, featureService.getFeatures().size());
        FeatureMenuHolder holder = FeatureMenuHolder.main(page);
        Inventory inventory = Bukkit.createInventory(holder, MAIN_SIZE, messages.text("menu.main-title"));
        holder.inventory(inventory);
        renderMain(inventory, holder);
        player.openInventory(inventory);
    }

    public void openDetail(Player player, Feature feature, int returnPage) {
        if (feature == null) {
            openMain(player, returnPage);
            return;
        }
        FeatureMenuHolder holder = FeatureMenuHolder.detail(feature.id(), returnPage);
        Inventory inventory = Bukkit.createInventory(holder, DETAIL_SIZE, detailTitle(feature));
        holder.inventory(inventory);
        renderDetail(inventory, holder, feature);
        player.openInventory(inventory);
    }

    public void refresh(Inventory inventory, FeatureMenuHolder holder) {
        if (holder.view() == FeatureMenuHolder.View.MAIN) {
            renderMain(inventory, holder);
            return;
        }
        Feature feature = featureService.getFeature(holder.featureId());
        if (feature == null) {
            return;
        }
        renderDetail(inventory, holder, feature);
    }

    public int totalPages() {
        return totalPages(featureService.getFeatures().size());
    }

    public Feature featureAt(FeatureMenuHolder holder, int rawSlot) {
        if (holder.view() != FeatureMenuHolder.View.MAIN) {
            return null;
        }
        int contentIndex = contentIndex(rawSlot);
        if (contentIndex < 0) {
            return null;
        }
        List<Feature> features = featureService.getFeatures();
        int index = holder.page() * PAGE_SIZE + contentIndex;
        if (index < 0 || index >= features.size()) {
            return null;
        }
        return features.get(index);
    }

    static int clampPage(int requestedPage, int featureCount) {
        int lastPage = totalPages(featureCount) - 1;
        return Math.max(0, Math.min(requestedPage, lastPage));
    }

    static int totalPages(int featureCount) {
        return Math.max(1, (int) Math.ceil(featureCount / (double) PAGE_SIZE));
    }

    static int contentIndex(int rawSlot) {
        for (int index = 0; index < CONTENT_SLOTS.length; index++) {
            if (CONTENT_SLOTS[index] == rawSlot) {
                return index;
            }
        }
        return -1;
    }

    private void renderMain(Inventory inventory, FeatureMenuHolder holder) {
        List<Feature> features = featureService.getFeatures();
        int totalPages = totalPages(features.size());
        int page = clampPage(holder.page(), features.size());

        fillMainFrame(inventory);
        inventory.setItem(HEADER_SLOT, ItemStacks.item(Material.NETHER_STAR,
                messages.text("menu.header.name"),
                messages.lines("menu.header.lore", "count", String.valueOf(features.size()))));

        if (features.isEmpty()) {
            inventory.setItem(EMPTY_SLOT, ItemStacks.item(Material.PAPER,
                    messages.text("menu.empty.name"),
                    messages.lines("menu.empty.lore")));
        } else {
            int start = page * PAGE_SIZE;
            int end = Math.min(start + PAGE_SIZE, features.size());
            for (int index = start; index < end; index++) {
                inventory.setItem(CONTENT_SLOTS[index - start], featureItem(features.get(index)));
            }

            inventory.setItem(PAGE_SLOT, ItemStacks.item(Material.PAPER,
                    messages.text("menu.page.name",
                            "page", String.valueOf(page + 1),
                            "pages", String.valueOf(totalPages)),
                    messages.lines("menu.page.lore",
                            "page", String.valueOf(page + 1),
                            "pages", String.valueOf(totalPages),
                            "shown", String.valueOf(end - start),
                            "total", String.valueOf(features.size()))));
        }

        if (page > 0) {
            inventory.setItem(PREVIOUS_SLOT, ItemStacks.item(Material.ARROW,
                    messages.text("menu.previous.name"),
                    messages.lines("menu.previous.lore", "page", String.valueOf(page))));
        }
        if (page < totalPages - 1) {
            inventory.setItem(NEXT_SLOT, ItemStacks.item(Material.ARROW,
                    messages.text("menu.next.name"),
                    messages.lines("menu.next.lore", "page", String.valueOf(page + 2))));
        }
    }

    private void fillMainFrame(Inventory inventory) {
        for (int slot = 0; slot < 9; slot++) {
            inventory.setItem(slot, ItemStacks.filler());
            inventory.setItem(MAIN_SIZE - 9 + slot, ItemStacks.filler());
        }
        for (int row = 1; row <= 4; row++) {
            inventory.setItem(row * 9, ItemStacks.filler());
            inventory.setItem(row * 9 + 8, ItemStacks.filler());
        }
    }

    private ItemStack featureItem(Feature feature) {
        FeatureState state = featureService.getState(feature.id());
        List<String> lore = new ArrayList<>();
        for (String line : Text.wrap(feature.description(), 34)) {
            lore.add(messages.text("menu.feature.description-format", "line", line));
        }
        if (!lore.isEmpty()) {
            lore.add("");
        }
        lore.add(messages.text("menu.feature.status", "status", stateValue(state)));
        List<String> controls = messages.lines("menu.feature.controls");
        if (!controls.isEmpty()) {
            lore.add("");
            lore.addAll(controls);
        }
        return ItemStacks.item(feature.icon(),
                messages.text("menu.feature.name", "feature", feature.name()),
                lore);
    }

    private void renderDetail(Inventory inventory, FeatureMenuHolder holder, Feature feature) {
        FeatureState state = featureService.getState(feature.id());
        fillDetailFrame(inventory);

        List<String> infoLore = new ArrayList<>();
        for (String line : Text.wrap(feature.description(), 34)) {
            infoLore.add(messages.text("menu.detail.description-format", "line", line));
        }
        if (!infoLore.isEmpty()) {
            infoLore.add("");
        }
        infoLore.add(messages.text("menu.detail.status", "status", stateValue(state)));
        infoLore.add(messages.text("menu.detail.id", "id", feature.id()));
        inventory.setItem(DETAIL_INFO_SLOT, ItemStacks.item(feature.icon(),
                messages.text("menu.feature.name", "feature", feature.name()),
                infoLore));

        boolean maintenance = state == FeatureState.MAINTENANCE;
        inventory.setItem(DETAIL_MAINTENANCE_SLOT, ItemStacks.item(
                maintenance ? Material.YELLOW_DYE : Material.GRAY_DYE,
                messages.text("menu.detail.maintenance.name"),
                messages.lines("menu.detail.maintenance.lore",
                        "feature", feature.name(),
                        "maintenance-message", messages.text("feature.maintenance", "feature", feature.name()),
                        "state", messages.text(maintenance
                                ? "menu.detail.maintenance.state-active"
                                : "menu.detail.maintenance.state-inactive"),
                        "click", messages.text(maintenance
                                ? "menu.detail.maintenance.click-turn-off"
                                : "menu.detail.maintenance.click-turn-on"))));

        boolean disabled = state == FeatureState.DISABLED;
        inventory.setItem(DETAIL_DISABLE_SLOT, ItemStacks.item(
                disabled ? Material.RED_DYE : Material.GRAY_DYE,
                messages.text("menu.detail.disable.name"),
                messages.lines("menu.detail.disable.lore",
                        "state", messages.text(disabled
                                ? "menu.detail.disable.state-active"
                                : "menu.detail.disable.state-inactive"),
                        "click", messages.text(disabled
                                ? "menu.detail.disable.click-enable"
                                : "menu.detail.disable.click-disable"))));

        inventory.setItem(DETAIL_BACK_SLOT, ItemStacks.item(Material.ARROW,
                messages.text("menu.detail.back.name"),
                messages.lines("menu.detail.back.lore")));
    }

    private void fillDetailFrame(Inventory inventory) {
        for (int slot = 0; slot < 9; slot++) {
            inventory.setItem(slot, ItemStacks.filler());
            inventory.setItem(DETAIL_SIZE - 9 + slot, ItemStacks.filler());
        }
        inventory.setItem(9, ItemStacks.filler());
        inventory.setItem(17, ItemStacks.filler());
        inventory.setItem(10, ItemStacks.filler());
        inventory.setItem(12, ItemStacks.filler());
        inventory.setItem(13, ItemStacks.filler());
        inventory.setItem(14, ItemStacks.filler());
        inventory.setItem(16, ItemStacks.filler());
    }

    private String detailTitle(Feature feature) {
        String cleanName = Text.truncate(Text.stripColor(feature.name()), 24);
        return messages.text("menu.detail-title", "feature", cleanName);
    }

    private String stateValue(FeatureState state) {
        return switch (state) {
            case ENABLED -> messages.text("status.enabled");
            case MAINTENANCE -> messages.text("status.maintenance");
            case DISABLED -> messages.text("status.disabled");
        };
    }
}
