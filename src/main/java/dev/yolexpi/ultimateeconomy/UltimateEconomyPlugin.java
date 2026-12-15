package dev.yolexpi.ultimateeconomy;

import dev.yolexpi.ultimateeconomy.command.AdminCommand;
import dev.yolexpi.ultimateeconomy.command.BalanceCommand;
import dev.yolexpi.ultimateeconomy.command.SellCommand;
import dev.yolexpi.ultimateeconomy.feature.BukkitFeatureCommandRegistrar;
import dev.yolexpi.ultimateeconomy.feature.Feature;
import dev.yolexpi.ultimateeconomy.feature.FeatureCommandRegistrar;
import dev.yolexpi.ultimateeconomy.feature.FeatureService;
import dev.yolexpi.ultimateeconomy.feature.FeatureState;
import dev.yolexpi.ultimateeconomy.feature.FeatureStateStore;
import dev.yolexpi.ultimateeconomy.gui.FeatureMenu;
import dev.yolexpi.ultimateeconomy.gui.FeatureMenuListener;
import dev.yolexpi.ultimateeconomy.message.Messages;
import dev.yolexpi.ultimateeconomy.money.BalanceStore;
import dev.yolexpi.ultimateeconomy.money.MoneyJoinListener;
import dev.yolexpi.ultimateeconomy.money.MoneyService;
import dev.yolexpi.ultimateeconomy.money.SellMenuListener;
import dev.yolexpi.ultimateeconomy.money.SellPrices;
import dev.yolexpi.ultimateeconomy.money.SellService;
import dev.yolexpi.ultimateeconomy.permission.PermissionManager;
import dev.yolexpi.ultimateeconomy.permission.PermissionService;
import dev.yolexpi.ultimateeconomy.scoreboard.ScoreboardConfig;
import dev.yolexpi.ultimateeconomy.scoreboard.ScoreboardService;
import dev.yolexpi.ultimateeconomy.tablist.TablistConfig;
import dev.yolexpi.ultimateeconomy.tablist.TablistService;
import java.nio.file.Path;
import org.bukkit.Material;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class UltimateEconomyPlugin extends JavaPlugin {
    private Messages messages;
    private FeatureService featureService;
    private FeatureMenu featureMenu;
    private MoneyService moneyService;
    private SellService sellService;
    private ScoreboardService scoreboardService;
    private TablistService tablistService;
    private PermissionManager permissionManager;
    private PermissionService permissionService;
    private BukkitTask moneySaveTask;

    @Override
    public void onEnable() {
        Path dataFolder = getDataFolder().toPath();
        messages = new Messages(dataFolder, getLogger());
        FeatureStateStore store = new FeatureStateStore(dataFolder, getLogger());
        FeatureCommandRegistrar registrar = new BukkitFeatureCommandRegistrar(this);
        featureService = new FeatureService(store, registrar, messages, getLogger());
        featureMenu = new FeatureMenu(featureService, messages);
        moneyService = new MoneyService(new BalanceStore(dataFolder, getLogger()), getLogger());
        // Normally every change is already on disk. This only retries after a failed save.
        moneySaveTask = getServer().getScheduler().runTaskTimer(this, moneyService::saveIfDirty, 600L, 600L);
        SellPrices sellPrices = SellPrices.load(dataFolder, getLogger());
        sellService = new SellService(this, moneyService, sellPrices, messages);
        permissionManager = new PermissionManager(dataFolder, getLogger());

        registerFeatures();

        permissionService = new PermissionService(this, featureService, permissionManager, messages);
        permissionService.start();

        getServer().getPluginManager().registerEvents(new FeatureMenuListener(featureService, featureMenu, messages), this);
        getServer().getPluginManager().registerEvents(new SellMenuListener(sellService), this);
        getServer().getPluginManager().registerEvents(new MoneyJoinListener(moneyService), this);

        PluginCommand ueCommand = getCommand("ue");
        if (ueCommand == null) {
            getLogger().severe("The /ue command is missing from plugin.yml.");
        } else {
            AdminCommand adminCommand = new AdminCommand(this, messages);
            ueCommand.setExecutor(adminCommand);
            ueCommand.setTabCompleter(adminCommand);
        }

        ScoreboardConfig scoreboardConfig = ScoreboardConfig.load(dataFolder, getLogger());
        scoreboardService = new ScoreboardService(this, featureService, scoreboardConfig, moneyService);
        scoreboardService.start();

        TablistConfig tablistConfig = TablistConfig.load(dataFolder, getLogger());
        tablistService = new TablistService(this, featureService, tablistConfig, moneyService);
        tablistService.start();

        getLogger().info("Ultimate Economy enabled with " + featureService.getFeatures().size() + " registered feature(s).");
    }

    @Override
    public void onDisable() {
        if (permissionService != null) {
            permissionService.shutdown();
            permissionService = null;
        }
        if (permissionManager != null) {
            permissionManager = null;
        }
        if (moneySaveTask != null) {
            moneySaveTask.cancel();
            moneySaveTask = null;
        }
        if (sellService != null) {
            sellService.shutdown();
            sellService = null;
        }
        if (scoreboardService != null) {
            scoreboardService.shutdown();
            scoreboardService = null;
        }
        if (tablistService != null) {
            tablistService.shutdown();
            tablistService = null;
        }
        if (moneyService != null) {
            moneyService.save();
            moneyService = null;
        }
    }

    /**
     * Registers features that actually exist. Add each new feature here with
     * Feature.builder(...), its name, short description, icon and commands.
     */
    private void registerFeatures() {
        featureService.register(Feature.builder("scoreboard", "Scoreboard",
                        "A live sidebar with money, shards, kills, deaths, playtime and team.",
                        Material.OAK_SIGN)
                .defaultState(FeatureState.ENABLED)
                .build());
        featureService.register(Feature.builder("tablist", "Tablist",
                        "A live player list with a custom header, footer and player names.",
                        Material.PLAYER_HEAD)
                .defaultState(FeatureState.ENABLED)
                .build());
        featureService.register(Feature.builder("permissions", "Permission Manager",
                        "Ranks, presets and per-player permissions in an in-game dialog.",
                        Material.NAME_TAG)
                .defaultState(FeatureState.ENABLED)
                .build());
        featureService.register(Feature.builder("money", "Money",
                        "A currency with /bal, /sell and a live scoreboard balance.",
                        Material.GOLD_INGOT)
                .defaultState(FeatureState.ENABLED)
                .command(new BalanceCommand(moneyService, messages))
                .command(new SellCommand(sellService, messages))
                .build());
    }

    public FeatureService getFeatureService() {
        return featureService;
    }

    public FeatureMenu getFeatureMenu() {
        return featureMenu;
    }

    public PermissionService getPermissionService() {
        return permissionService;
    }
}
