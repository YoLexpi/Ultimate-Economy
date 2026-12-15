package dev.yolexpi.ultimateeconomy.money;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Holds player balances and player identities in memory and saves every change
 * to balances.yml.
 *
 * A player can have more than one UUID: online-mode servers use the Mojang
 * UUID, offline-mode servers use a UUID made from the player name, and mixed
 * servers can use both. Accounts are linked by name so the same player keeps
 * one balance in all of these cases.
 */
public final class MoneyService {
    private final BalanceStore store;
    private final Logger logger;
    private final Map<UUID, Long> balances = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final Map<UUID, UUID> aliases = new HashMap<>();
    private final Map<String, UUID> nameIndex = new HashMap<>();
    private boolean dirty;

    public MoneyService(BalanceStore store, Logger logger) {
        this.store = Objects.requireNonNull(store, "store");
        this.logger = Objects.requireNonNull(logger, "logger");
        BalanceStore.Data data = store.load();
        balances.putAll(data.balances());
        names.putAll(data.names());
        aliases.putAll(data.aliases());
        boolean changed = normalizeAccounts();
        rebuildNameIndex();
        if (changed) {
            save();
        }
    }

    /**
     * The UUID an offline-mode server makes from a player name.
     */
    static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    static boolean isOfflineUuid(UUID playerId, String name) {
        return playerId != null && name != null && offlineUuid(name).equals(playerId);
    }

    public synchronized long getBalance(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return balances.getOrDefault(resolveAlias(playerId), 0L);
    }

    public synchronized void setBalance(UUID playerId, long amount) {
        Objects.requireNonNull(playerId, "playerId");
        if (amount < 0) {
            throw new IllegalArgumentException("Money cannot be negative.");
        }
        UUID account = resolveAlias(playerId);
        Long previous = balances.put(account, amount);
        if (previous == null || previous != amount) {
            persist();
        }
    }

    /**
     * Adds money and returns the new balance. Non-positive amounts are ignored.
     * The balance stops at Long.MAX_VALUE instead of overflowing.
     */
    public synchronized long addBalance(UUID playerId, long amount) {
        Objects.requireNonNull(playerId, "playerId");
        UUID account = resolveAlias(playerId);
        long current = balances.getOrDefault(account, 0L);
        if (amount <= 0) {
            return current;
        }
        long updated = saturatedAdd(current, amount);
        balances.put(account, updated);
        persist();
        return updated;
    }

    /**
     * Remembers the player's current name and links different UUIDs of the
     * same player. Call this when a player joins or runs a money command.
     */
    public synchronized void rememberName(UUID playerId, String name) {
        Objects.requireNonNull(playerId, "playerId");
        if (name == null || name.isBlank()) {
            return;
        }
        String trimmed = name.trim();
        String key = trimmed.toLowerCase(Locale.ROOT);

        UUID resolved = resolveAlias(playerId);
        UUID uuidAccount = aliases.containsKey(playerId) || hasAccountData(resolved) ? resolved : null;
        UUID nameAccount = nameIndex.get(key);
        if (nameAccount != null) {
            nameAccount = resolveAlias(nameAccount);
        }

        boolean changed = false;
        UUID account;

        if (uuidAccount != null && nameAccount != null && !uuidAccount.equals(nameAccount)) {
            UUID keep = chooseCanonical(uuidAccount, nameAccount, trimmed);
            UUID drop = keep.equals(uuidAccount) ? nameAccount : uuidAccount;
            mergeInto(keep, drop);
            changed = true;
            logger.info("Merged money accounts for " + trimmed + ": " + drop + " -> " + keep + ".");
            account = keep;
        } else if (uuidAccount != null) {
            account = uuidAccount;
        } else if (nameAccount != null) {
            account = nameAccount;
        } else {
            account = playerId;
        }

        if (!account.equals(playerId) && !account.equals(aliases.get(playerId))) {
            aliases.put(playerId, account);
            changed = true;
        }

        if (!trimmed.equals(names.get(account))) {
            names.put(account, trimmed);
            changed = true;
        }

        if (changed) {
            rebuildNameIndex();
            persist();
        }
    }

    public synchronized Optional<UUID> findUuidByName(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        UUID account = nameIndex.get(name.trim().toLowerCase(Locale.ROOT));
        return Optional.ofNullable(account == null ? null : resolveAlias(account));
    }

    public synchronized Optional<String> getName(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return Optional.ofNullable(names.get(resolveAlias(playerId)));
    }

    /**
     * Saves the current balances, names and links to disk now.
     */
    public synchronized void save() {
        try {
            store.save(balances, names, aliases);
            dirty = false;
        } catch (IOException exception) {
            dirty = true;
            logger.log(Level.SEVERE, "Could not save money balances to " + BalanceStore.FILE_NAME
                    + ". Balances stay in memory and the plugin will retry.", exception);
        }
    }

    /**
     * Saves only when a previous save failed or a change has not reached disk.
     */
    public synchronized void saveIfDirty() {
        if (dirty) {
            save();
        }
    }

    private void persist() {
        dirty = true;
        save();
    }

    private UUID resolveAlias(UUID playerId) {
        UUID current = playerId;
        for (int hops = 0; hops <= aliases.size(); hops++) {
            UUID next = aliases.get(current);
            if (next == null) {
                return current;
            }
            current = next;
        }
        return playerId;
    }

    private UUID followAliases(UUID start) {
        UUID current = start;
        Set<UUID> seen = new HashSet<>();
        while (aliases.containsKey(current)) {
            if (!seen.add(current)) {
                return null;
            }
            current = aliases.get(current);
        }
        return current;
    }

    private boolean hasAccountData(UUID account) {
        return balances.containsKey(account) || names.containsKey(account);
    }

    /**
     * Cleans loaded data: flattens links, moves old data to the main account
     * and merges duplicate accounts that have the same name.
     */
    private boolean normalizeAccounts() {
        boolean changed = false;

        Map<UUID, UUID> flattened = new HashMap<>();
        for (UUID aliasId : new ArrayList<>(aliases.keySet())) {
            UUID target = followAliases(aliasId);
            if (target == null || target.equals(aliasId)) {
                logger.warning("Removed invalid money account link for " + aliasId + ".");
                changed = true;
                continue;
            }
            if (!target.equals(aliases.get(aliasId))) {
                changed = true;
            }
            flattened.put(aliasId, target);
        }
        if (!flattened.equals(aliases)) {
            changed = true;
        }
        aliases.clear();
        aliases.putAll(flattened);

        for (UUID aliasId : new ArrayList<>(aliases.keySet())) {
            UUID target = aliases.get(aliasId);
            if (!hasAccountData(target)) {
                logger.warning("Removed money account link " + aliasId + " -> " + target
                        + " because the account is missing.");
                aliases.remove(aliasId);
                changed = true;
            }
        }

        for (UUID aliasId : new ArrayList<>(aliases.keySet())) {
            UUID target = resolveAlias(aliasId);
            if (balances.containsKey(aliasId) || names.containsKey(aliasId)) {
                mergeInto(target, aliasId);
                changed = true;
            }
        }

        Map<String, List<UUID>> accountsByName = new HashMap<>();
        for (Map.Entry<UUID, String> entry : names.entrySet()) {
            UUID account = resolveAlias(entry.getKey());
            accountsByName.computeIfAbsent(entry.getValue().toLowerCase(Locale.ROOT), key -> new ArrayList<>())
                    .add(account);
        }
        for (List<UUID> group : accountsByName.values()) {
            List<UUID> accounts = new ArrayList<>(new LinkedHashSet<>(group));
            if (accounts.size() < 2) {
                continue;
            }
            accounts.sort(accountPreference());
            UUID keep = accounts.get(0);
            for (int index = 1; index < accounts.size(); index++) {
                UUID drop = accounts.get(index);
                String name = names.get(keep) != null ? names.get(keep) : names.get(drop);
                mergeInto(keep, drop);
                if (name != null) {
                    names.put(keep, name);
                }
                changed = true;
                logger.info("Merged duplicate money accounts for " + name + ": " + drop + " -> " + keep + ".");
            }
        }
        return changed;
    }

    private Comparator<UUID> accountPreference() {
        return (first, second) -> {
            boolean firstOffline = isOfflineStyle(first);
            boolean secondOffline = isOfflineStyle(second);
            if (firstOffline != secondOffline) {
                return firstOffline ? 1 : -1;
            }
            return first.toString().compareTo(second.toString());
        };
    }

    private boolean isOfflineStyle(UUID account) {
        String name = names.get(account);
        return name != null && offlineUuid(name).equals(account);
    }

    private UUID chooseCanonical(UUID first, UUID second, String joiningName) {
        boolean firstOffline = isOfflineUuid(first, joiningName) || isOfflineStyle(first);
        boolean secondOffline = isOfflineUuid(second, joiningName) || isOfflineStyle(second);
        if (firstOffline != secondOffline) {
            return firstOffline ? second : first;
        }
        return first.toString().compareTo(second.toString()) <= 0 ? first : second;
    }

    /**
     * Moves everything from one account to another and keeps the old UUID as
     * an alias, so no balance is left behind on the old UUID.
     */
    private void mergeInto(UUID keep, UUID drop) {
        if (keep.equals(drop)) {
            return;
        }
        Long dropBalance = balances.remove(drop);
        if (dropBalance != null) {
            balances.put(keep, saturatedAdd(balances.getOrDefault(keep, 0L), dropBalance));
        }
        String dropName = names.remove(drop);
        if (dropName != null && !names.containsKey(keep)) {
            names.put(keep, dropName);
        }
        aliases.remove(drop);
        aliases.remove(keep);
        for (UUID aliasId : new ArrayList<>(aliases.keySet())) {
            if (drop.equals(aliases.get(aliasId))) {
                aliases.put(aliasId, keep);
            }
        }
        aliases.put(drop, keep);
    }

    private void rebuildNameIndex() {
        nameIndex.clear();
        for (Map.Entry<UUID, String> entry : names.entrySet()) {
            nameIndex.put(entry.getValue().toLowerCase(Locale.ROOT), resolveAlias(entry.getKey()));
        }
    }

    private static long saturatedAdd(long left, long right) {
        return right > Long.MAX_VALUE - left ? Long.MAX_VALUE : left + right;
    }
}
