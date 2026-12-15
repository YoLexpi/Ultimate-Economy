package dev.yolexpi.ultimateeconomy.scoreboard;

import dev.yolexpi.ultimateeconomy.feature.Feature;
import dev.yolexpi.ultimateeconomy.feature.FeatureService;
import dev.yolexpi.ultimateeconomy.feature.FeatureState;
import dev.yolexpi.ultimateeconomy.feature.FeatureStateListener;
import dev.yolexpi.ultimateeconomy.money.MoneyFormat;
import dev.yolexpi.ultimateeconomy.money.MoneyService;
import dev.yolexpi.ultimateeconomy.util.Text;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

/**
 * Shows the configurable sidebar scoreboard for every online player.
 *
 * Enabled: every player sees the sidebar.
 * Maintenance: only players with the maintenance bypass permission see it.
 * Disabled: nobody sees it and the sidebar is removed from online players.
 */
@SuppressWarnings("deprecation") // Legacy String display methods work on both Paper 1.21.11 and Paper 26.x.
public final class ScoreboardService implements Listener {
    public static final String FEATURE_ID = "scoreboard";
    static final String OBJECTIVE_NAME = "ue_sidebar";
    static final String MONEY_PLACEHOLDER = "%ue_money%";
    static final String MONEY_PLACEHOLDER_ALIAS = "%ultimateeconomy_money%";

    /**
     * Invisible score holder keys. Every sidebar line uses its own team prefix,
     * so lines can repeat, stay blank and use hex colors without flicker.
     */
    static final String[] LINE_KEYS = {
            "\u00A70", "\u00A71", "\u00A72", "\u00A73", "\u00A74",
            "\u00A75", "\u00A76", "\u00A77", "\u00A78", "\u00A79",
            "\u00A7a", "\u00A7b", "\u00A7c", "\u00A7d", "\u00A7e"
    };

    private final Plugin plugin;
    private final FeatureService featureService;
    private final ScoreboardConfig config;
    private final MoneyService moneyService;
    private final PlaceholderResolver placeholders;
    private final Map<UUID, PlayerBoard> boards = new HashMap<>();
    private FeatureStateListener stateListener;
    private BukkitTask updateTask;

    public ScoreboardService(Plugin plugin, FeatureService featureService, ScoreboardConfig config,
                             MoneyService moneyService) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.featureService = Objects.requireNonNull(featureService, "featureService");
        this.config = Objects.requireNonNull(config, "config");
        this.moneyService = Objects.requireNonNull(moneyService, "moneyService");
        this.placeholders = createResolver(plugin);
    }

    private static PlaceholderResolver createResolver(Plugin plugin) {
        if (plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            plugin.getLogger().info("PlaceholderAPI found. Scoreboard placeholders will update live.");
            return new PlaceholderApiResolver();
        }
        plugin.getLogger().info("PlaceholderAPI not found. Only built-in placeholders like %ue_money% are resolved.");
        return (player, text) -> text;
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
        for (UUID playerId : new ArrayList<>(boards.keySet())) {
            Player player = plugin.getServer().getPlayer(playerId);
            if (player != null) {
                clearBoard(player);
            } else {
                boards.remove(playerId);
            }
        }
        boards.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        updatePlayer(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        boards.remove(event.getPlayer().getUniqueId());
    }

    public void updateAllOnline() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            updatePlayer(player);
        }
    }

    public void updatePlayer(Player player) {
        Objects.requireNonNull(player, "player");
        try {
            Feature feature = featureService.getFeature(FEATURE_ID);
            if (feature == null) {
                clearBoard(player);
                return;
            }
            FeatureState state = featureService.getState(feature);
            boolean visible = state == FeatureState.ENABLED
                    || (state == FeatureState.MAINTENANCE && featureService.canBypassMaintenance(feature, player));
            if (!visible) {
                clearBoard(player);
                return;
            }
            render(player);
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not update the scoreboard for " + player.getName() + ".", exception);
        }
    }

    private void render(Player player) {
        long balance = moneyService.getBalance(player.getUniqueId());
        String resolvedTitle = placeholders.apply(player, applyMoneyPlaceholder(config.title(), balance));
        String title = renderTitle(config, resolvedTitle);
        if (title.isEmpty()) {
            title = " ";
        }

        List<String> displayLines = new ArrayList<>();
        for (String configuredLine : config.lines()) {
            if (displayLines.size() >= ScoreboardConfig.MAX_LINES) {
                break;
            }
            String resolved = placeholders.apply(player,
                    applyMoneyPlaceholder(configuredLine == null ? "" : configuredLine, balance));
            List<String> parts = splitOnNewlines(resolved);
            int room = ScoreboardConfig.MAX_LINES - displayLines.size();
            for (int index = 0; index < parts.size() && index < room; index++) {
                displayLines.add(Text.color(parts.get(index)));
            }
        }

        PlayerBoard board = boards.get(player.getUniqueId());
        if (board == null) {
            Scoreboard scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective objective = scoreboard.registerNewObjective(OBJECTIVE_NAME, Criteria.DUMMY, title);
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
            objective.numberFormat(NumberFormat.blank());
            board = new PlayerBoard(scoreboard, objective, title);
            boards.put(player.getUniqueId(), board);
        }
        if (player.getScoreboard() != board.scoreboard) {
            player.setScoreboard(board.scoreboard);
        }
        if (!title.equals(board.title)) {
            board.objective.setDisplayName(title);
            board.title = title;
        }
        applyLines(board, displayLines);
    }

    private static void applyLines(PlayerBoard board, List<String> displayLines) {
        int visible = Math.min(displayLines.size(), LINE_KEYS.length);
        for (int index = 0; index < visible; index++) {
            String line = displayLines.get(index);
            if (!line.equals(board.prefixes[index])) {
                board.teams[index].setPrefix(line);
                board.prefixes[index] = line;
            }
        }
        for (int index = visible; index < LINE_KEYS.length; index++) {
            if (board.scores[index] != 0) {
                board.scoreboard.resetScores(LINE_KEYS[index]);
                board.scores[index] = 0;
            }
        }
        for (int index = 0; index < visible; index++) {
            int score = visible - index;
            if (board.scores[index] != score) {
                board.objective.getScore(LINE_KEYS[index]).setScore(score);
                board.scores[index] = score;
            }
        }
    }

    private void clearBoard(Player player) {
        PlayerBoard board = boards.remove(player.getUniqueId());
        if (board == null) {
            return;
        }
        Objective objective = board.scoreboard.getObjective(OBJECTIVE_NAME);
        if (objective != null) {
            objective.unregister();
        }
        if (player.getScoreboard() == board.scoreboard) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    static String applyMoneyPlaceholder(String text, long balance) {
        if (text == null || text.indexOf('%') < 0) {
            return text == null ? "" : text;
        }
        String value = MoneyFormat.compact(balance);
        return text.replace(MONEY_PLACEHOLDER, value).replace(MONEY_PLACEHOLDER_ALIAS, value);
    }

    static String renderTitle(ScoreboardConfig config, String resolvedTitle) {
        String text = resolvedTitle == null ? "" : resolvedTitle;
        if (config.gradientEnabled()) {
            return Text.gradient(text, config.gradientFrom(), config.gradientTo());
        }
        return Text.color(text);
    }

    static List<String> splitOnNewlines(String text) {
        String value = text == null ? "" : text;
        String normalized = value.replace("\r\n", "\n").replace('\r', '\n');
        return List.of(normalized.split("\n", -1));
    }

    private static final class PlayerBoard {
        private final Scoreboard scoreboard;
        private final Objective objective;
        private final Team[] teams = new Team[LINE_KEYS.length];
        private final String[] prefixes = new String[LINE_KEYS.length];
        private final int[] scores = new int[LINE_KEYS.length];
        private String title;

        private PlayerBoard(Scoreboard scoreboard, Objective objective, String title) {
            this.scoreboard = scoreboard;
            this.objective = objective;
            this.title = title;
            for (int index = 0; index < LINE_KEYS.length; index++) {
                Team team = scoreboard.registerNewTeam("ue" + index);
                team.addEntry(LINE_KEYS[index]);
                teams[index] = team;
            }
        }
    }
}
