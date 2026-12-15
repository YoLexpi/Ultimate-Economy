package dev.yolexpi.ultimateeconomy.tablist;

import dev.yolexpi.ultimateeconomy.config.ConfigFiles;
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
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Immutable settings for the tablist (player list), loaded from
 * tablist/config.yml in the plugin data folder.
 */
public final class TablistConfig {
    public static final String FOLDER_NAME = "tablist";
    public static final String FILE_NAME = "config.yml";
    public static final String RESOURCE_PATH = FOLDER_NAME + "/" + FILE_NAME;
    public static final int DEFAULT_UPDATE_INTERVAL = 20;
    private static final String LABEL = RESOURCE_PATH;

    private final int updateIntervalTicks;
    private final List<String> header;
    private final List<String> footer;
    private final String playerListFormat;
    private final TablistSort sort;

    TablistConfig(int updateIntervalTicks, List<String> header, List<String> footer,
                  String playerListFormat, TablistSort sort) {
        this.updateIntervalTicks = updateIntervalTicks;
        this.header = List.copyOf(Objects.requireNonNull(header, "header"));
        this.footer = List.copyOf(Objects.requireNonNull(footer, "footer"));
        this.playerListFormat = Objects.requireNonNull(playerListFormat, "playerListFormat");
        this.sort = Objects.requireNonNull(sort, "sort");
    }

    public static TablistConfig load(Path dataFolder, Logger logger) {
        Objects.requireNonNull(dataFolder, "dataFolder");
        Objects.requireNonNull(logger, "logger");
        YamlConfiguration yaml = loadBundled(logger);
        if (ConfigFiles.ensureResource(dataFolder, RESOURCE_PATH, TablistConfig.class, logger)) {
            Path file = dataFolder.resolve(FOLDER_NAME).resolve(FILE_NAME);
            if (Files.exists(file)) {
                try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    yaml = YamlConfiguration.loadConfiguration(reader);
                } catch (IOException | RuntimeException exception) {
                    logger.log(Level.SEVERE, "Could not load " + LABEL + ". Using defaults.", exception);
                    yaml = loadBundled(logger);
                }
            }
        }
        return from(yaml, logger);
    }

    static TablistConfig from(YamlConfiguration yaml, Logger logger) {
        Objects.requireNonNull(yaml, "yaml");
        Objects.requireNonNull(logger, "logger");

        int interval = yaml.getInt("update-interval", DEFAULT_UPDATE_INTERVAL);
        if (interval < 1) {
            logger.warning(LABEL + ": 'update-interval' must be 1 or more ticks. Using "
                    + DEFAULT_UPDATE_INTERVAL + ".");
            interval = DEFAULT_UPDATE_INTERVAL;
        }

        List<String> header = readLines(yaml, "header", logger);
        List<String> footer = readLines(yaml, "footer", logger);

        String format = "";
        if (yaml.contains("player-list.format")) {
            if (yaml.isString("player-list.format")) {
                String value = yaml.getString("player-list.format", "");
                format = value == null ? "" : value;
            } else {
                logger.warning(LABEL + ": 'player-list.format' must be text. Player list names stay unchanged.");
            }
        }

        TablistSort sort = TablistSort.NONE;
        if (yaml.contains("player-list.sort")) {
            if (yaml.isString("player-list.sort")) {
                String raw = yaml.getString("player-list.sort");
                Optional<TablistSort> parsed = TablistSort.parse(raw);
                if (parsed.isPresent()) {
                    sort = parsed.get();
                } else {
                    logger.warning(LABEL + ": unknown 'player-list.sort' value '" + raw
                            + "'. Use none, name or money. Using none.");
                }
            } else {
                logger.warning(LABEL + ": 'player-list.sort' must be text (none, name or money). Using none.");
            }
        }

        return new TablistConfig(interval, header, footer, format, sort);
    }

    private static List<String> readLines(YamlConfiguration yaml, String path, Logger logger) {
        if (!yaml.contains(path)) {
            return List.of();
        }
        if (!yaml.isList(path)) {
            logger.warning(LABEL + ": '" + path + "' must be a list. No lines will be shown.");
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        for (String line : yaml.getStringList(path)) {
            lines.add(line == null ? "" : line);
        }
        return lines;
    }

    private static YamlConfiguration loadBundled(Logger logger) {
        try (InputStream input = TablistConfig.class.getResourceAsStream("/" + RESOURCE_PATH)) {
            if (input == null) {
                logger.severe("Bundled resource /" + RESOURCE_PATH + " is missing.");
                return new YamlConfiguration();
            }
            try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                return YamlConfiguration.loadConfiguration(reader);
            }
        } catch (IOException | RuntimeException exception) {
            logger.log(Level.SEVERE, "Could not read bundled " + RESOURCE_PATH + ".", exception);
            return new YamlConfiguration();
        }
    }

    public int updateIntervalTicks() {
        return updateIntervalTicks;
    }

    public List<String> header() {
        return header;
    }

    public List<String> footer() {
        return footer;
    }

    public String playerListFormat() {
        return playerListFormat;
    }

    public TablistSort sort() {
        return sort;
    }
}
