package dev.yolexpi.ultimateeconomy.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class FeatureStateTest {
    @Test
    void parsesConfigValuesIgnoringCaseAndWhitespace() {
        assertEquals(Optional.of(FeatureState.ENABLED), FeatureState.fromConfig("enabled"));
        assertEquals(Optional.of(FeatureState.MAINTENANCE), FeatureState.fromConfig("  Maintenance "));
        assertEquals(Optional.of(FeatureState.DISABLED), FeatureState.fromConfig("DISABLED"));
    }

    @Test
    void rejectsUnknownValues() {
        assertTrue(FeatureState.fromConfig(null).isEmpty());
        assertTrue(FeatureState.fromConfig("").isEmpty());
        assertTrue(FeatureState.fromConfig("paused").isEmpty());
    }

    @Test
    void configKeysMatchParsing() {
        for (FeatureState state : FeatureState.values()) {
            assertEquals(Optional.of(state), FeatureState.fromConfig(state.configKey()));
        }
    }
}
