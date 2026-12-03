package org.cdev.uhc.border;

import org.bukkit.WorldBorder;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Applies the initial world border and starts its smooth shrink.
 *
 * <p>The border is resolved on every call so the controller never holds a stale
 * world reference; a missing world makes each operation a no-op.</p>
 */
public final class BorderController {

    private static final long TICKS_PER_SECOND = 20L;

    private final Supplier<WorldBorder> border;
    private final BorderConfig config;
    private final double centerX;
    private final double centerZ;

    /**
     * Creates the controller.
     *
     * @param border  supplier of the world border, or {@code null} when the world is missing
     * @param config  border configuration
     * @param centerX border center X coordinate
     * @param centerZ border center Z coordinate
     */
    public BorderController(
        Supplier<WorldBorder> border,
        BorderConfig config,
        double centerX,
        double centerZ
    ) {
        this.border = Objects.requireNonNull(border, "border");
        this.config = Objects.requireNonNull(config, "config");
        this.centerX = centerX;
        this.centerZ = centerZ;
    }

    /**
     * Centers the border and sets {@code initialSize}.
     *
     * @return {@code true} if a border was available
     */
    public boolean applyInitial() {
        WorldBorder worldBorder = border.get();
        if (worldBorder == null) {
            return false;
        }
        worldBorder.setCenter(centerX, centerZ);
        worldBorder.setSize(config.initialSize());
        return true;
    }

    /**
     * Shrinks the border to {@code finalSize} over {@code shrinkSeconds}.
     *
     * <p>Uses {@link WorldBorder#changeSize(double, long)}, the replacement Paper
     * documents for the deprecated {@code setSize(double, long)} overload; it takes
     * the transition duration in ticks.</p>
     *
     * @return {@code true} if a border was available
     */
    public boolean startShrink() {
        WorldBorder worldBorder = border.get();
        if (worldBorder == null) {
            return false;
        }
        worldBorder.changeSize(config.finalSize(), config.shrinkSeconds() * TICKS_PER_SECOND);
        return true;
    }

    /**
     * Returns the configured border.
     *
     * @return border configuration
     */
    public BorderConfig config() {
        return config;
    }
}
