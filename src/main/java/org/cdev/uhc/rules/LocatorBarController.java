package org.cdev.uhc.rules;

import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;
import org.cdev.uhc.game.GameState;

import java.util.Collection;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Synchronizes the {@link GameRules#LOCATOR_BAR} gamerule across worlds according
 * to {@link RulesConfig} and the current {@link GameState}.
 */
public final class LocatorBarController implements Listener {

    private final RulesConfig config;
    private final Supplier<GameState> stateSupplier;
    private final Supplier<? extends Collection<? extends World>> worldsSupplier;
    private final BiConsumer<World, Boolean> locatorBarSetter;

    /**
     * Creates a controller bound to Bukkit's {@link GameRules#LOCATOR_BAR} gamerule.
     *
     * @param config         validated rules configuration
     * @param stateSupplier  provides the current {@link GameState}
     * @param worldsSupplier provides currently loaded worlds
     */
    public LocatorBarController(
        RulesConfig config,
        Supplier<GameState> stateSupplier,
        Supplier<? extends Collection<? extends World>> worldsSupplier
    ) {
        this(
            config,
            stateSupplier,
            worldsSupplier,
            (world, enabled) -> world.setGameRule(GameRules.LOCATOR_BAR, enabled)
        );
    }

    /**
     * Creates a controller with a custom gamerule setter (for testing).
     *
     * @param config           validated rules configuration
     * @param stateSupplier    provides the current {@link GameState}
     * @param worldsSupplier   provides currently loaded worlds
     * @param locatorBarSetter applies the gamerule value to a world
     */
    public LocatorBarController(
        RulesConfig config,
        Supplier<GameState> stateSupplier,
        Supplier<? extends Collection<? extends World>> worldsSupplier,
        BiConsumer<World, Boolean> locatorBarSetter
    ) {
        this.config = Objects.requireNonNull(config, "config");
        this.stateSupplier = Objects.requireNonNull(stateSupplier, "stateSupplier");
        this.worldsSupplier = Objects.requireNonNull(worldsSupplier, "worldsSupplier");
        this.locatorBarSetter = Objects.requireNonNull(locatorBarSetter, "locatorBarSetter");
    }

    /**
     * Returns whether the locator bar should be enabled during {@code state}.
     *
     * @param state current match state
     * @return {@code true} only when configured for PvP and the match is in {@link GameState#PVP} or {@link GameState#SHRINKING}
     */
    public boolean isEnabledForState(GameState state) {
        return config.locatorBarInPvp() && (state == GameState.PVP || state == GameState.SHRINKING);
    }

    /**
     * Applies the expected locator bar setting for the current match state to every loaded world.
     */
    public void syncAll() {
        boolean enabled = isEnabledForState(stateSupplier.get());
        for (World world : worldsSupplier.get()) {
            locatorBarSetter.accept(world, enabled);
        }
    }

    /**
     * Explicitly disables the locator bar across all loaded worlds.
     */
    public void disableAll() {
        for (World world : worldsSupplier.get()) {
            locatorBarSetter.accept(world, false);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        locatorBarSetter.accept(event.getWorld(), isEnabledForState(stateSupplier.get()));
    }
}
