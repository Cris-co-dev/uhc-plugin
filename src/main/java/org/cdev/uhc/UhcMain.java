package org.cdev.uhc;

import org.bukkit.plugin.java.JavaPlugin;
import org.cdev.uhc.command.UhcCommand;
import org.cdev.uhc.rules.UhcRulesListener;
import org.cdev.uhc.game.GameManager;

/**
 * Main plugin entry point for UHC.
 */
public final class UhcMain extends JavaPlugin {

    private static UhcMain instance;

    private GameManager gameManager;

    @Override
    public void onEnable() {
        instance = this;
        this.gameManager = new GameManager();
        UhcRulesListener rulesListener = new UhcRulesListener(
            message -> getServer().broadcast(message)
        );
        rulesListener.applyWorldRules(getServer().getWorlds());
        getServer().getPluginManager().registerEvents(rulesListener, this);
        registerCommand("uhc", "Administra la partida de UHC", new UhcCommand(this.gameManager));
        getLogger().info("¡Plugin activado!");
    }

    @Override
    public void onDisable() {
        instance = null;
        getLogger().info("Plugin desactivado");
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
