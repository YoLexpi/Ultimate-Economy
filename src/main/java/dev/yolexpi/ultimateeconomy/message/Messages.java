package dev.yolexpi.ultimateeconomy.message;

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
 * Loads every player-facing message from messages.yml.
 * Missing keys fall back to the bundled defaults.
 */
public final class Messages {
    public static final String FILE_NAME = "messages.yml";

    private final YamlConfiguration config;
    private final YamlConfiguration defaults;
    private final Logger logger;
    private final String prefix;

    public Messages(Path dataFolder, Logger logger) {
        Objects.requireNonNull(dataFolder, "dataFolder");
        this.logger = Objects.requireNonNull(logger, "logger");
        ConfigFiles.ensureResource(dataFolder, FILE_NAME, Messages.class, logger);
        this.defaults = loadBundled(logger);

        YamlConfiguration loaded = defaults;
        Path file = dataFolder.resolve(FILE_NAME);
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                loaded = YamlConfiguration.loadConfiguration(reader);
            } catch (IOException | RuntimeException exception) {
                logger.log(Level.SEVERE, "Could not load " + FILE_NAME + ". Using default messages.", exception);
                loaded = defaults;
            }
        }
        this.config = loaded;
        String rawPrefix = lookupValue("prefix");
        this.prefix = rawPrefix == null ? "" : rawPrefix;
    }

    /**
     * Returns a colored message with placeholders applied.
     * Pass placeholder names and values in pairs, for example:
     * {@code text("feature.maintenance", "feature", "Shop")}.
     */
    public String text(String key, String... placeholders) {
        return Text.color(raw(key, placeholders));
    }

    /**
     * Returns a message with placeholders applied, before color codes are converted.
     */
    public String raw(String key, String... placeholders) {
        String value = lookupValue(key);
        if (value == null) {
            return key;
        }
        return apply(value, key.equals("prefix"), placeholders);
    }

    /**
     * Returns a colored list of lines with placeholders applied on each line.
     */
    public List<String> lines(String key, String... placeholders) {
        List<String> source = lookupList(key);
        List<String> result = new ArrayList<>(source.size());
        for (String line : source) {
            result.add(Text.color(apply(line == null ? "" : line, false, placeholders)));
        }
        return result;
    }

    private String apply(String value, boolean skipPrefix, String... placeholders) {
        String result = value;
        if (!skipPrefix) {
            result = result.replace("%prefix%", prefix);
        }
        if (placeholders != null) {
            for (int index = 0; index + 1 < placeholders.length; index += 2) {
                String name = placeholders[index];
                if (name == null || name.isEmpty()) {
                    continue;
                }
                String token = name.indexOf('%') >= 0 ? name : "%" + name + "%";
                String replacement = placeholders[index + 1];
                result = result.replace(token, replacement == null ? "" : replacement);
            }
        }
        return result;
    }

    private String lookupValue(String key) {
        if (config.isString(key)) {
            return config.getString(key);
        }
        if (config.contains(key)) {
            logger.warning(FILE_NAME + ": '" + key + "' must be text. Using the default.");
        }
        if (defaults.isString(key)) {
            return defaults.getString(key);
        }
        logger.warning(FILE_NAME + ": missing message '" + key + "'.");
        return null;
    }

    private List<String> lookupList(String key) {
        if (config.contains(key)) {
            if (config.isList(key)) {
                return new ArrayList<>(config.getStringList(key));
            }
            logger.warning(FILE_NAME + ": '" + key + "' must be a list. Using the default.");
        }
        if (defaults.isList(key)) {
            return new ArrayList<>(defaults.getStringList(key));
        }
        logger.warning(FILE_NAME + ": missing message list '" + key + "'.");
        return List.of();
    }

    private static YamlConfiguration loadBundled(Logger logger) {
        try (InputStream input = Messages.class.getResourceAsStream("/" + FILE_NAME)) {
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
}
