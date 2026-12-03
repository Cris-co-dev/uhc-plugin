package org.cdev.uhc.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameManagerTest {

    @Test
    void startsInWaitingState() {
        GameManager manager = new GameManager();

        assertEquals(GameState.WAITING, manager.getState());
        assertFalse(manager.getState().isActive());
    }

    @Test
    void advancesStrictlyInOrderFromWaitingToEnded() {
        GameManager manager = new GameManager();

        assertTrue(manager.advance());
        assertEquals(GameState.STARTING, manager.getState());

        assertTrue(manager.advance());
        assertEquals(GameState.GRACE, manager.getState());

        assertTrue(manager.advance());
        assertEquals(GameState.PVP, manager.getState());

        assertTrue(manager.advance());
        assertEquals(GameState.SHRINKING, manager.getState());

        assertTrue(manager.advance());
        assertEquals(GameState.ENDED, manager.getState());

        assertFalse(manager.advance());
        assertEquals(GameState.ENDED, manager.getState());
    }

    @Test
    void transitionToRejectsOutOfOrderTransitions() {
        GameManager manager = new GameManager();

        assertFalse(manager.transitionTo(GameState.GRACE));
        assertFalse(manager.transitionTo(GameState.PVP));
        assertEquals(GameState.WAITING, manager.getState());

        assertTrue(manager.transitionTo(GameState.STARTING));
        assertFalse(manager.transitionTo(GameState.WAITING));
        assertFalse(manager.transitionTo(GameState.PVP));
        assertEquals(GameState.STARTING, manager.getState());

        assertTrue(manager.transitionTo(GameState.GRACE));
        assertFalse(manager.transitionTo(GameState.STARTING));
        assertEquals(GameState.GRACE, manager.getState());
    }

    @Test
    void startTransitionsFromWaitingToStartingAndRejectsWhenActive() {
        GameManager manager = new GameManager();

        assertTrue(manager.start());
        assertEquals(GameState.STARTING, manager.getState());

        assertFalse(manager.start());
        assertEquals(GameState.STARTING, manager.getState());

        assertTrue(manager.transitionTo(GameState.GRACE));
        assertEquals(GameState.GRACE, manager.getState());
        assertFalse(manager.start());
        assertEquals(GameState.GRACE, manager.getState());
    }

    @Test
    void stopDuringStartingReturnsToWaiting() {
        GameManager manager = new GameManager();

        assertTrue(manager.start());
        assertEquals(GameState.STARTING, manager.getState());

        assertTrue(manager.stop());
        assertEquals(GameState.WAITING, manager.getState());

        assertTrue(manager.start());
        assertEquals(GameState.STARTING, manager.getState());
    }

    @Test
    void stopEndsActiveMatchAndAllowsRestartingWithStart() {
        GameManager manager = new GameManager();

        assertFalse(manager.stop());
        assertEquals(GameState.WAITING, manager.getState());

        assertTrue(manager.start());
        assertTrue(manager.advance());
        assertEquals(GameState.GRACE, manager.getState());
        assertTrue(manager.advance());
        assertEquals(GameState.PVP, manager.getState());

        assertTrue(manager.stop());
        assertEquals(GameState.ENDED, manager.getState());
        assertFalse(manager.stop());

        assertTrue(manager.start());
        assertEquals(GameState.STARTING, manager.getState());
    }
}
