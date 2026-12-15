package dev.yolexpi.ultimateeconomy.feature;

public interface FeatureCommandRegistrar {
    void register(Feature feature, FeatureCommand command, FeatureDispatcher dispatcher);

    void unregister(Feature feature);

    void syncCommands();
}
