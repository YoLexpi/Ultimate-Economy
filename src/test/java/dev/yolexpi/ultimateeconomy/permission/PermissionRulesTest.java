package dev.yolexpi.ultimateeconomy.permission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class PermissionRulesTest {
    @Test
    void validatesPermissionNodes() {
        assertTrue(PermissionRules.isValidNode("*"));
        assertTrue(PermissionRules.isValidNode("ultimateeconomy.*"));
        assertTrue(PermissionRules.isValidNode("minecraft.command.gamemode"));
        assertTrue(PermissionRules.isValidNode("Foo.Bar-Baz_1"));

        assertFalse(PermissionRules.isValidNode(null));
        assertFalse(PermissionRules.isValidNode(""));
        assertFalse(PermissionRules.isValidNode("   "));
        assertFalse(PermissionRules.isValidNode(".foo"));
        assertFalse(PermissionRules.isValidNode("foo."));
        assertFalse(PermissionRules.isValidNode("foo..bar"));
        assertFalse(PermissionRules.isValidNode("foo bar"));
        assertFalse(PermissionRules.isValidNode("foo/bar"));
        assertFalse(PermissionRules.isValidNode("a".repeat(121)));
    }

    @Test
    void matchesWildcardsAndExactNodes() {
        assertTrue(PermissionRules.matches("*", "anything.at.all"));
        assertTrue(PermissionRules.matches("*", "*"));
        assertTrue(PermissionRules.matches("ultimateeconomy.*", "ultimateeconomy.admin"));
        assertTrue(PermissionRules.matches("ultimateeconomy.*", "ultimateeconomy.maintenance.bypass.money"));
        assertTrue(PermissionRules.matches("ultimateeconomy.*", "ultimateeconomy.*"));
        assertFalse(PermissionRules.matches("ultimateeconomy.*", "ultimateeconomy"));
        assertFalse(PermissionRules.matches("ultimateeconomy.*", "other.ultimateeconomy.admin"));
        assertTrue(PermissionRules.matches("Foo.Bar", " foo.bar "));
        assertFalse(PermissionRules.matches("foo.bar", "foo.bar.baz"));
    }

    @Test
    void buildsNamespaceWildcards() {
        assertEquals("foo.*", PermissionRules.wildcardFor("foo.bar.baz"));
        assertEquals("minecraft.*", PermissionRules.wildcardFor("minecraft.command.gamemode"));
        assertNull(PermissionRules.wildcardFor("foo"));
        assertNull(PermissionRules.wildcardFor("foo.*"));
        assertNull(PermissionRules.wildcardFor("*"));
    }

    @Test
    void detectsSearchQueriesThatLookLikeNodes() {
        assertTrue(PermissionRules.looksLikeNode("foo.bar"));
        assertTrue(PermissionRules.looksLikeNode("foo.*"));
        assertTrue(PermissionRules.looksLikeNode("*"));
        assertTrue(PermissionRules.looksLikeNode("  minecraft.command.give "));

        assertFalse(PermissionRules.looksLikeNode("foo"));
        assertFalse(PermissionRules.looksLikeNode("foo bar"));
        assertFalse(PermissionRules.looksLikeNode("foo."));
        assertFalse(PermissionRules.looksLikeNode(".foo"));
        assertFalse(PermissionRules.looksLikeNode(""));
        assertFalse(PermissionRules.looksLikeNode(null));
    }

    @Test
    void filtersNodesCaseInsensitivelyAndKeepsOrder() {
        List<String> nodes = List.of("alpha", "beta.command", "my.ALPHA.node", "gamma");
        assertEquals(nodes, PermissionRules.filterNodes(nodes, ""));
        assertEquals(nodes, PermissionRules.filterNodes(nodes, "   "));
        assertEquals(List.of("alpha", "my.ALPHA.node"), PermissionRules.filterNodes(nodes, "alpha"));
        assertEquals(List.of("beta.command"), PermissionRules.filterNodes(nodes, "COMMAND"));
        assertTrue(PermissionRules.filterNodes(nodes, "missing").isEmpty());
        assertTrue(PermissionRules.filterNodes(null, "alpha").isEmpty());
    }

    @Test
    void sanitizesSearchQueries() {
        assertEquals("hello", PermissionRules.sanitizeQuery("  hello  "));
        assertEquals("", PermissionRules.sanitizeQuery(null));
        assertEquals(80, PermissionRules.sanitizeQuery("a".repeat(100)).length());
    }

    @Test
    void validatesPlayerNamesAndIds() {
        assertTrue(PermissionRules.isValidPlayerName("Steve"));
        assertTrue(PermissionRules.isValidPlayerName("Player_123"));
        assertFalse(PermissionRules.isValidPlayerName(""));
        assertFalse(PermissionRules.isValidPlayerName("bad name"));
        assertFalse(PermissionRules.isValidPlayerName("name.too.long.for.minecraft"));

        assertTrue(PermissionRules.isValidId("admin"));
        assertTrue(PermissionRules.isValidId("night-owl_2"));
        assertTrue(PermissionRules.isValidId("ADMIN"));
        assertFalse(PermissionRules.isValidId("has space"));
        assertFalse(PermissionRules.isValidId("bad.id"));
        assertFalse(PermissionRules.isValidId("a".repeat(33)));
    }
}
