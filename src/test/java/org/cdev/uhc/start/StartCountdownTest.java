package org.cdev.uhc.start;

import org.cdev.uhc.game.TickScheduler;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StartCountdownTest {

    @Test
    void showsEverySecondAndFinishesAtZero() {
        FakeScheduler scheduler = new FakeScheduler();
        RecordingDisplay display = new RecordingDisplay();
        List<String> finished = new ArrayList<>();
        StartCountdown countdown = new StartCountdown(3, scheduler, display);

        countdown.start(() -> finished.add("done"));

        assertEquals(List.of(3), display.events);
        assertTrue(countdown.isRunning());
        assertEquals(3, countdown.remainingSeconds());

        scheduler.tick();
        assertEquals(List.of(3, 2), display.events);
        scheduler.tick();
        assertEquals(List.of(3, 2, 1), display.events);
        assertTrue(finished.isEmpty());
        assertEquals(1, countdown.remainingSeconds());

        scheduler.tick();

        assertEquals(List.of(3, 2, 1, "start"), display.events);
        assertEquals(List.of("done"), finished);
        assertFalse(countdown.isRunning());
        assertEquals(0, countdown.remainingSeconds());
    }

    @Test
    void cancelStopsWithoutRunningCompletion() {
        FakeScheduler scheduler = new FakeScheduler();
        RecordingDisplay display = new RecordingDisplay();
        List<String> finished = new ArrayList<>();
        StartCountdown countdown = new StartCountdown(5, scheduler, display);
        countdown.start(() -> finished.add("done"));

        countdown.cancel();

        assertFalse(countdown.isRunning());
        assertTrue(finished.isEmpty());
        scheduler.tick();
        assertEquals(List.of(5), display.events);
        assertTrue(finished.isEmpty());
    }

    @Test
    void staleTickAfterCancelDoesNotFinish() {
        FakeScheduler scheduler = new FakeScheduler();
        RecordingDisplay display = new RecordingDisplay();
        List<String> finished = new ArrayList<>();
        StartCountdown countdown = new StartCountdown(1, scheduler, display);
        countdown.start(() -> finished.add("done"));

        countdown.cancel();
        scheduler.runFirstTaskDirectly();

        assertTrue(finished.isEmpty());
        assertEquals(List.of(1), display.events);
    }

    @Test
    void restartingReplacesTheRunningCountdown() {
        FakeScheduler scheduler = new FakeScheduler();
        RecordingDisplay display = new RecordingDisplay();
        List<String> finished = new ArrayList<>();
        StartCountdown countdown = new StartCountdown(2, scheduler, display);

        countdown.start(() -> finished.add("first"));
        scheduler.tick();
        countdown.start(() -> finished.add("second"));

        assertEquals(List.of(2, 1, 2), display.events);
        scheduler.tick();
        scheduler.tick();

        assertEquals(List.of("second"), finished);
    }

    private static final class FakeScheduler implements TickScheduler {
        private final List<FakeTask> tasks = new ArrayList<>();

        @Override
        public CancelableTask scheduleRepeatingPerSecond(Runnable tickTask) {
            FakeTask task = new FakeTask(tickTask);
            tasks.add(task);
            return task;
        }

        void tick() {
            for (FakeTask task : List.copyOf(tasks)) {
                if (!task.cancelled) {
                    task.runnable.run();
                }
            }
        }

        void runFirstTaskDirectly() {
            tasks.getFirst().runnable.run();
        }
    }

    private static final class FakeTask implements TickScheduler.CancelableTask {
        private final Runnable runnable;
        private boolean cancelled;

        FakeTask(Runnable runnable) {
            this.runnable = runnable;
        }

        @Override
        public void cancel() {
            cancelled = true;
        }
    }

    private static final class RecordingDisplay implements CountdownDisplay {
        private final List<Object> events = new ArrayList<>();

        @Override
        public void showCountdown(int secondsRemaining) {
            events.add(secondsRemaining);
        }

        @Override
        public void showStart() {
            events.add("start");
        }
    }
}
