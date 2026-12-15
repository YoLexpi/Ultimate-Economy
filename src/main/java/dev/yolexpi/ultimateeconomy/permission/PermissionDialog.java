package dev.yolexpi.ultimateeconomy.permission;

import dev.yolexpi.ultimateeconomy.message.Messages;
import dev.yolexpi.ultimateeconomy.util.Text;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Mojang/Paper dialog screens for the Permission Manager dashboard, rank
 * editor, search and preset confirmation.
 */
public final class PermissionDialog {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('\u00A7')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();
    private static final ClickCallback.Options CLICK_OPTIONS = ClickCallback.Options.builder()
            .uses(1)
            .lifetime(Duration.ofMinutes(30))
            .build();
    private static final int TEXT_WIDTH = 420;
    private static final int DASHBOARD_BUTTON_WIDTH = 180;
    private static final int RANK_BUTTON_WIDTH = 360;
    private static final int EXIT_BUTTON_WIDTH = 200;
    private static final int CONFIRM_BUTTON_WIDTH = 150;

    private final PermissionService service;
    private final PermissionManager manager;
    private final Messages messages;

    public PermissionDialog(PermissionService service, PermissionManager manager, Messages messages) {
        this.service = service;
        this.manager = manager;
        this.messages = messages;
    }

    public void openDashboard(Player player) {
        Set<String> catalog = service.catalog();
        List<ActionButton> actions = new ArrayList<>();
        for (PermissionManager.Rank rank : manager.getRanks()) {
            Map<String, Boolean> effective = manager.effectiveRankPermissions(rank.id(), catalog);
            int enabled = countEnabled(effective, catalog);
            int disabled = Math.max(0, catalog.size() - enabled);
            TextColor rankColor = rankColor(rank);
            Component label = Component.text(rank.displayName(), rankColor)
                    .decorate(TextDecoration.BOLD)
                    .append(Component.text("  " + enabled + " on", NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.BOLD, false));
            Component tooltip = message("permissions.dialog.rank-button-tooltip")
                    .append(Component.newline())
                    .append(Component.text(enabled + " enabled", NamedTextColor.GREEN))
                    .append(Component.text(" • ", NamedTextColor.DARK_GRAY))
                    .append(Component.text(disabled + " disabled", NamedTextColor.RED));
            actions.add(button(label, tooltip, DASHBOARD_BUTTON_WIDTH,
                    (clicker, view) -> openRank(clicker, rank.id(), "")));
        }
        for (PermissionManager.Preset preset : manager.getPresets()) {
            TextColor presetColor = hexColor(preset.color(), NamedTextColor.GOLD);
            String targetDisplay = manager.findRank(preset.targetRank())
                    .map(PermissionManager.Rank::displayName)
                    .orElse(PermissionManager.titleCase(preset.targetRank()));
            Component label = Component.text(preset.displayName(), presetColor)
                    .decorate(TextDecoration.BOLD);
            Component tooltip = message("permissions.dialog.preset-button-tooltip", "rank", targetDisplay)
                    .append(Component.newline())
                    .append(message("permissions.dialog.preset-replace"));
            actions.add(button(label, tooltip, DASHBOARD_BUTTON_WIDTH,
                    (clicker, view) -> openPresetConfirm(clicker, preset.id())));
        }

        List<DialogBody> body = List.of(
                DialogBody.plainMessage(message("permissions.dialog.dashboard-hint"), TEXT_WIDTH),
                DialogBody.plainMessage(message("permissions.dialog.dashboard-summary",
                        "ranks", Integer.toString(manager.getRanks().size()),
                        "presets", Integer.toString(manager.getPresets().size()),
                        "permissions", Integer.toString(catalog.size())), TEXT_WIDTH)
        );
        ActionButton close = button(message("permissions.dialog.close-button"),
                message("permissions.dialog.close-tooltip"), EXIT_BUTTON_WIDTH,
                (clicker, view) -> clicker.closeDialog());
        showMultiAction(player, message("permissions.dialog.dashboard-title"), body, List.of(), actions, 2, close);
    }

    private void openRank(Player player, String rankId, String rawQuery) {
        Optional<PermissionManager.Rank> maybeRank = manager.findRank(rankId);
        if (maybeRank.isEmpty()) {
            openDashboard(player);
            return;
        }
        PermissionManager.Rank rank = maybeRank.get();
        String query = PermissionRules.sanitizeQuery(rawQuery);
        Set<String> catalog = service.catalog();
        Map<String, Boolean> effective = manager.effectiveRankPermissions(rank.id(), catalog);
        List<String> shownNodes = new ArrayList<>(PermissionRules.filterNodes(catalog, query));
        String normalizedQuery = PermissionRules.normalizeNode(query);
        boolean customQuery = PermissionRules.looksLikeNode(query) && !catalog.contains(normalizedQuery);
        if (customQuery && !shownNodes.contains(normalizedQuery)) {
            shownNodes.add(normalizedQuery);
        }

        int enabled = countEnabled(effective, catalog);
        int disabled = Math.max(0, catalog.size() - enabled);
        List<DialogBody> body = new ArrayList<>();
        body.add(DialogBody.plainMessage(message("permissions.dialog.rank-summary",
                "enabled", Integer.toString(enabled),
                "disabled", Integer.toString(disabled),
                "total", Integer.toString(catalog.size())), TEXT_WIDTH));
        if (!query.isEmpty()) {
            body.add(DialogBody.plainMessage(message("permissions.dialog.search-results",
                    "shown", Integer.toString(shownNodes.size()),
                    "total", Integer.toString(catalog.size()),
                    "query", Text.stripColor(query)), TEXT_WIDTH));
            if (shownNodes.isEmpty()) {
                body.add(DialogBody.plainMessage(message("permissions.dialog.no-results"), TEXT_WIDTH));
            }
        }
        body.add(DialogBody.plainMessage(message("permissions.dialog.rank-hint"), TEXT_WIDTH));

        List<DialogInput> inputs = List.of(
                DialogInput.text("search", message("permissions.dialog.search-label"))
                        .width(RANK_BUTTON_WIDTH)
                        .initial(query)
                        .maxLength(80)
                        .build()
        );
        List<ActionButton> actions = new ArrayList<>();
        actions.add(button(message("permissions.dialog.search-button"),
                message("permissions.dialog.search-tooltip"), RANK_BUTTON_WIDTH, (clicker, view) -> {
                    String nextQuery = PermissionRules.sanitizeQuery(view.getText("search"));
                    openRank(clicker, rank.id(), nextQuery);
                }));
        for (String node : shownNodes) {
            boolean on = effective.getOrDefault(node, false);
            boolean custom = !catalog.contains(node);
            TextColor color = on ? NamedTextColor.GREEN : NamedTextColor.RED;
            Component label = Component.text(on ? "✔ " : "✘ ", color)
                    .decorate(TextDecoration.BOLD)
                    .append(Component.text(node, color).decoration(TextDecoration.BOLD, false));
            Component tooltip = Component.text(node, color)
                    .append(Component.newline())
                    .append(message(on ? "permissions.dialog.toggle-on-tooltip"
                            : "permissions.dialog.toggle-off-tooltip"));
            if (custom) {
                tooltip = tooltip.append(Component.newline())
                        .append(message("permissions.dialog.custom-tooltip"));
            }
            final String nodeKey = node;
            actions.add(button(label, tooltip, RANK_BUTTON_WIDTH, (clicker, view) -> {
                String returnQuery = PermissionRules.sanitizeQuery(view.getText("search"));
                service.toggleRankPermission(rank.id(), nodeKey);
                openRank(clicker, rank.id(), returnQuery);
            }));
        }
        ActionButton back = button(message("permissions.dialog.back-button"),
                message("permissions.dialog.back-tooltip"), EXIT_BUTTON_WIDTH,
                (clicker, view) -> openDashboard(clicker));
        Component title = Component.text(rank.displayName(), rankColor(rank)).decorate(TextDecoration.BOLD);
        showMultiAction(player, title, body, inputs, actions, 1, back);
    }

    private void openPresetConfirm(Player player, String presetId) {
        Optional<PermissionManager.Preset> maybePreset = manager.findPreset(presetId);
        if (maybePreset.isEmpty()) {
            openDashboard(player);
            return;
        }
        PermissionManager.Preset preset = maybePreset.get();
        String targetName = manager.findRank(preset.targetRank())
                .map(PermissionManager.Rank::displayName)
                .orElse(PermissionManager.titleCase(preset.targetRank()));
        Set<String> catalog = service.catalog();
        Map<String, Boolean> expanded = PermissionManager.expandLayer(preset.permissions(), catalog);
        int enabled = countEnabled(expanded, catalog);
        int disabled = Math.max(0, catalog.size() - enabled);
        List<DialogBody> body = List.of(
                DialogBody.plainMessage(message("permissions.dialog.preset-confirm",
                        "preset", preset.displayName(), "rank", targetName), TEXT_WIDTH),
                DialogBody.plainMessage(message("permissions.dialog.preset-replace"), TEXT_WIDTH),
                DialogBody.plainMessage(message("permissions.dialog.preset-summary",
                        "enabled", Integer.toString(enabled),
                        "disabled", Integer.toString(disabled)), TEXT_WIDTH)
        );
        ActionButton yes = button(message("permissions.dialog.apply-preset-button"),
                message("permissions.dialog.apply-preset-tooltip"), CONFIRM_BUTTON_WIDTH, (clicker, view) -> {
                    String appliedRankId = service.applyPreset(preset.id());
                    String appliedName = manager.findRank(appliedRankId)
                            .map(PermissionManager.Rank::displayName)
                            .orElse(targetName);
                    clicker.sendMessage(messages.text("permissions.preset-applied",
                            "preset", preset.displayName(), "rank", appliedName));
                    openRank(clicker, appliedRankId, "");
                });
        ActionButton no = button(message("permissions.dialog.cancel-button"),
                message("permissions.dialog.cancel-tooltip"), CONFIRM_BUTTON_WIDTH,
                (clicker, view) -> openDashboard(clicker));
        Component title = Component.text(preset.displayName(), hexColor(preset.color(), NamedTextColor.GOLD))
                .decorate(TextDecoration.BOLD);
        showConfirmation(player, title, body, yes, no);
    }

    private void showMultiAction(Player player, Component title, List<DialogBody> body, List<DialogInput> inputs,
                                 List<ActionButton> actions, int columns, ActionButton exitAction) {
        DialogBase base = DialogBase.builder(title)
                .canCloseWithEscape(true)
                .pause(false)
                .afterAction(DialogBase.DialogAfterAction.NONE)
                .body(body)
                .inputs(inputs)
                .build();
        DialogType type = DialogType.multiAction(actions, exitAction, columns);
        Dialog dialog = Dialog.create(factory -> factory.empty().base(base).type(type));
        player.showDialog(dialog);
    }

    private void showConfirmation(Player player, Component title, List<DialogBody> body,
                                  ActionButton yesButton, ActionButton noButton) {
        DialogBase base = DialogBase.builder(title)
                .canCloseWithEscape(true)
                .pause(false)
                .afterAction(DialogBase.DialogAfterAction.NONE)
                .body(body)
                .inputs(List.of())
                .build();
        DialogType type = DialogType.confirmation(yesButton, noButton);
        Dialog dialog = Dialog.create(factory -> factory.empty().base(base).type(type));
        player.showDialog(dialog);
    }

    private ActionButton button(Component label, Component tooltip, int width,
                                BiConsumer<Player, DialogResponseView> handler) {
        DialogAction action = DialogAction.customClick((view, audience) -> {
            if (!(audience instanceof Player player)) {
                return;
            }
            service.runDialogAction(player, () -> {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5F, 1.2F);
                handler.accept(player, view);
            });
        }, CLICK_OPTIONS);
        return ActionButton.builder(label)
                .tooltip(tooltip)
                .width(width)
                .action(action)
                .build();
    }

    private Component message(String key, String... placeholders) {
        return legacy(messages.text(key, placeholders));
    }

    private static Component legacy(String text) {
        return LEGACY.deserialize(text == null ? "" : text);
    }

    private static TextColor rankColor(PermissionManager.Rank rank) {
        return hexColor(rank.color(), NamedTextColor.GRAY);
    }

    private static TextColor hexColor(String hex, TextColor fallback) {
        if (!Text.isHexColor(hex)) {
            return fallback;
        }
        return TextColor.color(Integer.parseInt(hex.substring(1), 16));
    }

    private static int countEnabled(Map<String, Boolean> effective, Set<String> catalog) {
        int enabled = 0;
        for (String node : catalog) {
            if (effective.getOrDefault(node, false)) {
                enabled++;
            }
        }
        return enabled;
    }
}
