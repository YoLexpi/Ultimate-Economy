package dev.yolexpi.ultimateeconomy.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TextTest {
    @Test
    void convertsAmpersandColorCodes() {
        assertEquals("\u00A7aHello \u00A7lWorld", Text.color("&aHello &lWorld"));
        assertEquals("No codes & z", Text.color("No codes & z"));
        assertEquals("", Text.color((String) null));
    }

    @Test
    void stripsBothColorCodeStyles() {
        assertEquals("Hello World", Text.stripColor("&aHello \u00A7lWorld"));
        assertEquals("A & B", Text.stripColor("A & B"));
    }

    @Test
    void wrapsTextOnWordBoundaries() {
        assertEquals(List.of("Ultimate Economy", "feature menu"), Text.wrap("Ultimate Economy feature menu", 18));
        assertEquals(List.of("short words"), Text.wrap("  short   words  ", 20));
        assertEquals(List.of("short", "words"), Text.wrap("short words", 10));
        assertEquals(List.of("abcdef", "ghijkl", "mn"), Text.wrap("abcdefghijklmn", 6));
        assertEquals(List.of(), Text.wrap("   ", 10));
    }

    @Test
    void truncatesLongTitles() {
        assertEquals("abcde", Text.truncate("abcdefgh", 5));
        assertEquals("abc", Text.truncate("abc", 5));
    }

    @Test
    void convertsHexColorsToLegacyHex() {
        assertEquals("\u00A7x\u00A7f\u00A7f\u00A7a\u00A7a\u00A70\u00A70Hello", Text.color("&#FFAA00Hello"));
        assertEquals("&#12\u00A7a", Text.color("&#12&a"));
        assertEquals("\u00A7x\u00A75\u00A78\u00A7e\u00A70\u00A77\u00A78\u00A7l$ \u00A7fMoney",
                Text.color("&#58E078&l$ &fMoney"));
    }

    @Test
    void stripsHexAndLegacyHexColors() {
        String legacy = Text.color("&#58E078Hello &#1F8C54World");
        assertEquals("Hello World", Text.stripColor(legacy));
        assertEquals("A B &#ZZZZZZC", Text.stripColor("&#58E078A \u00A7x\u00A71\u00A7f\u00A78\u00A7c\u00A75\u00A74B &#ZZZZZZC"));
    }

    @Test
    void buildsGradientAcrossVisibleText() {
        String gradient = Text.gradient("Ultimate Economy", "#58E078", "#1F8C54");
        assertEquals("Ultimate Economy", Text.stripColor(gradient));
        assertTrue(gradient.startsWith("\u00A7x\u00A75\u00A78\u00A7e\u00A70\u00A77\u00A78U"));
        assertTrue(gradient.endsWith("\u00A7x\u00A71\u00A7f\u00A78\u00A7c\u00A75\u00A74y"));
        assertEquals("", Text.gradient("", "#000000", "#ffffff"));
        assertEquals("Hi", Text.stripColor(Text.gradient("&aHi", "#000000", "#ffffff")));
        assertThrows(IllegalArgumentException.class, () -> Text.gradient("Hi", "green", "#ffffff"));
    }

    @Test
    void validatesHexColors() {
        assertTrue(Text.isHexColor("#58E078"));
        assertFalse(Text.isHexColor("58E078"));
        assertFalse(Text.isHexColor("#58E07"));
        assertFalse(Text.isHexColor("#GGGGGG"));
        assertFalse(Text.isHexColor(null));
    }
}
