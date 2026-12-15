package dev.yolexpi.ultimateeconomy.scoreboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScoreboardConfigTest {
    @TempDir
    Path tempDir;

    private static Logger quietLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        return logger;
    }

    @Test
    void createsDefaultConfigFile() throws Exception {
        ScoreboardConfig config = ScoreboardConfig.load(tempDir, quietLogger());

        Path file = tempDir.resolve("scoreboard.yml");
        assertTrue(Files.exists(file));
        assertTrue(Files.readString(file, StandardCharsets.UTF_8).contains("Ultimate Economy - scoreboard.yml"));
        assertEquals(20, config.updateIntervalTicks());
        assertEquals("Ultimate Economy", config.title());
        assertTrue(config.gradientEnabled());
        assertEquals("#58E078", config.gradientFrom());
        assertEquals("#1F8C54", config.gradientTo());
        assertEquals(7, config.lines().size());
        assertEquals("", config.lines().get(0));
        assertTrue(config.lines().get(1).contains("Money"));
        assertTrue(config.lines().get(1).contains("%ue_money%"));
        assertTrue(config.lines().get(2).contains("Shards"));
        assertTrue(config.lines().get(3).contains("Kills"));
        assertTrue(config.lines().get(4).contains("Deaths"));
        assertTrue(config.lines().get(5).contains("Playtime"));
        assertTrue(config.lines().get(6).contains("Team"));
    }

    @Test
    void parsesCustomValuesAndLimitsLines() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("update-interval", 7);
        yaml.set("title.text", "My Server");
        yaml.set("title.gradient.enabled", false);
        yaml.set("title.gradient.from", "#112233");
        yaml.set("title.gradient.to", "#445566");
        List<String> lines = new ArrayList<>();
        for (int index = 0; index < 20; index++) {
            lines.add("line " + index);
        }
        yaml.set("lines", lines);

        ScoreboardConfig config = ScoreboardConfig.from(yaml, quietLogger());

        assertEquals(7, config.updateIntervalTicks());
        assertEquals("My Server", config.title());
        assertFalse(config.gradientEnabled());
        assertEquals("#112233", config.gradientFrom());
        assertEquals("#445566", config.gradientTo());
        assertEquals(15, config.lines().size());
        assertEquals("line 14", config.lines().get(14));
    }

    @Test
    void invalidValuesFallBackToDefaults() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("update-interval", 0);
        yaml.set("title.gradient.enabled", "yes please");
        yaml.set("title.gradient.from", "green");
        yaml.set("title.gradient.to", "#12345");
        yaml.set("lines", "not a list");

        ScoreboardConfig config = ScoreboardConfig.from(yaml, quietLogger());

        assertEquals(20, config.updateIntervalTicks());
        assertTrue(config.gradientEnabled());
        assertEquals("#58E078", config.gradientFrom());
        assertEquals("#1F8C54", config.gradientTo());
        assertTrue(config.lines().isEmpty());
    }

    @Test
    void acceptsEmptyLinesList() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("lines", List.of());

        ScoreboardConfig config = ScoreboardConfig.from(yaml, quietLogger());

        assertTrue(config.lines().isEmpty());
        assertEquals("Ultimate Economy", config.title());
    }
}
