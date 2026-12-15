package dev.yolexpi.ultimateeconomy.feature;

import dev.yolexpi.ultimateeconomy.message.Messages;
import dev.yolexpi.ultimateeconomy.permission.PermissionNodes;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.command.CommandSender;

/**
 * Registry, state storage and command gate for every plugin feature.
 */
public final class FeatureService implements FeatureDispatcher {
    public enum Access {
        ALLOWED,
        MAINTENANCE,
        DISABLED,
        NO_PERMISSION
    }

    private final FeatureStateStore store;
    private final FeatureCommandRegistrar registrar;
    private final Messages messages;
    private final Logger logger;
    private final List<FeatureStateListener> stateListeners = new ArrayList<>();
    private final Map<String, Feature> features = new LinkedHashMap<>();
    private final Map<String, FeatureState> states = new HashMap<>();
    private final Map<String, String> commandOwners = new HashMap<>();
    private final Map<String, FeatureState> storedStates;

    public FeatureService(FeatureStateStore store, FeatureCommandRegistrar registrar, Messages messages, Logger logger) {
        this.store = Objects.requireNonNull(store, "store");
        this.registrar = Objects.requireNonNull(registrar, "registrar");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.storedStates = new HashMap<>(store.load());
    }

    public synchronized void addStateListener(FeatureStateListener listener) {
        stateListeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public synchronized void removeStateListener(FeatureStateListener listener) {
        stateListeners.remove(listener);
    }

    public synchronized Feature register(Feature feature) {
        Objects.requireNonNull(feature, "feature");
        if (features.containsKey(feature.id())) {
            throw new IllegalArgumentException("Feature '" + feature.id() + "' is already registered.");
        }
        for (FeatureCommand command : feature.commands()) {
            requireAvailableCommand(command.name(), feature);
            for (String alias : command.aliases()) {
                requireAvailableCommand(alias, feature);
            }
        }

        features.put(feature.id(), feature);
        for (FeatureCommand command : feature.commands()) {
            commandOwners.put(command.name(), feature.id());
            for (String alias : command.aliases()) {
                commandOwners.put(alias, feature.id());
            }
        }

        FeatureState state = storedStates.getOrDefault(feature.id(), feature.defaultState());
        states.put(feature.id(), state);
        if (state != FeatureState.DISABLED) {
            registerCommands(feature);
        }
        persist();
        registrar.syncCommands();
        return feature;
    }

    private void requireAvailableCommand(String commandName, Feature feature) {
        String owner = commandOwners.get(commandName);
        if (owner != null) {
            throw new IllegalArgumentException("Command '/" + commandName + "' of feature '" + feature.id()
                    + "' is already used by feature '" + owner + "'.");
        }
    }

    public synchronized List<Feature> getFeatures() {
        return List.copyOf(features.values());
    }

    public synchronized Feature getFeature(String featureId) {
        return features.get(featureId);
    }

    public synchronized FeatureState getState(String featureId) {
        FeatureState state = states.get(featureId);
        if (state == null) {
            throw new IllegalArgumentException("Unknown feature: " + featureId);
        }
        return state;
    }

    public synchronized FeatureState getState(Feature feature) {
        Objects.requireNonNull(feature, "feature");
        return getState(feature.id());
    }

    public synchronized FeatureState setState(String featureId, FeatureState newState) {
        Objects.requireNonNull(newState, "newState");
        Feature feature = features.get(featureId);
        if (feature == null) {
            throw new IllegalArgumentException("Unknown feature: " + featureId);
        }
        FeatureState previous = states.get(featureId);
        if (previous == newState) {
            return newState;
        }

        states.put(featureId, newState);
        if (previous == FeatureState.DISABLED && newState != FeatureState.DISABLED) {
            registerCommands(feature);
        } else if (previous != FeatureState.DISABLED && newState == FeatureState.DISABLED) {
            registrar.unregister(feature);
        }
        persist();
        registrar.syncCommands();
        notifyStateListeners(feature, previous, newState);
        return newState;
    }

    private void notifyStateListeners(Feature feature, FeatureState previousState, FeatureState newState) {
        for (FeatureStateListener listener : List.copyOf(stateListeners)) {
            try {
                listener.onStateChange(feature, previousState, newState);
            } catch (RuntimeException exception) {
                logger.log(Level.SEVERE, "Feature state listener failed for '" + feature.id() + "'.", exception);
            }
        }
    }

    /**
     * Switches Maintenance on or off. Turning it on from Disabled re-registers
     * the commands and puts them into maintenance mode.
     */
    public synchronized FeatureState toggleMaintenance(String featureId) {
        FeatureState current = getState(featureId);
        return setState(featureId, current == FeatureState.MAINTENANCE ? FeatureState.ENABLED : FeatureState.MAINTENANCE);
    }

    /**
     * Switches Disable on or off. Disabling removes the feature commands.
     */
    public synchronized FeatureState toggleDisabled(String featureId) {
        FeatureState current = getState(featureId);
        return setState(featureId, current == FeatureState.DISABLED ? FeatureState.ENABLED : FeatureState.DISABLED);
    }

    public Access checkAccess(Feature feature, FeatureCommand command, Predicate<String> hasPermission) {
        Objects.requireNonNull(feature, "feature");
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(hasPermission, "hasPermission");

        FeatureState state = getState(feature.id());
        if (state == FeatureState.DISABLED) {
            return Access.DISABLED;
        }
        if (state == FeatureState.MAINTENANCE && !canBypassMaintenance(feature, hasPermission)) {
            return Access.MAINTENANCE;
        }
        String requiredPermission = command.permission();
        if (requiredPermission != null && !requiredPermission.isBlank()
                && !hasPermission.test(requiredPermission)) {
            return Access.NO_PERMISSION;
        }
        return Access.ALLOWED;
    }

    public boolean canBypassMaintenance(Feature feature, CommandSender sender) {
        Objects.requireNonNull(feature, "feature");
        Objects.requireNonNull(sender, "sender");
        return canBypassMaintenance(feature, sender::hasPermission);
    }

    private static boolean canBypassMaintenance(Feature feature, Predicate<String> hasPermission) {
        return hasPermission.test(PermissionNodes.ADMIN)
                || hasPermission.test(PermissionNodes.MAINTENANCE_BYPASS)
                || hasPermission.test(PermissionNodes.maintenanceBypass(feature.id()));
    }

    @Override
    public void dispatch(Feature feature, FeatureCommand command, CommandSender sender, String label, String[] args) {
        Access access = checkAccess(feature, command, sender::hasPermission);
        switch (access) {
            case ALLOWED -> {
                try {
                    command.execute(sender, label, args);
                } catch (RuntimeException exception) {
                    logger.log(Level.SEVERE, "Error while running /" + command.name(), exception);
                    sender.sendMessage(messages.text("feature.error"));
                }
            }
            case MAINTENANCE -> sender.sendMessage(messages.text("feature.maintenance", "feature", feature.name()));
            case NO_PERMISSION -> sender.sendMessage(messages.text("feature.no-permission"));
            case DISABLED -> {
                // Disabled commands are unregistered. Nothing should reach this branch.
            }
        }
    }

    @Override
    public List<String> tabComplete(Feature feature, FeatureCommand command, CommandSender sender, String alias, String[] args) {
        if (checkAccess(feature, command, sender::hasPermission) != Access.ALLOWED) {
            return List.of();
        }
        List<String> completions = command.tabComplete(sender, alias, args);
        return completions == null ? List.of() : completions;
    }

    private void registerCommands(Feature feature) {
        for (FeatureCommand command : feature.commands()) {
            registrar.register(feature, command, this);
        }
    }

    private void persist() {
        try {
            store.save(states);
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Could not save feature states to " + FeatureStateStore.FILE_NAME, exception);
        }
    }
}
