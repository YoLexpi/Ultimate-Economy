package dev.yolexpi.ultimateeconomy.money;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SellPricesTest {
    @TempDir
    Path tempDir;

    private static Logger quietLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        return logger;
    }

    private static final class WarningCollector extends Handler {
        private final List<String> messages = new ArrayList<>();

        @Override
        public void publish(LogRecord record) {
            if (record.getLevel().intValue() >= Level.WARNING.intValue()) {
                messages.add(record.getMessage());
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    }

    @Test
    void bundledDefaultsLoadWithoutWarningsAndCreateFile() {
        Logger logger = quietLogger();
        WarningCollector warnings = new WarningCollector();
        logger.addHandler(warnings);

        SellPrices prices = SellPrices.load(tempDir, logger);

        assertTrue(Files.exists(tempDir.resolve(SellPrices.FILE_NAME)));
        assertTrue(warnings.messages.isEmpty(), "Bundled sell.yml warnings: " + warnings.messages);
        assertTrue(prices.prices().size() > 50);
        assertEquals(150, prices.price(Material.DIAMOND));
        assertEquals(1, prices.price(Material.COBBLESTONE));
        assertTrue(prices.isSellable(Material.IRON_INGOT));
        assertFalse(prices.isSellable(Material.LIME_STAINED_GLASS_PANE));
        assertEquals(0, prices.price(Material.BEDROCK));
    }

    @Test
    void parsesValidEntriesAndSkipsInvalidOnes() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("prices.DIAMOND", 50);
        yaml.set("prices.iron_ingot", "25");
        yaml.set("prices.APPLE", 1.5);
        yaml.set("prices.COAL", -3);
        yaml.set("prices.GOLD_INGOT", "abc");
        yaml.set("prices.NOT_AN_ITEM", 5);
        Logger logger = quietLogger();
        WarningCollector warnings = new WarningCollector();
        logger.addHandler(warnings);

        SellPrices prices = SellPrices.from(yaml, logger);

        assertEquals(50, prices.price(Material.DIAMOND));
        assertEquals(25, prices.price(Material.IRON_INGOT));
        assertEquals(0, prices.price(Material.APPLE));
        assertEquals(0, prices.price(Material.COAL));
        assertEquals(0, prices.price(Material.GOLD_INGOT));
        assertEquals(4, warnings.messages.size());
    }

    @Test
    void missingPricesSectionSellsNothing() {
        YamlConfiguration yaml = new YamlConfiguration();
        Logger logger = quietLogger();

        SellPrices prices = SellPrices.from(yaml, logger);

        assertTrue(prices.prices().isEmpty());
    }

    @Test
    void customFileOverridesBundledDefaults() throws Exception {
        Files.writeString(tempDir.resolve(SellPrices.FILE_NAME),
                "prices:\n  DIAMOND: 10\n  DIRT: 2\n", java.nio.charset.StandardCharsets.UTF_8);

        SellPrices prices = SellPrices.load(tempDir, quietLogger());

        assertEquals(10, prices.price(Material.DIAMOND));
        assertEquals(2, prices.price(Material.DIRT));
        assertEquals(0, prices.price(Material.COBBLESTONE));
    }
}
