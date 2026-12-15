package dev.yolexpi.ultimateeconomy.message;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MessagesTest {
    @TempDir
    Path tempDir;

    private static Logger quietLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        return logger;
    }

    @Test
    void createsDefaultFileAndProvidesMessages() throws Exception {
        Messages messages = new Messages(tempDir, quietLogger());

        assertTrue(Files.exists(tempDir.resolve("messages.yml")));
        assertTrue(Files.readString(tempDir.resolve("messages.yml")).contains("Ultimate Economy - messages.yml"));
        assertEquals("\u00A7cYou do not have permission to use this command.",
                messages.text("command.no-permission"));
        assertEquals("\u00A7eScoreboard \u00A7cin Maintenance",
                messages.text("feature.maintenance", "feature", "Scoreboard"));
        assertEquals("\u00A78[\u00A76Ultimate Economy\u00A78] \u00A7r\u00A7fShop \u00A77is now \u00A7aEnabled\u00A77.",
                messages.text("feature.toggle.enabled", "feature", "Shop"));
    }

    @Test
    void customFileOverridesMessagesAndFallsBackForMissingKeys() throws Exception {
        Files.writeString(tempDir.resolve("messages.yml"), """
                prefix: "&7[&aUE&7] &r"
                feature:
                  maintenance: "%prefix%&c%feature% is in maintenance"
                menu:
                  detail:
                    maintenance:
                      lore:
                        - "&7Line one"
                        - "&b%state%"
                """, StandardCharsets.UTF_8);
        Messages messages = new Messages(tempDir, quietLogger());

        assertEquals("\u00A77[\u00A7aUE\u00A77] \u00A7r\u00A7cShop is in maintenance",
                messages.text("feature.maintenance", "feature", "Shop"));
        assertEquals("\u00A7cYou do not have permission to use this command.",
                messages.text("command.no-permission"));
        assertEquals(List.of("\u00A77Line one", "\u00A7b\u00A7eActive"),
                messages.lines("menu.detail.maintenance.lore",
                        "state", messages.text("menu.detail.maintenance.state-active")));
    }

    @Test
    void convertsHexColorsInMessages() throws Exception {
        Files.writeString(tempDir.resolve("messages.yml"),
                "feature:\n  maintenance: \"&#FFAA00%feature%\"\n", StandardCharsets.UTF_8);
        Messages messages = new Messages(tempDir, quietLogger());

        assertEquals("\u00A7x\u00A7f\u00A7f\u00A7a\u00A7a\u00A70\u00A70Shop",
                messages.text("feature.maintenance", "feature", "Shop"));
    }

    @Test
    void wrongTypeFallsBackToDefaultList() throws Exception {
        Files.writeString(tempDir.resolve("messages.yml"), "command:\n  help: \"oops\"\n", StandardCharsets.UTF_8);
        Messages messages = new Messages(tempDir, quietLogger());

        List<String> help = messages.lines("command.help");
        assertFalse(help.isEmpty());
        assertTrue(help.get(1).contains("/ue features"));
    }
}
