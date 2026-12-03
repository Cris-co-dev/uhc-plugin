package org.cdev.uhc.start;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.Collection;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * {@link CountdownDisplay} backed by Adventure titles and Bukkit sounds.
 */
public final class BukkitCountdownDisplay implements CountdownDisplay {

    private static final int SOUND_THRESHOLD_SECONDS = 5;
    private static final Title.Times TITLE_TIMES = Title.Times.times(
        Duration.ZERO,
        Duration.ofMillis(1100),
        Duration.ofMillis(200)
    );

    private final Supplier<? extends Collection<? extends Player>> players;

    /**
     * Creates a display that targets the players returned by {@code players} on each call.
     *
     * @param players supplier of the players that should see the countdown
     */
    public BukkitCountdownDisplay(Supplier<? extends Collection<? extends Player>> players) {
        this.players = Objects.requireNonNull(players, "players");
    }

    @Override
    public void showCountdown(int secondsRemaining) {
        Component title = Component.text(secondsRemaining, NamedTextColor.GOLD);
        Component subtitle = Component.text("La partida comienza...", NamedTextColor.YELLOW);
        Title display = Title.title(title, subtitle, TITLE_TIMES);
        boolean playSound = secondsRemaining <= SOUND_THRESHOLD_SECONDS;
        for (Player player : players.get()) {
            player.showTitle(display);
            if (playSound) {
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);
            }
        }
    }

    @Override
    public void showStart() {
        Component title = Component.text("¡Comienza!", NamedTextColor.GREEN);
        Component subtitle = Component.text("El periodo de gracia ha iniciado.", NamedTextColor.YELLOW);
        Title display = Title.title(title, subtitle, TITLE_TIMES);
        for (Player player : players.get()) {
            player.showTitle(display);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        }
    }
}
