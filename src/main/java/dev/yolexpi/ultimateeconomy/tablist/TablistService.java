package dev.yolexpi.ultimateeconomy.tablist;

import dev.yolexpi.ultimateeconomy.feature.Feature;
import dev.yolexpi.ultimateeconomy.feature.FeatureService;
import dev.yolexpi.ultimateeconomy.feature.FeatureState;
import dev.yolexpi.ultimateeconomy.feature.FeatureStateListener;
import dev.yolexpi.ultimateeconomy.money.MoneyFormat;
import dev.yolexpi.ultimateeconomy.money.MoneyService;
import dev.yolexpi.ultimateeconomy.placeholder.PlaceholderResolver;
import dev.yolexpi.ultimateeconomy.placeholder.Placeholders;
import dev.yolexpi.ultimateeconomy.util.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Shows the configurable tablist (player list) for online players.
 *
 * Enabled: every player sees the configured header, footer, player names and
 * player list order.
 * Maintenance: only players with a maintenance bypass permission see the
 * header and footer. Player list names and sorting stay vanilla.
 * Disabled: the vanilla tablist is restored for everyone.
 */
@SuppressWarnings("deprecation") // Legacy String methods work on Paper 1.21.11 and Paper 26.x.
public final class TablistService implements Listener {
    public static final String FEATURE_ID = "tablist";
    static final String MONEY_PLACEHOLDER = "%ue_money%";
    static final String MONEY_PLACEHOLDER_ALIAS = "%ultimateeconomy_money%";

    private final Plugin plugin;
    private final FeatureService featureService;
    private final TablistConfig config;
    private final MoneyService moneyService;
    private final PlaceholderResolver placeholders;
    private final Map<UUID, RenderedTab> renderedTabs = new HashMap<>();
    private final Map<UUID, String> appliedNames = new HashMap<>();
    private boolean ordersApplied;
    private FeatureStateListener stateListener;
    private BukkitTask updateTask;

    public TablistService(Plugin plugin, FeatureService featureService, TablistConfig config,
                          MoneyService moneyService) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.featureService = Objects.requireNonNull(featureService, "featureService");
        this.config = Objects.requireNonNull(config, "config");
        this.moneyService = Objects.requireNonNull(moneyService, "moneyService");
        this.placeholders = Placeholders.create(plugin, "Tablist");
    }

    public void start() {
        if (stateListener != null) {
            return;
        }
        stateListener = (feature, previousState, newState) -> {
            if (FEATURE_ID.equals(feature.id())) {
                updateAllOnline();
            }
        };
        featureService.addStateListener(stateListener);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        int interval = config.updateIntervalTicks();
        updateTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::updateAllOnline, interval, interval);
        updateAllOnline();
    }

    public void shutdown() {
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
        if (stateListener != null) {
            featureService.removeStateListener(stateListener);
            stateListener = null;
        }
        HandlerList.unregisterAll(this);
        resetFormatting();
        for (Player player : new ArrayList<>(plugin.getServer().getOnlinePlayers())) {
            try {
                player.setPlayerListHeaderFooter("", "");
            } catch (RuntimeException exception) {
                plugin.getLogger().log(Level.WARNING,
                        "Could not clear the tablist for " + player.getName() + ".", exception);
            }
        }
        renderedTabs.clear();
        appliedNames.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        renderedTabs.remove(playerId);
        appliedNames.remove(playerId);
        scheduleRefresh();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        renderedTabs.remove(playerId);
        appliedNames.remove(playerId);
        scheduleRefresh();
    }

    private void scheduleRefresh() {
        if (updateTask == null || !plugin.isEnabled()) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, this::updateAllOnline);
    }

    public void updateAllOnline() {
        if (updateTask == null) {
            return;
        }
        Feature feature = featureService.getFeature(FEATURE_ID);
        if (feature == null) {
            try {
                resetFormatting();
            } catch (RuntimeException exception) {
                plugin.getLogger().log(Level.WARNING, "Could not reset tablist player names.", exception);
            }
            for (Player player : new ArrayList<>(plugin.getServer().getOnlinePlayers())) {
                clearSafely(player);
            }
            return;
        }

        FeatureState state = featureService.getState(feature);
        boolean enabled = state == FeatureState.ENABLED;
        try {
            if (enabled) {
                applyFormatting();
            } else {
                resetFormatting();
            }
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not update tablist player names.", exception);
        }

        for (Player player : new ArrayList<>(plugin.getServer().getOnlinePlayers())) {
            try {
                boolean visible = enabled || (state == FeatureState.MAINTENANCE
                        && featureService.canBypassMaintenance(feature, player));
                if (visible) {
                    renderTablist(player);
                } else {
                    clearTablist(player);
                }
            } catch (RuntimeException exception) {
                plugin.getLogger().log(Level.WARNING,
                        "Could not update the tablist for " + player.getName() + ".", exception);
            }
        }
    }

    private void clearSafely(Player player) {
        try {
            clearTablist(player);
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING,
                    "Could not clear the tablist for " + player.getName() + ".", exception);
        }
    }

    private void applyFormatting() {
        List<Player> online = new ArrayList<>(plugin.getServer().getOnlinePlayers());
        int onlineCount = online.size();
        int maxOnline = plugin.getServer().getMaxPlayers();
        String format = config.playerListFormat();

        if (format.isBlank()) {
            if (!appliedNames.isEmpty()) {
                for (Player player : online) {
                    if (appliedNames.remove(player.getUniqueId()) != null) {
                        resetPlayerName(player);
                    }
                }
                appliedNames.clear();
            }
        } else {
            for (Player player : online) {
                try {
                    String name = renderPlayerName(player, onlineCount, maxOnline);
                    if (!name.equals(appliedNames.get(player.getUniqueId()))) {
                        player.setPlayerListName(name);
                        appliedNames.put(player.getUniqueId(), name);
                    }
                } catch (RuntimeException exception) {
                    plugin.getLogger().log(Level.WARNING,
                            "Could not format the tablist name for " + player.getName() + ".", exception);
                }
            }
        }
        applySorting(online);
    }

    private String renderPlayerName(Player player, int onlineCount, int maxOnline) {
        String withBuiltIns = applyPlaceholders(config.playerListFormat(), player.getName(),
                moneyService.getBalance(player.getUniqueId()), player.getPing(), onlineCount, maxOnline);
        String resolved = placeholders.apply(player, withBuiltIns);
        String colored = Text.color(resolved == null ? "" : resolved)
                .replace("\r\n", " ")
                .replace('\r', ' ')
                .replace('\n', ' ');
        if (Text.stripColor(colored).trim().isEmpty()) {
            return player.getName();
        }
        return colored;
    }

    private void applySorting(List<Player> online) {
        TablistSort sort = config.sort();
        if (sort == TablistSort.NONE) {
            if (ordersApplied) {
                for (Player player : online) {
                    if (player.getPlayerListOrder() != 0) {
                        player.setPlayerListOrder(0);
                    }
                }
                ordersApplied = false;
            }
            return;
        }

        Comparator<Player> byName = Comparator
                .comparing((Player player) -> player.getName().toLowerCase(Locale.ROOT))
                .thenComparing(Player::getName)
                .thenComparing(player -> player.getUniqueId().toString());
        List<Player> sorted = new ArrayList<>(online);
        if (sort == TablistSort.MONEY) {
            sorted.sort(Comparator
                    .comparingLong((Player player) -> moneyService.getBalance(player.getUniqueId()))
                    .reversed()
                    .thenComparing(byName));
        } else {
            sorted.sort(byName);
        }
        for (int index = 0; index < sorted.size(); index++) {
            Player player = sorted.get(index);
            if (player.getPlayerListOrder() != index) {
                player.setPlayerListOrder(index);
            }
        }
        ordersApplied = true;
    }

    private void resetFormatting() {
        boolean hadNames = !appliedNames.isEmpty();
        if (!hadNames && !ordersApplied) {
            return;
        }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (appliedNames.containsKey(player.getUniqueId())) {
                resetPlayerName(player);
            }
            if (ordersApplied && player.getPlayerListOrder() != 0) {
                player.setPlayerListOrder(0);
            }
        }
        appliedNames.clear();
        ordersApplied = false;
    }

    private void resetPlayerName(Player player) {
        try {
            player.setPlayerListName(null);
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING,
                    "Could not reset the tablist name for " + player.getName() + ".", exception);
        }
    }

    private void renderTablist(Player viewer) {
        int onlineCount = plugin.getServer().getOnlinePlayers().size();
        int maxOnline = plugin.getServer().getMaxPlayers();
        String header = renderLines(viewer, config.header(), onlineCount, maxOnline);
        String footer = renderLines(viewer, config.footer(), onlineCount, maxOnline);
        RenderedTab current = renderedTabs.get(viewer.getUniqueId());
        if (current != null && current.header().equals(header) && current.footer().equals(footer)) {
            return;
        }
        viewer.setPlayerListHeaderFooter(header, footer);
        renderedTabs.put(viewer.getUniqueId(), new RenderedTab(header, footer));
    }

    private String renderLines(Player viewer, List<String> lines, int onlineCount, int maxOnline) {
        if (lines.isEmpty()) {
            return "";
        }
        String joined = String.join("\n", lines);
        String withBuiltIns = applyPlaceholders(joined, viewer.getName(),
                moneyService.getBalance(viewer.getUniqueId()), viewer.getPing(), onlineCount, maxOnline);
        String resolved = placeholders.apply(viewer, withBuiltIns);
        return Text.color(resolved == null ? "" : resolved)
                .replace("\r\n", "\n")
                .replace('\r', '\n');
    }

    private void clearTablist(Player viewer) {
        RenderedTab current = renderedTabs.get(viewer.getUniqueId());
        if (current != null && current.isEmpty()) {
            return;
        }
        viewer.setPlayerListHeaderFooter("", "");
        renderedTabs.put(viewer.getUniqueId(), RenderedTab.EMPTY);
    }

    static String applyPlaceholders(String text, String playerName, long balance, int ping,
                                    int online, int maxOnline) {
        if (text == null || text.indexOf('%') < 0) {
            return text == null ? "" : text;
        }
        String result = text;
        result = result.replace("%max_online%", Integer.toString(maxOnline));
        result = result.replace("%online%", Integer.toString(online));
        result = result.replace("%player%", playerName == null ? "" : playerName);
        result = result.replace("%ping%", Integer.toString(ping));
        String money = MoneyFormat.compact(balance);
        return result.replace(MONEY_PLACEHOLDER, money).replace(MONEY_PLACEHOLDER_ALIAS, money);
    }

    private record RenderedTab(String header, String footer) {
        private static final RenderedTab EMPTY = new RenderedTab("", "");

        private boolean isEmpty() {
            return header.isEmpty() && footer.isEmpty();
        }
    }
}
