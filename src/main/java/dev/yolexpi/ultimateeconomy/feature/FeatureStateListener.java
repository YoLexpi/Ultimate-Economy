package dev.yolexpi.ultimateeconomy.feature;

/**
 * Called after a registered feature changes state.
 */
@FunctionalInterface
public interface FeatureStateListener {
    void onStateChange(Feature feature, FeatureState previousState, FeatureState newState);
}
