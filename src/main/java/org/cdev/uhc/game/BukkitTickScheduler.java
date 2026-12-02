package org.cdev.uhc.game;

import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Objects;

/**
 * {@link TickScheduler} backed by Bukkit's synchronous repeating scheduler (20 ticks = 1 second).
 */
public final class BukkitTickScheduler implements TickScheduler {

    private static final long TICKS_PER_SECOND = 20L;

    private final Plugin plugin;

    /**
     * Creates a scheduler bound to the given plugin lifecycle.
     *
     * @param plugin the owning Bukkit/Paper plugin
     */
    public BukkitTickScheduler(Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public CancelableTask scheduleRepeatingPerSecond(Runnable tickTask) {
        Objects.requireNonNull(tickTask, "tickTask");
        BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(
            plugin,
            tickTask,
            TICKS_PER_SECOND,
            TICKS_PER_SECOND
        );
        Objects.requireNonNull(task, "scheduled BukkitTask");
        return task::cancel;
    }
}
