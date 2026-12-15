package dev.yolexpi.ultimateeconomy.money;

import dev.yolexpi.ultimateeconomy.config.ConfigFiles;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Sell prices per item type, loaded from sell.yml.
 */
public final class SellPrices {
    public static final String FILE_NAME = "sell.yml";

    private final Map<Material, Long> prices;

    SellPrices(Map<Material, Long> prices) {
        this.prices = Collections.unmodifiableMap(new EnumMap<>(prices));
    }

    public static SellPrices load(Path dataFolder, Logger logger) {
        Objects.requireNonNull(dataFolder, "dataFolder");
        Objects.requireNonNull(logger, "logger");
        YamlConfiguration yaml = loadBundled(logger);
        if (ConfigFiles.ensureResource(dataFolder, FILE_NAME, SellPrices.class, logger)) {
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

    static SellPrices from(YamlConfiguration yaml, Logger logger) {
        Objects.requireNonNull(yaml, "yaml");
        Objects.requireNonNull(logger, "logger");

        Map<Material, Long> parsed = new EnumMap<>(Material.class);
        ConfigurationSection section = yaml.getConfigurationSection("prices");
        if (section == null) {
            logger.warning(FILE_NAME + ": missing 'prices' section. No items can be sold.");
            return new SellPrices(parsed);
        }
        for (String key : section.getKeys(false)) {
            Object raw = section.get(key);
            long price = parsePrice(raw);
            if (price <= 0) {
                logger.warning(FILE_NAME + ": price for '" + key + "' must be a positive whole number. Skipped.");
                continue;
            }
            Material material = Material.matchMaterial(key.trim().toUpperCase(Locale.ROOT));
            if (material == null || material == Material.AIR) {
                logger.warning(FILE_NAME + ": '" + key + "' is not a valid item. Skipped.");
                continue;
            }
            parsed.put(material, price);
        }
        return new SellPrices(parsed);
    }

    private static long parsePrice(Object raw) {
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            if (Double.isFinite(value) && value > 0 && value == Math.rint(value) && value <= Long.MAX_VALUE) {
                return number.longValue();
            }
            return -1;
        }
        if (raw instanceof String text) {
            try {
                long value = Long.parseLong(text.trim());
                return value > 0 ? value : -1;
            } catch (NumberFormatException exception) {
                return -1;
            }
        }
        return -1;
    }

    private static YamlConfiguration loadBundled(Logger logger) {
        try (InputStream input = SellPrices.class.getResourceAsStream("/" + FILE_NAME)) {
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

    /**
     * Returns the price for one item, or 0 when the item cannot be sold.
     */
    public long price(Material material) {
        if (material == null) {
            return 0;
        }
        return prices.getOrDefault(material, 0L);
    }

    public boolean isSellable(Material material) {
        return price(material) > 0;
    }

    public Map<Material, Long> prices() {
        return prices;
    }
}
