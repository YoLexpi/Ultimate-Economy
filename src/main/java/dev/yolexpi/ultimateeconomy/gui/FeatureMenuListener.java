package dev.yolexpi.ultimateeconomy.gui;

import dev.yolexpi.ultimateeconomy.feature.Feature;
import dev.yolexpi.ultimateeconomy.feature.FeatureService;
import dev.yolexpi.ultimateeconomy.feature.FeatureState;
import dev.yolexpi.ultimateeconomy.message.Messages;
import java.util.Objects;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;

public final class FeatureMenuListener implements Listener {
    private final FeatureService featureService;
    private final FeatureMenu featureMenu;
    private final Messages messages;

    public FeatureMenuListener(FeatureService featureService, FeatureMenu featureMenu, Messages messages) {
        this.featureService = Objects.requireNonNull(featureService, "featureService");
        this.featureMenu = Objects.requireNonNull(featureMenu, "featureMenu");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = false)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof FeatureMenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= top.getSize()) {
            return;
        }

        if (holder.view() == FeatureMenuHolder.View.MAIN) {
            handleMainClick(event, player, holder, top, rawSlot);
        } else {
            handleDetailClick(event, player, holder, top, rawSlot);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = false)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof FeatureMenuHolder) {
            event.setCancelled(true);
        }
    }

    private void handleMainClick(InventoryClickEvent event, Player player, FeatureMenuHolder holder,
                                 Inventory top, int rawSlot) {
        if (rawSlot == FeatureMenu.PREVIOUS_SLOT && holder.page() > 0) {
            clickSound(player, 1.1f);
            featureMenu.openMain(player, holder.page() - 1);
            return;
        }
        if (rawSlot == FeatureMenu.NEXT_SLOT && holder.page() + 1 < featureMenu.totalPages()) {
            clickSound(player, 1.1f);
            featureMenu.openMain(player, holder.page() + 1);
            return;
        }

        Feature feature = featureMenu.featureAt(holder, rawSlot);
        if (feature == null) {
            return;
        }

        if (event.isRightClick() && event.isShiftClick()) {
            FeatureState newState = featureService.toggleDisabled(feature.id());
            featureMenu.refresh(top, holder);
            notifyStateChange(player, feature, newState);
            return;
        }
        if (event.isRightClick()) {
            FeatureState newState = featureService.toggleMaintenance(feature.id());
            featureMenu.refresh(top, holder);
            notifyStateChange(player, feature, newState);
            return;
        }
        if (event.isLeftClick()) {
            clickSound(player, 1.2f);
            featureMenu.openDetail(player, feature, holder.page());
        }
    }

    private void handleDetailClick(InventoryClickEvent event, Player player, FeatureMenuHolder holder,
                                   Inventory top, int rawSlot) {
        Feature feature = featureService.getFeature(holder.featureId());
        if (feature == null) {
            featureMenu.openMain(player, holder.page());
            return;
        }
        if (!event.isLeftClick() && !event.isRightClick()) {
            return;
        }

        if (rawSlot == FeatureMenu.DETAIL_MAINTENANCE_SLOT) {
            FeatureState newState = featureService.toggleMaintenance(feature.id());
            featureMenu.refresh(top, holder);
            notifyStateChange(player, feature, newState);
        } else if (rawSlot == FeatureMenu.DETAIL_DISABLE_SLOT) {
            FeatureState newState = featureService.toggleDisabled(feature.id());
            featureMenu.refresh(top, holder);
            notifyStateChange(player, feature, newState);
        } else if (rawSlot == FeatureMenu.DETAIL_BACK_SLOT) {
            clickSound(player, 1.1f);
            featureMenu.openMain(player, holder.page());
        }
    }

    private void notifyStateChange(Player player, Feature feature, FeatureState newState) {
        String key = switch (newState) {
            case ENABLED -> "feature.toggle.enabled";
            case MAINTENANCE -> "feature.toggle.maintenance";
            case DISABLED -> "feature.toggle.disabled";
        };
        player.sendMessage(messages.text(key, "feature", feature.name()));
        float pitch = switch (newState) {
            case ENABLED -> 1.3f;
            case MAINTENANCE -> 1.0f;
            case DISABLED -> 0.7f;
        };
        clickSound(player, pitch);
    }

    private static void clickSound(Player player, float pitch) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, pitch);
    }
}
