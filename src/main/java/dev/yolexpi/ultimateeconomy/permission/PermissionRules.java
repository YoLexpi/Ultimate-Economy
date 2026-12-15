package dev.yolexpi.ultimateeconomy.permission;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pure permission rules shared by the manager, the dialog and the CLI.
 */
public final class PermissionRules {
    private static final Pattern NODE = Pattern.compile("[a-z0-9_.*-]{1,120}");
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,32}");

    private PermissionRules() {
    }

    public static String normalizeNode(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isValidNode(String raw) {
        if (raw == null) {
            return false;
        }
        String node = normalizeNode(raw);
        if (!NODE.matcher(node).matches()) {
            return false;
        }
        return !node.startsWith(".") && !node.endsWith(".") && !node.contains("..");
    }

    public static boolean isValidPlayerName(String raw) {
        return raw != null && PLAYER_NAME.matcher(raw.trim()).matches();
    }

    public static boolean isValidId(String raw) {
        return raw != null && ID.matcher(raw.trim().toLowerCase(Locale.ROOT)).matches();
    }

    /**
     * Checks whether a granted permission node applies to an exact node.
     * Supports "*" and namespace wildcards such as "ultimateeconomy.*".
     */
    public static boolean matches(String grant, String node) {
        if (grant == null || node == null) {
            return false;
        }
        String g = normalizeNode(grant);
        String n = normalizeNode(node);
        if (g.isEmpty() || n.isEmpty()) {
            return false;
        }
        if (g.equals("*")) {
            return true;
        }
        if (g.endsWith(".*")) {
            return n.startsWith(g.substring(0, g.length() - 1));
        }
        return g.equals(n);
    }

    /**
     * Returns the namespace wildcard for a node, for example "foo.*" for
     * "foo.bar.baz". Returns null for wildcard or single-part nodes.
     */
    public static String wildcardFor(String raw) {
        String node = normalizeNode(raw);
        if (node.isEmpty() || node.contains("*")) {
            return null;
        }
        int dot = node.indexOf('.');
        if (dot <= 0) {
            return null;
        }
        return node.substring(0, dot) + ".*";
    }

    public static String sanitizeQuery(String raw) {
        if (raw == null) {
            return "";
        }
        String query = raw.trim();
        if (query.length() > 80) {
            query = query.substring(0, 80);
        }
        return query;
    }

    /**
     * True when a search query can be used as a custom permission node.
     */
    public static boolean looksLikeNode(String query) {
        String normalized = normalizeNode(query);
        return !normalized.isEmpty()
                && (normalized.contains(".") || normalized.contains("*"))
                && isValidNode(normalized);
    }

    /**
     * Filters nodes by a case-insensitive substring, keeping the given order.
     */
    public static List<String> filterNodes(Collection<String> nodes, String query) {
        List<String> result = new ArrayList<>();
        if (nodes == null) {
            return result;
        }
        String needle = sanitizeQuery(query).toLowerCase(Locale.ROOT);
        for (String node : nodes) {
            if (node == null) {
                continue;
            }
            if (needle.isEmpty() || node.toLowerCase(Locale.ROOT).contains(needle)) {
                result.add(node);
            }
        }
        return result;
    }
}
