package dev.yolexpi.ultimateeconomy.money;

import dev.yolexpi.ultimateeconomy.util.AtomicFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Saves player balances, last known player names and account links to
 * balances.yml. Every save is written atomically and mirrored to
 * balances.yml.bak, so a damaged file never wipes the economy.
 */
public final class BalanceStore {
    public static final String FILE_NAME = "balances.yml";
    public static final String BACKUP_FILE_NAME = "balances.yml.bak";
    public static final String CORRUPT_FILE_NAME = "balances.yml.corrupt";
    private static final String BALANCES = "balances";
    private static final String NAMES = "names";
    private static final String ALIASES = "aliases";
    private static final List<String> HEADER = List.of(
            "Ultimate Economy player balances.",
            "Edit this file only while the server is stopped.",
            "balances: account UUID -> money amount",
            "names: account UUID -> last known player name (used for /bal <player>)",
            "aliases: other UUIDs of the same player -> account UUID",
            "         (links online-mode and offline-mode UUIDs of one player)."
    );

    private final Path dataFolder;
    private final Logger logger;

    public BalanceStore(Path dataFolder, Logger logger) {
        this.dataFolder = java.util.Objects.requireNonNull(dataFolder, "dataFolder");
        this.logger = java.util.Objects.requireNonNull(logger, "logger");
    }

    public record Data(Map<UUID, Long> balances, Map<UUID, String> names, Map<UUID, UUID> aliases) {
        public Data {
            balances = Map.copyOf(balances);
            names = Map.copyOf(names);
            aliases = Map.copyOf(aliases);
        }
    }

    public Data load() {
        Path file = dataFolder.resolve(FILE_NAME);
        Path backup = dataFolder.resolve(BACKUP_FILE_NAME);
        boolean mainExists = Files.exists(file);

        if (mainExists) {
            Data main = readFile(file);
            if (main != null) {
                return main;
            }
            logger.warning(FILE_NAME + " is damaged or is not a balances file. Trying backup " + BACKUP_FILE_NAME + ".");
        }

        if (Files.exists(backup)) {
            Data backupData = readFile(backup);
            if (backupData != null) {
                logger.warning("Recovered money balances from " + BACKUP_FILE_NAME + ".");
                if (mainExists) {
                    preserveDamaged(file);
                }
                try {
                    AtomicFiles.writeString(file,
                            serialize(backupData.balances(), backupData.names(), backupData.aliases()));
                } catch (IOException exception) {
                    logger.log(Level.SEVERE, "Could not restore " + FILE_NAME + " from the backup.", exception);
                }
                return backupData;
            }
            logger.warning(BACKUP_FILE_NAME + " is also damaged.");
        }

        if (!mainExists) {
            try {
                AtomicFiles.writeString(file, serialize(Map.of(), Map.of(), Map.of()));
            } catch (IOException exception) {
                logger.log(Level.SEVERE, "Could not create " + FILE_NAME + ".", exception);
            }
            return new Data(Map.of(), Map.of(), Map.of());
        }

        logger.severe(FILE_NAME + " is damaged and no usable backup exists. Starting with empty balances. "
                + "A copy of the damaged file is kept as " + CORRUPT_FILE_NAME + ".");
        preserveDamaged(file);
        try {
            AtomicFiles.writeString(file, serialize(Map.of(), Map.of(), Map.of()));
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Could not create a new " + FILE_NAME + ".", exception);
        }
        return new Data(Map.of(), Map.of(), Map.of());
    }

    public void save(Map<UUID, Long> balances, Map<UUID, String> names, Map<UUID, UUID> aliases) throws IOException {
        Files.createDirectories(dataFolder);
        String content = serialize(balances, names, aliases);
        AtomicFiles.writeString(dataFolder.resolve(FILE_NAME), content);
        try {
            AtomicFiles.writeString(dataFolder.resolve(BACKUP_FILE_NAME), content);
        } catch (IOException exception) {
            logger.log(Level.WARNING, "Could not update the backup " + BACKUP_FILE_NAME
                    + ". Balances are still saved in " + FILE_NAME + ".", exception);
        }
    }

    private Data readFile(Path file) {
        String fileName = file.getFileName().toString();
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            if (content.isBlank()) {
                return null;
            }
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(content);
            if (!isMapOrMissing(yaml, BALANCES) || !isMapOrMissing(yaml, NAMES) || !isMapOrMissing(yaml, ALIASES)) {
                return null;
            }
            if (!yaml.contains(BALANCES) && !yaml.contains(NAMES) && !yaml.contains(ALIASES)) {
                return null;
            }

            Map<UUID, Long> balances = new HashMap<>();
            for (Map.Entry<String, Object> entry : entries(yaml, BALANCES).entrySet()) {
                UUID playerId = parseUuid(entry.getKey());
                if (playerId == null) {
                    logger.warning(BALANCES + " in " + fileName + ": '" + entry.getKey() + "' is not a valid UUID.");
                    continue;
                }
                long amount = parseBalance(fileName, entry.getKey(), entry.getValue());
                if (amount >= 0) {
                    balances.put(playerId, amount);
                }
            }

            Map<UUID, String> names = new HashMap<>();
            for (Map.Entry<String, Object> entry : entries(yaml, NAMES).entrySet()) {
                UUID playerId = parseUuid(entry.getKey());
                if (playerId == null) {
                    logger.warning(NAMES + " in " + fileName + ": '" + entry.getKey() + "' is not a valid UUID.");
                    continue;
                }
                Object rawName = entry.getValue();
                if (!(rawName instanceof String name) || name.isBlank()) {
                    logger.warning(NAMES + " in " + fileName + ": name for " + entry.getKey() + " is empty.");
                    continue;
                }
                names.put(playerId, name.trim());
            }

            Map<UUID, UUID> aliases = new HashMap<>();
            for (Map.Entry<String, Object> entry : entries(yaml, ALIASES).entrySet()) {
                UUID aliasId = parseUuid(entry.getKey());
                if (aliasId == null) {
                    logger.warning(ALIASES + " in " + fileName + ": '" + entry.getKey() + "' is not a valid UUID.");
                    continue;
                }
                Object rawTarget = entry.getValue();
                UUID target = rawTarget instanceof String text ? parseUuid(text.trim()) : null;
                if (target == null) {
                    logger.warning(ALIASES + " in " + fileName + ": '" + rawTarget + "' for " + entry.getKey()
                            + " is not a valid UUID.");
                    continue;
                }
                if (target.equals(aliasId)) {
                    logger.warning(ALIASES + " in " + fileName + ": " + entry.getKey() + " points to itself.");
                    continue;
                }
                aliases.put(aliasId, target);
            }

            return new Data(balances, names, aliases);
        } catch (IOException | InvalidConfigurationException | RuntimeException exception) {
            logger.warning("Could not read " + fileName + ": " + exception.getMessage());
            return null;
        }
    }

    private void preserveDamaged(Path file) {
        try {
            Files.copy(file, dataFolder.resolve(CORRUPT_FILE_NAME), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            logger.log(Level.WARNING, "Could not keep a copy of the damaged " + FILE_NAME + ".", exception);
        }
    }

    private static boolean isMapOrMissing(YamlConfiguration yaml, String key) {
        if (!yaml.contains(key)) {
            return true;
        }
        Object raw = yaml.get(key);
        return raw instanceof ConfigurationSection || raw instanceof Map<?, ?>;
    }

    private static Map<String, Object> entries(YamlConfiguration yaml, String key) {
        Map<String, Object> result = new LinkedHashMap<>();
        Object raw = yaml.get(key);
        if (raw instanceof ConfigurationSection section) {
            for (String child : section.getKeys(false)) {
                result.put(child, section.get(child));
            }
        } else if (raw instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() != null) {
                    result.put(String.valueOf(entry.getKey()), entry.getValue());
                }
            }
        }
        return result;
    }

    private static String serialize(Map<UUID, Long> balances, Map<UUID, String> names, Map<UUID, UUID> aliases) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().setHeader(HEADER);

        Map<String, Object> balanceValues = new TreeMap<>();
        if (balances != null) {
            for (Map.Entry<UUID, Long> entry : balances.entrySet()) {
                balanceValues.put(entry.getKey().toString(), entry.getValue());
            }
        }
        yaml.set(BALANCES, balanceValues);

        Map<String, Object> nameValues = new TreeMap<>();
        if (names != null) {
            for (Map.Entry<UUID, String> entry : names.entrySet()) {
                nameValues.put(entry.getKey().toString(), entry.getValue());
            }
        }
        yaml.set(NAMES, nameValues);

        Map<String, Object> aliasValues = new TreeMap<>();
        if (aliases != null) {
            for (Map.Entry<UUID, UUID> entry : aliases.entrySet()) {
                aliasValues.put(entry.getKey().toString(), entry.getValue().toString());
            }
        }
        yaml.set(ALIASES, aliasValues);
        return yaml.saveToString();
    }

    private static UUID parseUuid(String raw) {
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException | NullPointerException exception) {
            return null;
        }
    }

    private long parseBalance(String fileName, String key, Object raw) {
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            if (Double.isFinite(value) && value == Math.rint(value) && value >= 0 && value <= Long.MAX_VALUE) {
                return number.longValue();
            }
        }
        logger.warning(BALANCES + " in " + fileName + ": '" + raw + "' for " + key
                + " is not a valid money amount. Set it to 0 or a positive whole number.");
        return -1;
    }
}
