package dev.yolexpi.ultimateeconomy.tablist;

import java.util.Locale;
import java.util.Optional;

/**
 * Sorting modes for the player list.
 */
public enum TablistSort {
    NONE("none"),
    NAME("name"),
    MONEY("money");

    private final String configKey;

    TablistSort(String configKey) {
        this.configKey = configKey;
    }

    public String configKey() {
        return configKey;
    }

    static Optional<TablistSort> parse(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        for (TablistSort sort : values()) {
            if (sort.configKey.equals(value)) {
                return Optional.of(sort);
            }
        }
        return Optional.empty();
    }
}
