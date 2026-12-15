package dev.yolexpi.ultimateeconomy.tablist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TablistConfigTest {
    @TempDir
    Path tempDir;

    private static Logger quietLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        return logger;
    }

    private static Logger recordingLogger(List<LogRecord> records) {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.setLevel(Level.ALL);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        return logger;
    }

    @Test
    void createsDefaultConfigInTablistFolder() throws Exception {
        TablistConfig config = TablistConfig.load(tempDir, quietLogger());

        Path file = tempDir.resolve("tablist").resolve("config.yml");
        assertTrue(Files.exists(file));
        String content = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(content.contains("Ultimate Economy - tablist/config.yml"));

        assertEquals(20, config.updateIntervalTicks());
        assertEquals(3, config.header().size());
        assertEquals("&#58E078&lUltimate Economy", config.header().get(0));
        assertTrue(config.header().get(1).contains("%player%"));
        assertTrue(config.header().get(1).contains("%ue_money%"));
        assertEquals("", config.header().get(2));

        assertEquals(3, config.footer().size());
        assertEquals("", config.footer().get(0));
        assertTrue(config.footer().get(1).contains("%online%"));
        assertTrue(config.footer().get(1).contains("%max_online%"));
        assertTrue(config.footer().get(1).contains("%ping%"));
        assertTrue(config.footer().get(2).contains("Ultimate Economy"));

        assertTrue(config.playerListFormat().contains("%player%"));
        assertTrue(config.playerListFormat().contains("%ue_money%"));
        assertEquals(TablistSort.NAME, config.sort());
    }

    @Test
    void parsesCustomValues() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("update-interval", 7);
        yaml.set("header", List.of("first", "second"));
        yaml.set("footer", List.of("third"));
        yaml.set("player-list.format", "&7%player%");
        yaml.set("player-list.sort", " MONEY ");

        TablistConfig config = TablistConfig.from(yaml, quietLogger());

        assertEquals(7, config.updateIntervalTicks());
        assertEquals(List.of("first", "second"), config.header());
        assertEquals(List.of("third"), config.footer());
        assertEquals("&7%player%", config.playerListFormat());
        assertEquals(TablistSort.MONEY, config.sort());
    }

    @Test
    void acceptsAllSortModesAndEmptyLists() {
        for (String raw : List.of("none", "NAME", "Money")) {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.set("header", List.of());
            yaml.set("footer", List.of());
            yaml.set("player-list.format", "");
            yaml.set("player-list.sort", raw);
            TablistConfig config = TablistConfig.from(yaml, quietLogger());
            assertTrue(config.header().isEmpty());
            assertTrue(config.footer().isEmpty());
            assertEquals("", config.playerListFormat());
            assertTrue(config.sort() != null);
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("player-list.sort", "none");
        assertEquals(TablistSort.NONE, TablistConfig.from(yaml, quietLogger()).sort());
    }

    @Test
    void missingKeysUseSafeDefaults() {
        TablistConfig config = TablistConfig.from(new YamlConfiguration(), quietLogger());

        assertEquals(20, config.updateIntervalTicks());
        assertTrue(config.header().isEmpty());
        assertTrue(config.footer().isEmpty());
        assertEquals("", config.playerListFormat());
        assertEquals(TablistSort.NONE, config.sort());
    }

    @Test
    void invalidValuesFallBackAndWarn() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("update-interval", 0);
        yaml.set("header", "not a list");
        yaml.set("footer", 42);
        yaml.set("player-list.format", 123);
        yaml.set("player-list.sort", "rank");
        List<LogRecord> records = new ArrayList<>();

        TablistConfig config = TablistConfig.from(yaml, recordingLogger(records));

        assertEquals(20, config.updateIntervalTicks());
        assertTrue(config.header().isEmpty());
        assertTrue(config.footer().isEmpty());
        assertEquals("", config.playerListFormat());
        assertEquals(TablistSort.NONE, config.sort());
        assertEquals(5, records.size());
        for (LogRecord record : records) {
            assertEquals(Level.WARNING, record.getLevel());
            assertTrue(record.getMessage().contains("tablist/config.yml"), record.getMessage());
        }
    }
}
