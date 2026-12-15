package dev.yolexpi.ultimateeconomy.feature;

import java.util.Locale;
import java.util.Optional;

public enum FeatureState {
    ENABLED("enabled", "Enabled"),
    MAINTENANCE("maintenance", "Maintenance"),
    DISABLED("disabled", "Disabled");

    private final String configKey;
    private final String displayName;

    FeatureState(String configKey, String displayName) {
        this.configKey = configKey;
        this.displayName = displayName;
    }

    public String configKey() {
        return configKey;
    }

    public String displayName() {
        return displayName;
    }

    public static Optional<FeatureState> fromConfig(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        for (FeatureState state : values()) {
            if (state.configKey.equals(normalized)) {
                return Optional.of(state);
            }
        }
        return Optional.empty();
    }
}
