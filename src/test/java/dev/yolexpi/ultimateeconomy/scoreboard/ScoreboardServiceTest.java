package dev.yolexpi.ultimateeconomy.scoreboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.yolexpi.ultimateeconomy.util.Text;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ScoreboardServiceTest {
    private static Logger quietLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        return logger;
    }

    private static ScoreboardConfig config(boolean gradientEnabled) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("title.gradient.enabled", gradientEnabled);
        return ScoreboardConfig.from(yaml, quietLogger());
    }

    @Test
    void rendersGradientTitleOrPlainColoredTitle() {
        String gradient = ScoreboardService.renderTitle(config(true), "Ultimate Economy");
        assertEquals("Ultimate Economy", Text.stripColor(gradient));
        assertTrue(gradient.startsWith("\u00A7x\u00A75\u00A78\u00A7e\u00A70\u00A77\u00A78U"));
        assertTrue(gradient.endsWith("\u00A7x\u00A71\u00A7f\u00A78\u00A7c\u00A75\u00A74y"));

        assertEquals("\u00A7aMy Server", ScoreboardService.renderTitle(config(false), "&aMy Server"));
    }

    @Test
    void splitsResolvedPlaceholderValuesIntoLines() {
        assertEquals(List.of("one", "two", "three"), ScoreboardService.splitOnNewlines("one\ntwo\r\nthree"));
        assertEquals(List.of("single"), ScoreboardService.splitOnNewlines("single"));
        assertEquals(List.of(""), ScoreboardService.splitOnNewlines(null));
    }

    @Test
    void replacesMoneyPlaceholdersWithCompactBalance() {
        assertEquals("Money: $2.3M", ScoreboardService.applyMoneyPlaceholder("Money: $%ue_money%", 2_349_999));
        assertEquals("$4.3B", ScoreboardService.applyMoneyPlaceholder("$%ultimateeconomy_money%", 4_349_999_999L));
        assertEquals("No placeholder", ScoreboardService.applyMoneyPlaceholder("No placeholder", 1234));
        assertEquals("", ScoreboardService.applyMoneyPlaceholder(null, 1234));
    }

    @Test
    void lineKeysAreUniqueInvisibleAndMatchTheLineLimit() {
        assertEquals(ScoreboardConfig.MAX_LINES, ScoreboardService.LINE_KEYS.length);
        assertEquals(ScoreboardService.LINE_KEYS.length, Set.of(ScoreboardService.LINE_KEYS).size());
        for (String key : ScoreboardService.LINE_KEYS) {
            assertTrue(Text.stripColor(key).isEmpty());
        }
    }
}
