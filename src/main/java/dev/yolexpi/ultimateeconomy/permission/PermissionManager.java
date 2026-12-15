package dev.yolexpi.ultimateeconomy.permission;

import dev.yolexpi.ultimateeconomy.config.ConfigFiles;
import dev.yolexpi.ultimateeconomy.util.AtomicFiles;
import dev.yolexpi.ultimateeconomy.util.Text;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Stores ranks, presets and player assignments in permissions.yml and resolves
 * effective permissions with wildcard support.
 *
 * Layer order: default rank, then the player's assigned rank, then direct
 * player permissions. Later layers override earlier layers.
 */
public final class PermissionManager {
    public static final String FILE_NAME = "permissions.yml";
    public static final String DEFAULT_RANK_ID = "default";
    private static final String FALLBACK_COLOR = "#AAAAAA";
    private static final String FALLBACK_PRESET_COLOR = "#FFAA00";
    private static final List<String> HEADER = List.of(
            "Ultimate Economy - permissions.yml",
            "Permission ranks, presets and player assignments for the Permission Manager.",
            "Use /ue perms in game, or stop the server before editing this file.",
            "Each permission entry is a node with true (grant) or false (deny).",
            "Examples:",
            "  permissions:",
            "  - \"ultimateeconomy.*: true\"",
            "  - \"minecraft.command.gamemode: false\"",
            "Saved entries use the form  - 'node': true  (one entry per line).",
            "Applying a preset replaces the target rank's permissions.",
            "Player layers: default rank, then assigned rank, then direct player permissions."
    );

    public enum TargetKind {
        RANK,
        PLAYER
    }

    public record Target(TargetKind kind, String key, String displayName) {
        public Target {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(displayName, "displayName");
        }
    }

    public record Rank(String id, String displayName, String color, Map<String, Boolean> permissions) {
        public Rank {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(displayName, "displayName");
            Objects.requireNonNull(color, "color");
            Objects.requireNonNull(permissions, "permissions");
            permissions = Collections.unmodifiableMap(new TreeMap<>(permissions));
        }
    }

    public record Preset(String id, String displayName, String targetRank, String color,
                         Map<String, Boolean> permissions) {
        public Preset {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(displayName, "displayName");
            Objects.requireNonNull(targetRank, "targetRank");
            Objects.requireNonNull(color, "color");
            Objects.requireNonNull(permissions, "permissions");
            permissions = Collections.unmodifiableMap(new TreeMap<>(permissions));
        }
    }

    public record PlayerEntry(String name, String rank, Map<String, Boolean> permissions) {
        public PlayerEntry {
            Objects.requireNonNull(name, "name");
            rank = rank == null || rank.isBlank() ? null : rank.trim().toLowerCase(Locale.ROOT);
            Objects.requireNonNull(permissions, "permissions");
            permissions = Collections.unmodifiableMap(new TreeMap<>(permissions));
        }
    }

    private final Path dataFolder;
    private final Logger logger;
    private final LinkedHashMap<String, Rank> ranks = new LinkedHashMap<>();
    private final LinkedHashMap<String, Preset> presets = new LinkedHashMap<>();
    private final LinkedHashMap<String, PlayerEntry> players = new LinkedHashMap<>();
    private String defaultRankId = DEFAULT_RANK_ID;

    public PermissionManager(Path dataFolder, Logger logger) {
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder");
        this.logger = Objects.requireNonNull(logger, "logger");
        ConfigFiles.ensureResource(dataFolder, FILE_NAME, PermissionManager.class, logger);
        load();
    }

    private synchronized void load() {
        YamlConfiguration bundled = loadBundled(logger);
        YamlConfiguration loaded = null;
        Path file = dataFolder.resolve(FILE_NAME);
        if (Files.exists(file)) {
            try {
                loaded = new YamlConfiguration();
                loaded.loadFromString(Files.readString(file, StandardCharsets.UTF_8));
            } catch (IOException | InvalidConfigurationException | RuntimeException exception) {
                logger.log(Level.SEVERE, "Could not read " + FILE_NAME + ". Using default permissions.", exception);
                loaded = null;
            }
        }

        boolean parsed = loaded != null && parse(loaded, true);
        if (!parsed) {
            if (loaded != null) {
                logger.warning(FILE_NAME + " has no valid ranks. Using default permissions.");
            }
            ranks.clear();
            presets.clear();
            players.clear();
            defaultRankId = DEFAULT_RANK_ID;
            parse(bundled, false);
        }
        if (ranks.isEmpty()) {
            ranks.clear();
            presets.clear();
            players.clear();
            defaultRankId = DEFAULT_RANK_ID;
            parse(bundled, false);
        }
        if (ranks.isEmpty()) {
            ranks.put(DEFAULT_RANK_ID, new Rank(DEFAULT_RANK_ID, "Default", FALLBACK_COLOR, Map.of()));
            defaultRankId = DEFAULT_RANK_ID;
        }
        if (!ranks.containsKey(defaultRankId)) {
            String previous = defaultRankId;
            defaultRankId = ranks.containsKey(DEFAULT_RANK_ID) ? DEFAULT_RANK_ID : ranks.keySet().iterator().next();
            logger.warning("Default rank '" + previous + "' does not exist in " + FILE_NAME
                    + ". Using '" + defaultRankId + "'.");
        }
    }

    private boolean parse(YamlConfiguration yaml, boolean warn) {
        if (yaml == null) {
            return false;
        }
        String configuredDefault = normalizeId(yaml.getString("default-rank"));
        defaultRankId = configuredDefault == null ? DEFAULT_RANK_ID : configuredDefault;

        ConfigurationSection ranksSection = yaml.getConfigurationSection("ranks");
        if (ranksSection != null) {
            for (String rawId : ranksSection.getKeys(false)) {
                String id = normalizeId(rawId);
                if (id == null) {
                    if (warn) {
                        logger.warning("Invalid rank id '" + rawId + "' in " + FILE_NAME
                                + ". Use letters, numbers, '_' or '-' (max 32 characters). Skipping it.");
                    }
                    continue;
                }
                ConfigurationSection section = ranksSection.getConfigurationSection(rawId);
                if (section == null) {
                    if (warn) {
                        logger.warning("Rank '" + rawId + "' in " + FILE_NAME + " must be a section. Skipping it.");
                    }
                    continue;
                }
                if (ranks.containsKey(id)) {
                    if (warn) {
                        logger.warning("Duplicate rank id '" + id + "' in " + FILE_NAME + ". Keeping the first one.");
                    }
                    continue;
                }
                String displayName = cleanDisplayName(section.getString("name"), titleCase(id));
                String color = normalizeColor(section.getString("color"), FALLBACK_COLOR, warn, "rank '" + id + "'");
                Map<String, Boolean> permissions = readPermissions(section, "permissions", warn, "rank '" + id + "'");
                ranks.put(id, new Rank(id, displayName, color, permissions));
            }
        }

        ConfigurationSection presetsSection = yaml.getConfigurationSection("presets");
        if (presetsSection != null) {
            for (String rawId : presetsSection.getKeys(false)) {
                String id = normalizeId(rawId);
                if (id == null) {
                    if (warn) {
                        logger.warning("Invalid preset id '" + rawId + "' in " + FILE_NAME + ". Skipping it.");
                    }
                    continue;
                }
                ConfigurationSection section = presetsSection.getConfigurationSection(rawId);
                if (section == null) {
                    if (warn) {
                        logger.warning("Preset '" + rawId + "' in " + FILE_NAME + " must be a section. Skipping it.");
                    }
                    continue;
                }
                if (presets.containsKey(id)) {
                    if (warn) {
                        logger.warning("Duplicate preset id '" + id + "' in " + FILE_NAME + ". Keeping the first one.");
                    }
                    continue;
                }
                String displayName = cleanDisplayName(section.getString("name"), "Preset " + titleCase(id));
                String targetRank = normalizeId(section.getString("rank"));
                if (targetRank == null) {
                    targetRank = id;
                }
                String color = normalizeColor(section.getString("color"), FALLBACK_PRESET_COLOR, warn,
                        "preset '" + id + "'");
                Map<String, Boolean> permissions = readPermissions(section, "permissions", warn, "preset '" + id + "'");
                presets.put(id, new Preset(id, displayName, targetRank, color, permissions));
            }
        }

        ConfigurationSection playersSection = yaml.getConfigurationSection("players");
        if (playersSection != null) {
            for (String rawName : playersSection.getKeys(false)) {
                if (!PermissionRules.isValidPlayerName(rawName)) {
                    if (warn) {
                        logger.warning("Invalid player name '" + rawName + "' in " + FILE_NAME + ". Skipping it.");
                    }
                    continue;
                }
                ConfigurationSection section = playersSection.getConfigurationSection(rawName);
                if (section == null) {
                    if (warn) {
                        logger.warning("Player '" + rawName + "' in " + FILE_NAME + " must be a section. Skipping it.");
                    }
                    continue;
                }
                String name = section.getString("name", rawName);
                name = name == null || name.isBlank() ? rawName : name.trim();
                if (!PermissionRules.isValidPlayerName(name)) {
                    if (warn) {
                        logger.warning("Player '" + rawName + "' in " + FILE_NAME + " has an invalid name field. Using '"
                                + rawName + "'.");
                    }
                    name = rawName;
                }
                String rank = normalizeId(section.getString("rank"));
                if (rank != null && !ranks.containsKey(rank)) {
                    if (warn) {
                        logger.warning("Player '" + name + "' has unknown rank '" + rank + "' in " + FILE_NAME
                                + ". Ignoring the rank.");
                    }
                    rank = null;
                }
                Map<String, Boolean> permissions = readPermissions(section, "permissions", warn, "player '" + name + "'");
                players.put(name.toLowerCase(Locale.ROOT), new PlayerEntry(name, rank, permissions));
            }
        }
        return !ranks.isEmpty();
    }

    private Map<String, Boolean> readPermissions(ConfigurationSection parent, String key, boolean warn, String context) {
        Map<String, Boolean> permissions = new TreeMap<>();
        if (parent.isList(key)) {
            List<?> list = parent.getList(key);
            if (list != null) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> map) {
                        flattenMap(map, "", permissions, warn, context);
                    } else if (item instanceof String line) {
                        parsePermissionLine(line, permissions, warn, context);
                    } else if (item != null && warn) {
                        logger.warning("Invalid permission entry '" + item + "' for " + context + " in " + FILE_NAME
                                + ". Skipping it.");
                    }
                }
            }
            return permissions;
        }
        if (parent.isConfigurationSection(key)) {
            ConfigurationSection section = parent.getConfigurationSection(key);
            if (section != null) {
                flattenMap(section.getValues(false), "", permissions, warn, context);
            }
            return permissions;
        }
        if (parent.contains(key) && warn) {
            logger.warning("'" + key + "' for " + context + " in " + FILE_NAME
                    + " must be a list or map of permission nodes to true/false.");
        }
        return permissions;
    }

    private void parsePermissionLine(String line, Map<String, Boolean> out, boolean warn, String context) {
        String trimmed = line.trim();
        int colon = trimmed.lastIndexOf(':');
        if (colon <= 0 || colon == trimmed.length() - 1) {
            if (warn) {
                logger.warning("Invalid permission entry '" + line + "' for " + context + " in " + FILE_NAME
                        + ". Use \"node: true\" or \"node: false\". Skipping it.");
            }
            return;
        }
        addPermissionValue(trimmed.substring(0, colon), trimmed.substring(colon + 1).trim(), out, warn, context);
    }

    private void flattenMap(Map<?, ?> map, String prefix, Map<String, Boolean> out, boolean warn, String context) {
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                if (warn) {
                    logger.warning("Permission keys for " + context + " in " + FILE_NAME + " must be text. Skipping one.");
                }
                continue;
            }
            String node = prefix.isEmpty() ? key : prefix + "." + key;
            Object value = entry.getValue();
            if (value instanceof ConfigurationSection child) {
                flattenMap(child.getValues(false), node, out, warn, context);
            } else if (value instanceof Map<?, ?> child) {
                flattenMap(child, node, out, warn, context);
            } else {
                addPermissionValue(node, value, out, warn, context);
            }
        }
    }

    private void addPermissionValue(String rawNode, Object value, Map<String, Boolean> out, boolean warn,
                                    String context) {
        Boolean parsed = parseBoolean(value);
        if (parsed == null) {
            if (warn) {
                logger.warning("Permission '" + rawNode + "' for " + context + " in " + FILE_NAME
                        + " must be true or false. Skipping it.");
            }
            return;
        }
        String node = PermissionRules.normalizeNode(rawNode);
        if (!PermissionRules.isValidNode(node)) {
            if (warn) {
                logger.warning("Invalid permission node '" + rawNode + "' for " + context + " in " + FILE_NAME
                        + ". Skipping it.");
            }
            return;
        }
        out.put(node, parsed);
    }

    private static Boolean parseBoolean(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof String string) {
            if (string.equalsIgnoreCase("true")) {
                return true;
            }
            if (string.equalsIgnoreCase("false")) {
                return false;
            }
        }
        return null;
    }

    private static String cleanDisplayName(String raw, String fallback) {
        String value = raw == null ? fallback : Text.stripColor(raw.trim());
        if (value.isBlank()) {
            value = fallback;
        }
        return Text.truncate(value, 32);
    }

    private String normalizeColor(String raw, String fallback, boolean warn, String context) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String color = raw.trim();
        if (!Text.isHexColor(color)) {
            if (warn) {
                logger.warning("Invalid color '" + raw + "' for " + context + " in " + FILE_NAME + ". Using "
                        + fallback + ".");
            }
            return fallback;
        }
        return color.toUpperCase(Locale.ROOT);
    }

    private static String normalizeId(String raw) {
        if (raw == null) {
            return null;
        }
        String id = raw.trim().toLowerCase(Locale.ROOT);
        return PermissionRules.isValidId(id) ? id : null;
    }

    public static String titleCase(String id) {
        if (id == null || id.isBlank()) {
            return "Rank";
        }
        String[] parts = id.trim().toLowerCase(Locale.ROOT).split("[_\\-\\s]+");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (result.length() > 0) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return result.length() == 0 ? id : result.toString();
    }

    private static YamlConfiguration loadBundled(Logger logger) {
        try (InputStream input = PermissionManager.class.getResourceAsStream("/" + FILE_NAME)) {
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

    public synchronized void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().setHeader(HEADER);
        yaml.set("default-rank", defaultRankId);
        for (Rank rank : ranks.values()) {
            String path = "ranks." + rank.id();
            yaml.set(path + ".name", rank.displayName());
            yaml.set(path + ".color", rank.color());
            yaml.set(path + ".permissions", permissionList(rank.permissions()));
        }
        if (presets.isEmpty()) {
            yaml.set("presets", new LinkedHashMap<String, Object>());
        } else {
            for (Preset preset : presets.values()) {
                String path = "presets." + preset.id();
                yaml.set(path + ".name", preset.displayName());
                yaml.set(path + ".rank", preset.targetRank());
                yaml.set(path + ".color", preset.color());
                yaml.set(path + ".permissions", permissionList(preset.permissions()));
            }
        }
        if (players.isEmpty()) {
            yaml.set("players", new LinkedHashMap<String, Object>());
        } else {
            for (PlayerEntry entry : players.values()) {
                String path = "players." + entry.name();
                yaml.set(path + ".name", entry.name());
                if (entry.rank() != null) {
                    yaml.set(path + ".rank", entry.rank());
                }
                yaml.set(path + ".permissions", permissionList(entry.permissions()));
            }
        }
        try {
            AtomicFiles.writeString(dataFolder.resolve(FILE_NAME), yaml.saveToString());
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Could not save " + FILE_NAME + ".", exception);
        }
    }

    private static List<Map<String, Object>> permissionList(Map<String, Boolean> permissions) {
        List<Map<String, Object>> list = new ArrayList<>(permissions.size());
        for (Map.Entry<String, Boolean> entry : new TreeMap<>(permissions).entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put(entry.getKey(), entry.getValue());
            list.add(item);
        }
        return list;
    }

    public synchronized List<Rank> getRanks() {
        return List.copyOf(ranks.values());
    }

    public synchronized List<Preset> getPresets() {
        return List.copyOf(presets.values());
    }

    public synchronized Optional<Rank> findRank(String query) {
        if (query == null) {
            return Optional.empty();
        }
        String trimmed = query.trim();
        if (trimmed.isEmpty()) {
            return Optional.empty();
        }
        Rank byId = ranks.get(trimmed.toLowerCase(Locale.ROOT));
        if (byId != null) {
            return Optional.of(byId);
        }
        for (Rank rank : ranks.values()) {
            if (rank.displayName().equalsIgnoreCase(trimmed)) {
                return Optional.of(rank);
            }
        }
        return Optional.empty();
    }

    public synchronized Optional<Preset> findPreset(String query) {
        if (query == null) {
            return Optional.empty();
        }
        String trimmed = query.trim();
        if (trimmed.isEmpty()) {
            return Optional.empty();
        }
        Preset byId = presets.get(trimmed.toLowerCase(Locale.ROOT));
        if (byId != null) {
            return Optional.of(byId);
        }
        for (Preset preset : presets.values()) {
            if (preset.displayName().equalsIgnoreCase(trimmed)) {
                return Optional.of(preset);
            }
        }
        return Optional.empty();
    }

    public synchronized Optional<PlayerEntry> findPlayer(String playerName) {
        if (playerName == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(players.get(playerName.trim().toLowerCase(Locale.ROOT)));
    }

    /**
     * Resolves a CLI target. Supports optional "rank:" and "player:" prefixes.
     * Without a prefix, a matching rank wins; otherwise a valid player name is
     * used. Player targets are created on demand when a permission is set.
     */
    public synchronized Optional<Target> resolveTarget(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String input = raw.trim();
        if (input.isEmpty()) {
            return Optional.empty();
        }
        String lower = input.toLowerCase(Locale.ROOT);
        if (lower.startsWith("rank:")) {
            String name = input.substring(input.indexOf(':') + 1).trim();
            return findRank(name).map(rank -> new Target(TargetKind.RANK, rank.id(), rank.displayName()));
        }
        if (lower.startsWith("player:")) {
            String name = input.substring(input.indexOf(':') + 1).trim();
            if (!PermissionRules.isValidPlayerName(name)) {
                return Optional.empty();
            }
            return Optional.of(playerTarget(name));
        }
        Optional<Rank> rank = findRank(input);
        if (rank.isPresent()) {
            return Optional.of(new Target(TargetKind.RANK, rank.get().id(), rank.get().displayName()));
        }
        if (PermissionRules.isValidPlayerName(input)) {
            return Optional.of(playerTarget(input));
        }
        return Optional.empty();
    }

    private Target playerTarget(String name) {
        PlayerEntry existing = players.get(name.toLowerCase(Locale.ROOT));
        String displayName = existing != null ? existing.name() : name;
        return new Target(TargetKind.PLAYER, name.toLowerCase(Locale.ROOT), displayName);
    }

    public synchronized Set<String> allConfiguredNodes() {
        Set<String> nodes = new TreeSet<>();
        for (Rank rank : ranks.values()) {
            nodes.addAll(rank.permissions().keySet());
        }
        for (Preset preset : presets.values()) {
            nodes.addAll(preset.permissions().keySet());
        }
        for (PlayerEntry entry : players.values()) {
            nodes.addAll(entry.permissions().keySet());
        }
        return nodes;
    }

    public synchronized Map<String, Boolean> effectiveRankPermissions(String rankId,
                                                                      Collection<String> catalog) {
        Rank rank = rankId == null ? null : ranks.get(rankId.toLowerCase(Locale.ROOT));
        if (rank == null) {
            return Map.of();
        }
        return expandLayer(rank.permissions(), normalizeCatalog(catalog));
    }

    public synchronized Map<String, Boolean> effectivePlayerPermissions(String playerName,
                                                                        Collection<String> catalog) {
        Set<String> nodes = normalizeCatalog(catalog);
        Map<String, Boolean> effective = new TreeMap<>();
        Rank defaultRank = ranks.get(defaultRankId);
        if (defaultRank != null) {
            effective.putAll(expandLayer(defaultRank.permissions(), nodes));
        }
        PlayerEntry entry = playerName == null ? null : players.get(playerName.trim().toLowerCase(Locale.ROOT));
        if (entry != null) {
            if (entry.rank() != null && !entry.rank().equals(defaultRankId)) {
                Rank assigned = ranks.get(entry.rank());
                if (assigned != null) {
                    effective.putAll(expandLayer(assigned.permissions(), nodes));
                }
            }
            effective.putAll(expandLayer(entry.permissions(), nodes));
        }
        return effective;
    }

    private static Set<String> normalizeCatalog(Collection<String> catalog) {
        Set<String> nodes = new TreeSet<>();
        if (catalog != null) {
            for (String node : catalog) {
                String normalized = PermissionRules.normalizeNode(node);
                if (!normalized.isEmpty()) {
                    nodes.add(normalized);
                }
            }
        }
        return nodes;
    }

    /**
     * Expands wildcard entries over the catalog and applies exact entries so a
     * more specific node wins inside the same layer.
     */
    static Map<String, Boolean> expandLayer(Map<String, Boolean> permissions, Collection<String> catalog) {
        Map<String, Boolean> result = new TreeMap<>();
        if (permissions == null || permissions.isEmpty()) {
            return result;
        }
        Collection<String> nodes = catalog == null ? List.of() : catalog;
        List<Map.Entry<String, Boolean>> wildcardEntries = new ArrayList<>();
        for (Map.Entry<String, Boolean> entry : permissions.entrySet()) {
            if (entry.getKey().indexOf('*') >= 0) {
                wildcardEntries.add(entry);
            }
        }
        wildcardEntries.sort(Comparator.comparingInt(
                (Map.Entry<String, Boolean> entry) -> wildcardSpecificity(entry.getKey())));
        for (Map.Entry<String, Boolean> entry : wildcardEntries) {
            for (String node : nodes) {
                if (PermissionRules.matches(entry.getKey(), node)) {
                    result.put(node, entry.getValue());
                }
            }
        }
        for (Map.Entry<String, Boolean> entry : permissions.entrySet()) {
            result.put(entry.getKey(), entry.getValue());
        }
        return result;
    }

    private static int wildcardSpecificity(String grant) {
        return grant.equals("*") ? 0 : Math.max(1, grant.length() - 1);
    }

    public synchronized boolean setRankPermission(String rankId, String node, boolean value) {
        String id = normalizeId(rankId);
        Rank rank = id == null ? null : ranks.get(id);
        if (rank == null) {
            throw new IllegalArgumentException("Unknown rank: " + rankId);
        }
        String normalized = requireNode(node);
        if (!putRankPermission(rank, normalized, value)) {
            return false;
        }
        save();
        return true;
    }

    public synchronized boolean toggleRankPermission(String rankId, String node, Collection<String> catalog) {
        String id = normalizeId(rankId);
        Rank rank = id == null ? null : ranks.get(id);
        if (rank == null) {
            throw new IllegalArgumentException("Unknown rank: " + rankId);
        }
        String normalized = requireNode(node);
        boolean current = effectiveRankPermissions(rank.id(), catalog).getOrDefault(normalized, false);
        boolean next = !current;
        if (putRankPermission(rank, normalized, next)) {
            save();
        }
        return next;
    }

    private boolean putRankPermission(Rank rank, String node, boolean value) {
        Boolean previous = rank.permissions().get(node);
        if (previous != null && previous == value) {
            return false;
        }
        Map<String, Boolean> updated = new TreeMap<>(rank.permissions());
        updated.put(node, value);
        ranks.put(rank.id(), new Rank(rank.id(), rank.displayName(), rank.color(), updated));
        return true;
    }

    public synchronized boolean setPlayerPermission(String playerName, String node, boolean value) {
        String key = requirePlayerKey(playerName);
        String normalized = requireNode(node);
        PlayerEntry existing = players.get(key);
        Map<String, Boolean> permissions = existing == null ? new TreeMap<>() : new TreeMap<>(existing.permissions());
        Boolean previous = permissions.get(normalized);
        if (previous != null && previous == value) {
            return false;
        }
        permissions.put(normalized, value);
        String displayName = existing != null ? existing.name() : playerName.trim();
        String rank = existing != null ? existing.rank() : null;
        players.put(key, new PlayerEntry(displayName, rank, permissions));
        save();
        return true;
    }

    /**
     * Assigns a rank to a player, or clears the rank when rankName is null,
     * blank or "none". Returns true when the stored entry changed.
     */
    public synchronized boolean setPlayerRank(String playerName, String rankName) {
        String key = requirePlayerKey(playerName);
        PlayerEntry existing = players.get(key);
        String displayName = existing != null ? existing.name() : playerName.trim();
        Map<String, Boolean> permissions = existing != null ? existing.permissions() : Map.of();
        if (rankName == null || rankName.isBlank() || rankName.trim().equalsIgnoreCase("none")) {
            if (existing == null) {
                return false;
            }
            if (permissions.isEmpty()) {
                players.remove(key);
            } else {
                players.put(key, new PlayerEntry(displayName, null, permissions));
            }
            save();
            return true;
        }
        Rank rank = findRank(rankName).orElseThrow(() -> new IllegalArgumentException("Unknown rank: " + rankName));
        if (existing != null && Objects.equals(existing.rank(), rank.id())) {
            return false;
        }
        players.put(key, new PlayerEntry(displayName, rank.id(), permissions));
        save();
        return true;
    }

    /**
     * Replaces the preset target rank's permissions with the preset permissions,
     * creating the rank if it does not exist. Returns the target rank id.
     */
    public synchronized String applyPreset(String presetId) {
        Preset preset = findPreset(presetId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown preset: " + presetId));
        String target = preset.targetRank();
        Rank existing = ranks.get(target);
        Rank updated = existing == null
                ? new Rank(target, titleCase(target), preset.color(), preset.permissions())
                : new Rank(target, existing.displayName(), existing.color(), preset.permissions());
        ranks.put(target, updated);
        save();
        return target;
    }

    private static String requireNode(String raw) {
        String node = PermissionRules.normalizeNode(raw);
        if (!PermissionRules.isValidNode(node)) {
            throw new IllegalArgumentException("Invalid permission node: " + raw);
        }
        return node;
    }

    private static String requirePlayerKey(String playerName) {
        if (!PermissionRules.isValidPlayerName(playerName)) {
            throw new IllegalArgumentException("Invalid player name: " + playerName);
        }
        return playerName.trim().toLowerCase(Locale.ROOT);
    }
}
