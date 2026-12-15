package dev.yolexpi.ultimateeconomy.tablist;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TablistServiceTest {
    @Test
    void replacesBuiltInPlaceholders() {
        String template = "&7%player% &8• &7Money: &#00FC00$%ue_money% &8• &#00FC00$%ultimateeconomy_money%"
                + " &8• &7Online: %online%/%max_online% &8• &7Ping: %ping%ms";

        String result = TablistService.applyPlaceholders(template, "Alex", 2_349_999L, 42, 5, 20);

        assertEquals("&7Alex &8• &7Money: &#00FC00$2.3M &8• &#00FC00$2.3M"
                + " &8• &7Online: 5/20 &8• &7Ping: 42ms", result);
    }

    @Test
    void usesCompactMoneyFormattingForSmallAndLargeBalances() {
        assertEquals("$600", TablistService.applyPlaceholders("$%ue_money%", "Alex", 600L, 1, 1, 20));
        assertEquals("$4.3B", TablistService.applyPlaceholders("$%ue_money%", "Alex", 4_349_999_999L, 1, 1, 20));
        assertEquals("1.5T", TablistService.applyPlaceholders("%ue_money%", "Alex", 1_500_000_000_000L, 1, 1, 20));
    }

    @Test
    void leavesUnknownPlaceholdersAndHandlesEmptyInput() {
        assertEquals("%server_online% %luckperms_prefix%",
                TablistService.applyPlaceholders("%server_online% %luckperms_prefix%", "Alex", 100L, 10, 2, 20));
        assertEquals("No placeholders",
                TablistService.applyPlaceholders("No placeholders", "Alex", 100L, 10, 2, 20));
        assertEquals("",
                TablistService.applyPlaceholders(null, "Alex", 100L, 10, 2, 20));
        assertEquals("",
                TablistService.applyPlaceholders("", "Alex", 100L, 10, 2, 20));
    }

    @Test
    void handlesMissingPlayerName() {
        assertEquals("Hello !",
                TablistService.applyPlaceholders("Hello %player%!", null, 100L, 10, 2, 20));
    }
}
