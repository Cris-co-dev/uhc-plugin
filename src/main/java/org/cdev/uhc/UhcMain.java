package org.cdev.uhc;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.cdev.uhc.border.BorderConfig;
import org.cdev.uhc.border.BorderController;
import org.cdev.uhc.border.BorderWarning;
import org.cdev.uhc.command.UhcCommand;
import org.cdev.uhc.freeze.FrozenPlayerListener;
import org.cdev.uhc.freeze.PlayerFreezer;
import org.cdev.uhc.game.BukkitTickScheduler;
import org.cdev.uhc.game.GameManager;
import org.cdev.uhc.game.GameState;
import org.cdev.uhc.game.TickScheduler;
import org.cdev.uhc.game.TimerConfig;
import org.cdev.uhc.game.WinnerListener;
import org.cdev.uhc.rules.LocatorBarController;
import org.cdev.uhc.rules.ExtraDropsConfig;
import org.cdev.uhc.rules.ExtraDropsListener;
import org.cdev.uhc.rules.PvpProtectionListener;
import org.cdev.uhc.rules.RulesConfig;
import org.cdev.uhc.rules.UhcRulesListener;
import org.cdev.uhc.scoreboard.KillTracker;
import org.cdev.uhc.scoreboard.ScoreboardListener;
import org.cdev.uhc.scoreboard.UhcScoreboardService;
import org.cdev.uhc.spawn.MatchSpawner;
import org.cdev.uhc.spawn.SpawnConfig;
import org.cdev.uhc.start.BukkitCountdownDisplay;
import org.cdev.uhc.start.DefaultMatchStarter;
import org.cdev.uhc.start.MatchStarter;
import org.cdev.uhc.start.StartConfig;
import org.cdev.uhc.start.StartCountdown;

/**
 * Main plugin entry point for UHC.
 */
public final class UhcMain extends JavaPlugin {

    private static final int MAX_REGENERATION_AMPLIFIER = 255;

    private static UhcMain instance;

    private GameManager gameManager;
    private PlayerFreezer playerFreezer;
    private StartCountdown startCountdown;
    private BorderController borderController;
    private LocatorBarController locatorBarController;
    private KillTracker killTracker;
    private UhcScoreboardService scoreboardService;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        TimerConfig timerConfig = TimerConfig.fromConfig(getConfig());
        StartConfig startConfig = StartConfig.fromConfig(getConfig());
        BorderConfig borderConfig = BorderConfig.fromConfig(getConfig());
        SpawnConfig spawnConfig = SpawnConfig.fromConfig(getConfig());
        RulesConfig rulesConfig = RulesConfig.fromConfig(getConfig());
        ExtraDropsConfig extraDropsConfig = ExtraDropsConfig.fromConfig(getConfig());
        TickScheduler clockScheduler = new BukkitTickScheduler(this);
        this.gameManager = new GameManager(
            timerConfig,
            clockScheduler,
            this::handlePhaseTransition,
            this::handleBorderWarning
        );
        this.playerFreezer = new PlayerFreezer(
            player -> player.addPotionEffect(regenerationEffect(startConfig)),
            player -> player.removePotionEffect(PotionEffectType.REGENERATION)
        );
        UhcRulesListener rulesListener = new UhcRulesListener(
            message -> getServer().broadcast(message)
        );
        rulesListener.applyWorldRules(getServer().getWorlds());
        getServer().getPluginManager().registerEvents(rulesListener, this);
        getServer().getPluginManager().registerEvents(new ExtraDropsListener(extraDropsConfig), this);
        this.locatorBarController = new LocatorBarController(
            rulesConfig,
            this.gameManager::getState,
            () -> getServer().getWorlds()
        );
        this.locatorBarController.syncAll();
        getServer().getPluginManager().registerEvents(this.locatorBarController, this);
        getServer().getPluginManager().registerEvents(
            new PvpProtectionListener(this.gameManager),
            this
        );
        getServer().getPluginManager().registerEvents(
            new FrozenPlayerListener(this.playerFreezer),
            this
        );
        this.startCountdown = new StartCountdown(
            startConfig.countdownSeconds(),
            new BukkitTickScheduler(this),
            new BukkitCountdownDisplay(Bukkit::getOnlinePlayers)
        );
        MatchSpawner matchSpawner = new MatchSpawner(
            this,
            spawnConfig,
            startConfig.teleportTimeoutSeconds()
        );
        BorderController borderController = new BorderController(
            () -> resolveBorder(spawnConfig),
            borderConfig,
            spawnConfig.centerX(),
            spawnConfig.centerZ()
        );
        this.borderController = borderController;
        this.killTracker = new KillTracker();
        this.scoreboardService = new UhcScoreboardService(
            Bukkit::getScoreboardManager,
            Bukkit::getOnlinePlayers,
            this.gameManager::getState,
            this.gameManager::getElapsedSeconds,
            () -> resolveBorderSize(spawnConfig, borderConfig, this.gameManager.getState()),
            this.killTracker,
            new BukkitTickScheduler(this)
        );
        getServer().getPluginManager().registerEvents(
            new WinnerListener(
                this.gameManager,
                Bukkit::getOnlinePlayers,
                message -> getServer().broadcast(message),
                this.scoreboardService::updateAll
            ),
            this
        );
        getServer().getPluginManager().registerEvents(
            new ScoreboardListener(this.scoreboardService, this.killTracker, this.gameManager::getState),
            this
        );
        this.scoreboardService.start();
        MatchStarter matchStarter = new DefaultMatchStarter(
            this.gameManager,
            matchSpawner,
            this.playerFreezer,
            this.startCountdown,
            () -> {
                borderController.applyInitial();
                this.locatorBarController.syncAll();
                this.killTracker.reset();
                this.scoreboardService.updateAll();
            },
            () -> {
                this.locatorBarController.syncAll();
                this.scoreboardService.updateAll();
            }
        );
        registerCommand("uhc", "Administra la partida de UHC", new UhcCommand(this.gameManager, matchStarter));
        getLogger().info("¡Plugin activado!");
    }

    @Override
    public void onDisable() {
        if (this.scoreboardService != null) {
            this.scoreboardService.shutdown();
        }
        if (this.startCountdown != null) {
            this.startCountdown.cancel();
        }
        if (this.playerFreezer != null) {
            this.playerFreezer.unfreezeAll();
        }
        if (this.gameManager != null) {
            this.gameManager.shutdown();
        }
        instance = null;
        getLogger().info("Plugin desactivado");
    }

    /**
     * Builds the regeneration applied while players are frozen for the start.
     * The duration covers the teleport wait plus the countdown so it never
     * outlives the start phase, and it is removed explicitly on unfreeze.
     * The amplifier is the maximum so every player is at full health when the
     * countdown ends.
     */
    private static PotionEffect regenerationEffect(StartConfig startConfig) {
        int seconds = startConfig.teleportTimeoutSeconds() + startConfig.countdownSeconds() + 5;
        return new PotionEffect(
            PotionEffectType.REGENERATION,
            seconds * 20,
            MAX_REGENERATION_AMPLIFIER,
            false,
            false,
            false
        );
    }

    private void handlePhaseTransition(GameState newState) {
        switch (newState) {
            case PVP -> {
                getServer().broadcast(Component.text(
                    "¡El periodo de gracia ha terminado! El PvP está activado.",
                    NamedTextColor.RED
                ));
                getLogger().info("Periodo de gracia finalizado: PvP activado.");
            }
            case SHRINKING -> {
                getServer().broadcast(Component.text(
                    "¡El borde del mundo se está cerrando hacia "
                        + borderController.config().finalSize()
                        + " bloques en "
                        + borderController.config().shrinkSeconds()
                        + " s!",
                    NamedTextColor.GOLD
                ));
                borderController.startShrink();
                getLogger().info("Borde del mundo activado: fase SHRINKING.");
            }
            default -> {
                // No timed announcement for other transitions
            }
        }
        if (this.locatorBarController != null) {
            this.locatorBarController.syncAll();
        }
        if (this.scoreboardService != null) {
            this.scoreboardService.updateAll();
        }
    }

    private void handleBorderWarning(BorderWarning warning) {
        String message = switch (warning) {
            case FIVE_MINUTES -> "¡El borde comenzará a cerrarse en 5 minutos!";
            case ONE_MINUTE -> "¡El borde comenzará a cerrarse en 1 minuto!";
            case TEN_SECONDS -> "¡El borde comenzará a cerrarse en 10 segundos!";
        };
        getServer().broadcast(Component.text(message, NamedTextColor.GOLD));
        getLogger().info("Aviso de borde: " + warning.name());
    }

    private static WorldBorder resolveBorder(SpawnConfig spawnConfig) {
        World world;
        if (spawnConfig.worldName().isEmpty()) {
            world = Bukkit.getWorlds().stream()
                .filter(candidate -> candidate.getEnvironment() == World.Environment.NORMAL)
                .findFirst()
                .orElse(null);
        } else {
            world = Bukkit.getWorld(spawnConfig.worldName());
        }
        return world == null ? null : world.getWorldBorder();
    }

    private static double resolveBorderSize(
        SpawnConfig spawnConfig,
        BorderConfig borderConfig,
        GameState state
    ) {
        WorldBorder border = resolveBorder(spawnConfig);
        if (border == null) {
            return borderConfig.initialSize();
        }
        double size = border.getSize();
        if (state == GameState.WAITING && size > borderConfig.initialSize()) {
            return borderConfig.initialSize();
        }
        return size;
    }

    /**
     * Returns the active plugin instance.
     *
     * @return the enabled {@link UhcMain} instance
     * @throws IllegalStateException if the plugin is not enabled
     */
    public static UhcMain getInstance() {
        if (instance == null) {
            throw new IllegalStateException("UhcMain is not enabled.");
        }
        return instance;
    }

    /**
     * Returns the match state manager for this plugin.
     *
     * @return the {@link GameManager} instance
     */
    public GameManager getGameManager() {
        return gameManager;
    }
}
