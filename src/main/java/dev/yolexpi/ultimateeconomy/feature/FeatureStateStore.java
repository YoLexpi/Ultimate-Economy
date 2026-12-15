package dev.yolexpi.ultimateeconomy.feature;

import dev.yolexpi.ultimateeconomy.util.AtomicFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Saves feature states to features.yml in the plugin data folder.
 */
public final class FeatureStateStore {
    public static final String FILE_NAME = "features.yml";
    private static final String ROOT = "features";
    private static final List<String> HEADER = List.of(
            "Ultimate Economy feature states.",
            "Valid values: enabled, maintenance, disabled.",
            "enabled - the feature works normally.",
            "maintenance - commands stay registered, but players see \"<Feature> in Maintenance\".",
            "              Admins with the bypass permission can still use the commands.",
            "disabled - the feature commands are removed."
    );

    private final Path dataFolder;
    private final Logger logger;

    public FeatureStateStore(Path dataFolder, Logger logger) {
        this.dataFolder = dataFolder;
        this.logger = logger;
    }

    public Map<String, FeatureState> load() {
        Path file = dataFolder.resolve(FILE_NAME);
        Map<String, FeatureState> states = new LinkedHashMap<>();
        if (!Files.exists(file)) {
            try {
                save(states);
            } catch (IOException exception) {
                logger.log(Level.SEVERE, "Could not create " + FILE_NAME, exception);
            }
            return states;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(file.toFile());
        ConfigurationSection section = config.getConfigurationSection(ROOT);
        if (section == null) {
            return states;
        }
        for (String id : section.getKeys(false)) {
            String rawValue = section.getString(id);
            Optional<FeatureState> parsed = FeatureState.fromConfig(rawValue);
            if (parsed.isPresent()) {
                states.put(id, parsed.get());
            } else {
                logger.warning("Unknown feature state '" + rawValue + "' for '" + id + "' in "
                        + FILE_NAME + ". Valid values: enabled, maintenance, disabled.");
            }
        }
        return states;
    }

    public void save(Map<String, FeatureState> states) throws IOException {
        Files.createDirectories(dataFolder);
        Path file = dataFolder.resolve(FILE_NAME);
        YamlConfiguration config = new YamlConfiguration();
        config.options().setHeader(HEADER);
        if (states == null || states.isEmpty()) {
            config.set(ROOT, new LinkedHashMap<String, Object>());
        } else {
            for (Map.Entry<String, FeatureState> entry : new TreeMap<>(states).entrySet()) {
                config.set(ROOT + "." + entry.getKey(), entry.getValue().configKey());
            }
        }
        AtomicFiles.writeString(file, config.saveToString());
    }
}
