package org.cdev.uhc.scoreboard;

import org.cdev.uhc.game.GameState;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KillTrackerTest {

    @Test
    void recordsKillsOnlyDuringActivePlayStates() {
        KillTracker tracker = new KillTracker();
        UUID killer = UUID.randomUUID();
        UUID victim = UUID.randomUUID();

        tracker.recordKill(killer, victim, GameState.WAITING);
        tracker.recordKill(killer, victim, GameState.STARTING);
        tracker.recordKill(killer, victim, GameState.ENDED);
        assertEquals(0, tracker.getKills(killer));

        tracker.recordKill(killer, victim, GameState.GRACE);
        tracker.recordKill(killer, victim, GameState.PVP);
        tracker.recordKill(killer, victim, GameState.SHRINKING);
        assertEquals(3, tracker.getKills(killer));
    }

    @Test
    void ignoresNullAndSelfKillsAndResetsPerMatch() {
        KillTracker tracker = new KillTracker();
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();

        tracker.recordKill(null, bob, GameState.PVP);
        tracker.recordKill(alice, alice, GameState.PVP);
        tracker.recordKill(alice, bob, GameState.PVP);
        tracker.recordKill(bob, alice, GameState.SHRINKING);

        assertEquals(1, tracker.getKills(alice));
        assertEquals(1, tracker.getKills(bob));

        tracker.reset();
        assertEquals(0, tracker.getKills(alice));
        assertEquals(0, tracker.getKills(bob));
    }
}
