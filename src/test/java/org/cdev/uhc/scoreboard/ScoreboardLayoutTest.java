package org.cdev.uhc.scoreboard;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.cdev.uhc.game.GameState;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoreboardLayoutTest {

    @Test
    void formatsElapsedTimeInMinutesAndHours() {
        assertEquals("00:00", ScoreboardLayout.formatTime(0));
        assertEquals("01:05", ScoreboardLayout.formatTime(65));
        assertEquals("59:59", ScoreboardLayout.formatTime(3599));
        assertEquals("1:01:01", ScoreboardLayout.formatTime(3661));
        assertEquals("00:00", ScoreboardLayout.formatTime(-5));
    }

    @Test
    void rendersAllRequiredMetricsAndStates() {
        ScoreboardSnapshot snapshot = new ScoreboardSnapshot(125, 14, 3, 2500, GameState.PVP);

        List<String> lines = ScoreboardLayout.renderLines(snapshot).stream()
            .map(ScoreboardLayoutTest::plain)
            .toList();

        assertEquals(ScoreboardLayout.LINE_COUNT, lines.size());
        assertEquals("UHC", plain(ScoreboardLayout.title()));
        assertTrue(lines.stream().anyMatch(line -> line.contains("Estado: PvP")));
        assertTrue(lines.stream().anyMatch(line -> line.contains("Tiempo: 02:05")));
        assertTrue(lines.stream().anyMatch(line -> line.contains("Vivos: 14")));
        assertTrue(lines.stream().anyMatch(line -> line.contains("Kills: 3")));
        assertTrue(lines.stream().anyMatch(line -> line.contains("Borde: 2500x2500")));
    }

    @Test
    void mapsEveryGameStateToReadableSpanishLabel() {
        assertEquals("Esperando", ScoreboardLayout.formatState(GameState.WAITING));
        assertEquals("Iniciando", ScoreboardLayout.formatState(GameState.STARTING));
        assertEquals("Gracia", ScoreboardLayout.formatState(GameState.GRACE));
        assertEquals("PvP", ScoreboardLayout.formatState(GameState.PVP));
        assertEquals("PvP (Borde)", ScoreboardLayout.formatState(GameState.SHRINKING));
        assertEquals("Finalizada", ScoreboardLayout.formatState(GameState.ENDED));
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
