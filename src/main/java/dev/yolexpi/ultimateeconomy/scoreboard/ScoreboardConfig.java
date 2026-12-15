package dev.yolexpi.ultimateeconomy.scoreboard;

import dev.yolexpi.ultimateeconomy.config.ConfigFiles;
import dev.yolexpi.ultimateeconomy.util.Text;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Immutable settings for the sidebar scoreboard, loaded from scoreboard.yml.
 */
public final class ScoreboardConfig {
    public static final String FILE_NAME = "scoreboard.yml";
    public static final int MAX_LINES = 15;
    public static final int DEFAULT_UPDATE_INTERVAL = 20;
    public static final String DEFAULT_TITLE = "Ultimate Economy";
    public static final String DEFAULT_GRADIENT_FROM = "#58E078";
    public static final String DEFAULT_GRADIENT_TO = "#1F8C54";

    private final int updateIntervalTicks;
    private final String title;
    private final boolean gradientEnabled;
    private final String gradientFrom;
    private final String gradientTo;
    private final List<String> lines;

    ScoreboardConfig(int updateIntervalTicks, String title, boolean gradientEnabled,
                     String gradientFrom, String gradientTo, List<String> lines) {
        this.updateIntervalTicks = updateIntervalTicks;
        this.title = title;
        this.gradientEnabled = gradientEnabled;
        this.gradientFrom = gradientFrom;
        this.gradientTo = gradientTo;
        this.lines = List.copyOf(Objects.requireNonNull(lines, "lines"));
    }

    public static ScoreboardConfig load(Path dataFolder, Logger logger) {
        Objects.requireNonNull(dataFolder, "dataFolder");
        Objects.requireNonNull(logger, "logger");
        YamlConfiguration yaml = loadBundled(logger);
        if (ConfigFiles.ensureResource(dataFolder, FILE_NAME, ScoreboardConfig.class, logger)) {
            Path file = dataFolder.resolve(FILE_NAME);
            if (Files.exists(file)) {
                try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    yaml = YamlConfiguration.loadConfiguration(reader);
                } catch (IOException | RuntimeException exception) {
                    logger.log(Level.SEVERE, "Could not load " + FILE_NAME + ". Using defaults.", exception);
                    yaml = loadBundled(logger);
                }
            }
        }
        return from(yaml, logger);
    }

    static ScoreboardConfig from(YamlConfiguration yaml, Logger logger) {
        Objects.requireNonNull(yaml, "yaml");
        Objects.requireNonNull(logger, "logger");

        int interval = yaml.getInt("update-interval", DEFAULT_UPDATE_INTERVAL);
        if (interval < 1) {
            logger.warning(FILE_NAME + ": 'update-interval' must be 1 or more ticks. Using "
                    + DEFAULT_UPDATE_INTERVAL + ".");
            interval = DEFAULT_UPDATE_INTERVAL;
        }

        String title = DEFAULT_TITLE;
        if (yaml.contains("title.text")) {
            if (yaml.isString("title.text")) {
                title = yaml.getString("title.text", DEFAULT_TITLE);
            } else {
                logger.warning(FILE_NAME + ": 'title.text' must be text. Using the default title.");
            }
        }

        boolean gradientEnabled = true;
        if (yaml.contains("title.gradient.enabled")) {
            if (yaml.isBoolean("title.gradient.enabled")) {
                gradientEnabled = yaml.getBoolean("title.gradient.enabled");
            } else {
                logger.warning(FILE_NAME + ": 'title.gradient.enabled' must be true or false. Using true.");
            }
        }
        String gradientFrom = readHex(yaml, "title.gradient.from", DEFAULT_GRADIENT_FROM, logger);
        String gradientTo = readHex(yaml, "title.gradient.to", DEFAULT_GRADIENT_TO, logger);

        List<String> lines = new ArrayList<>();
        if (yaml.contains("lines")) {
            if (yaml.isList("lines")) {
                for (String line : yaml.getStringList("lines")) {
                    lines.add(line == null ? "" : line);
                }
            } else {
                logger.warning(FILE_NAME + ": 'lines' must be a list. No lines will be shown.");
            }
        }
        if (lines.size() > MAX_LINES) {
            logger.warning(FILE_NAME + ": only " + MAX_LINES + " sidebar lines can be shown. Extra lines were ignored.");
            lines = new ArrayList<>(lines.subList(0, MAX_LINES));
        }

        return new ScoreboardConfig(interval, title, gradientEnabled, gradientFrom, gradientTo, lines);
    }

    private static String readHex(YamlConfiguration yaml, String path, String fallback, Logger logger) {
        if (!yaml.contains(path)) {
            return fallback;
        }
        String value = yaml.getString(path);
        if (value == null || !Text.isHexColor(value)) {
            logger.warning(FILE_NAME + ": '" + path + "' must be a hex color like " + fallback
                    + ". Using " + fallback + ".");
            return fallback;
        }
        return value.trim();
    }

    private static YamlConfiguration loadBundled(Logger logger) {
        try (InputStream input = ScoreboardConfig.class.getResourceAsStream("/" + FILE_NAME)) {
            if (input == null) {
                logger.severe("Bundled resource /" + FILE_NAME + " is missing.");
                return new YamlConfiguration();
            }
            try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                return YamlConfiguration.loadConfiguration(reader);
            }
        } catch (IOException | RuntimeException exception) {
            logger.log(Level.SEVERE, "Could not read bundled " + FILE_NAME + ".", exception);
            return new YamlConfiguration();
        }
    }

    public int updateIntervalTicks() {
        return updateIntervalTicks;
    }

    public String title() {
        return title;
    }

    public boolean gradientEnabled() {
        return gradientEnabled;
    }

    public String gradientFrom() {
        return gradientFrom;
    }

    public String gradientTo() {
        return gradientTo;
    }

    public List<String> lines() {
        return lines;
    }
}
