package dev.yolexpi.ultimateeconomy.gui;

import java.util.Objects;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * Marks inventories owned by the feature menu and stores their view state.
 */
public final class FeatureMenuHolder implements InventoryHolder {
    public enum View {
        MAIN,
        DETAIL
    }

    private final View view;
    private final int page;
    private final String featureId;
    private Inventory inventory;

    private FeatureMenuHolder(View view, int page, String featureId) {
        this.view = Objects.requireNonNull(view, "view");
        this.page = Math.max(0, page);
        this.featureId = featureId;
    }

    public static FeatureMenuHolder main(int page) {
        return new FeatureMenuHolder(View.MAIN, page, null);
    }

    public static FeatureMenuHolder detail(String featureId, int page) {
        return new FeatureMenuHolder(View.DETAIL, page, Objects.requireNonNull(featureId, "featureId"));
    }

    public View view() {
        return view;
    }

    public int page() {
        return page;
    }

    public String featureId() {
        return featureId;
    }

    void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
