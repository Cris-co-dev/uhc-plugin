package org.cdev.uhc.scoreboard;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.cdev.uhc.game.GameState;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure formatting helpers for the UHC sidebar scoreboard.
 */
public final class ScoreboardLayout {

    public static final int LINE_COUNT = 6;

    private static final Component TITLE = Component.text("UHC", NamedTextColor.GOLD, TextDecoration.BOLD);

    private ScoreboardLayout() {
    }

    /**
     * Returns the scoreboard sidebar title.
     *
     * @return formatted title component
     */
    public static Component title() {
        return TITLE;
    }

    /**
     * Renders the fixed {@link #LINE_COUNT} sidebar lines from top to bottom.
     *
     * @param snapshot player-specific match snapshot
     * @return ordered list of line components
     */
    public static List<Component> renderLines(ScoreboardSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        return List.of(
            Component.empty(),
            labeledLine("Estado: ", stateValue(snapshot.state())),
            labeledLine("Tiempo: ", Component.text(formatTime(snapshot.elapsedSeconds()), NamedTextColor.WHITE)),
            labeledLine("Vivos: ", Component.text(Math.max(0, snapshot.alivePlayers()), NamedTextColor.GREEN)),
            labeledLine("Kills: ", Component.text(Math.max(0, snapshot.ownKills()), NamedTextColor.RED)),
            labeledLine(
                "Borde: ",
                Component.text(
                    Math.max(0, snapshot.borderSize()) + "x" + Math.max(0, snapshot.borderSize()),
                    NamedTextColor.AQUA
                )
            )
        );
    }

    /**
     * Formats elapsed seconds as {@code MM:SS} or {@code H:MM:SS} when one hour or more.
     *
     * @param elapsedSeconds elapsed match time in seconds
     * @return formatted time string
     */
    public static String formatTime(int elapsedSeconds) {
        int safeSeconds = Math.max(0, elapsedSeconds);
        int hours = safeSeconds / 3600;
        int minutes = (safeSeconds % 3600) / 60;
        int seconds = safeSeconds % 60;
        if (hours > 0) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
    }

    /**
     * Maps a {@link GameState} to its player-facing Spanish label.
     *
     * @param state match state
     * @return readable state label
     */
    public static String formatState(GameState state) {
        Objects.requireNonNull(state, "state");
        return switch (state) {
            case WAITING -> "Esperando";
            case STARTING -> "Iniciando";
            case GRACE -> "Gracia";
            case PVP -> "PvP";
            case SHRINKING -> "PvP (Borde)";
            case ENDED -> "Finalizada";
        };
    }

    private static Component labeledLine(String label, Component value) {
        return Component.text(label, NamedTextColor.GRAY).append(value);
    }

    private static Component stateValue(GameState state) {
        NamedTextColor color = switch (state) {
            case WAITING, ENDED -> NamedTextColor.GRAY;
            case STARTING -> NamedTextColor.YELLOW;
            case GRACE -> NamedTextColor.GREEN;
            case PVP -> NamedTextColor.RED;
            case SHRINKING -> NamedTextColor.GOLD;
        };
        return Component.text(formatState(state), color);
    }
}
