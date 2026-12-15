package dev.yolexpi.ultimateeconomy.feature;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class BukkitFeatureCommandRegistrar implements FeatureCommandRegistrar {
    private static final String FALLBACK_PREFIX = "ultimateeconomy";

    private final Plugin plugin;
    private final CommandMap commandMap;
    private final Map<String, List<Command>> registered = new HashMap<>();

    public BukkitFeatureCommandRegistrar(Plugin plugin) {
        this.plugin = plugin;
        this.commandMap = Bukkit.getCommandMap();
    }

    @Override
    public void register(Feature feature, FeatureCommand command, FeatureDispatcher dispatcher) {
        Command existing = commandMap.getCommand(command.name());
        if (existing != null) {
            plugin.getLogger().warning("Feature '" + feature.id() + "' could not register /" + command.name()
                    + " because another command already uses that name.");
            return;
        }
        ManagedFeatureCommand managed = new ManagedFeatureCommand(feature, command, dispatcher);
        if (!commandMap.register(FALLBACK_PREFIX, managed)) {
            plugin.getLogger().warning("Feature '" + feature.id() + "' could not register /" + command.name() + ".");
            removeMappings(managed);
            return;
        }
        registered.computeIfAbsent(feature.id(), key -> new ArrayList<>()).add(managed);
    }

    @Override
    public void unregister(Feature feature) {
        List<Command> commands = registered.remove(feature.id());
        if (commands == null) {
            return;
        }
        for (Command command : commands) {
            removeMappings(command);
        }
    }

    /**
     * Command.unregister only resets the Command object. Paper's command map
     * also keeps label, alias and namespaced entries, so remove them directly.
     */
    private void removeMappings(Command command) {
        command.unregister(commandMap);
        Map<String, Command> knownCommands = commandMap.getKnownCommands();
        List<String> keys = new ArrayList<>();
        for (Map.Entry<String, Command> entry : knownCommands.entrySet()) {
            if (entry.getValue() == command) {
                keys.add(entry.getKey());
            }
        }
        for (String key : keys) {
            knownCommands.remove(key);
        }
    }

    @Override
    public void syncCommands() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            player.updateCommands();
        }
    }
}
