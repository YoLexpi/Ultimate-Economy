package dev.yolexpi.ultimateeconomy.feature;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import org.bukkit.Material;

/**
 * Describes one real plugin feature. Only registered features are shown in
 * /ue features and can be toggled there.
 */
public final class Feature {
    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9][a-z0-9_-]*");
    private static final Pattern COMMAND_PATTERN = Pattern.compile("[a-z0-9][a-z0-9_-]*");

    private final String id;
    private final String name;
    private final String description;
    private final Material icon;
    private final FeatureState defaultState;
    private final List<FeatureCommand> commands;

    private Feature(Builder builder) {
        if (builder.id == null || !ID_PATTERN.matcher(builder.id).matches()) {
            throw new IllegalArgumentException("Feature id must match " + ID_PATTERN.pattern() + ": " + builder.id);
        }
        if (builder.name == null || builder.name.isBlank()) {
            throw new IllegalArgumentException("Feature name must not be blank.");
        }
        if (builder.description == null || builder.description.isBlank()) {
            throw new IllegalArgumentException("Feature description must not be blank.");
        }
        if (builder.icon == null) {
            throw new IllegalArgumentException("Feature icon must not be null.");
        }

        List<FeatureCommand> copiedCommands = new ArrayList<>(builder.commands);
        Set<String> commandNames = new HashSet<>();
        for (FeatureCommand command : copiedCommands) {
            if (command == null) {
                throw new IllegalArgumentException("Feature commands must not be null.");
            }
            validateCommandName(command.name(), commandNames);
            for (String alias : command.aliases()) {
                validateCommandName(alias, commandNames);
            }
        }

        this.id = builder.id;
        this.name = builder.name;
        this.description = builder.description;
        this.icon = builder.icon;
        this.defaultState = builder.defaultState == null ? FeatureState.ENABLED : builder.defaultState;
        this.commands = Collections.unmodifiableList(copiedCommands);
    }

    private static void validateCommandName(String name, Set<String> used) {
        if (name == null || !COMMAND_PATTERN.matcher(name).matches()) {
            throw new IllegalArgumentException("Command name must match " + COMMAND_PATTERN.pattern() + ": " + name);
        }
        if (!used.add(name)) {
            throw new IllegalArgumentException("Duplicate command name or alias in feature: " + name);
        }
    }

    public static Builder builder(String id, String name, String description, Material icon) {
        return new Builder(id, name, description, icon);
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public Material icon() {
        return icon;
    }

    public FeatureState defaultState() {
        return defaultState;
    }

    public List<FeatureCommand> commands() {
        return commands;
    }

    public static final class Builder {
        private final String id;
        private final String name;
        private final String description;
        private final Material icon;
        private final List<FeatureCommand> commands = new ArrayList<>();
        private FeatureState defaultState = FeatureState.ENABLED;

        private Builder(String id, String name, String description, Material icon) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.icon = icon;
        }

        public Builder defaultState(FeatureState defaultState) {
            this.defaultState = Objects.requireNonNull(defaultState, "defaultState");
            return this;
        }

        public Builder command(FeatureCommand command) {
            this.commands.add(Objects.requireNonNull(command, "command"));
            return this;
        }

        public Builder commands(Collection<? extends FeatureCommand> commands) {
            Objects.requireNonNull(commands, "commands");
            for (FeatureCommand command : commands) {
                this.commands.add(Objects.requireNonNull(command, "command"));
            }
            return this;
        }

        public Feature build() {
            return new Feature(this);
        }
    }
}
