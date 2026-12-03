package org.cdev.uhc.game;

import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.cdev.uhc.border.BorderWarning;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatchClockTest {

    @Test
    void singleClockTriggersGraceEndAt30SecondsAndBorderAt45Seconds() {
        FakeScheduler scheduler = new FakeScheduler();
        List<GameState> events = new ArrayList<>();
        GameManager manager = new GameManager(new TimerConfig(30, 45), scheduler, events::add);

        assertTrue(manager.start());
        assertEquals(GameState.STARTING, manager.getState());
        assertTrue(manager.transitionTo(GameState.GRACE));
        assertEquals(1, scheduler.scheduleCount);
        assertEquals(GameState.GRACE, manager.getState());

        scheduler.advanceSeconds(29);
        assertEquals(29, manager.getElapsedSeconds());
        assertEquals(GameState.GRACE, manager.getState());
        assertTrue(events.isEmpty());

        scheduler.advanceSeconds(1);
        assertEquals(30, manager.getElapsedSeconds());
        assertEquals(GameState.PVP, manager.getState());
        assertEquals(List.of(GameState.PVP), events);

        scheduler.advanceSeconds(14);
        assertEquals(44, manager.getElapsedSeconds());
        assertEquals(GameState.PVP, manager.getState());
        assertEquals(List.of(GameState.PVP), events);

        scheduler.advanceSeconds(1);
        assertEquals(45, manager.getElapsedSeconds());
        assertEquals(GameState.SHRINKING, manager.getState());
        assertEquals(List.of(GameState.PVP, GameState.SHRINKING), events);
        assertEquals(1, scheduler.scheduleCount);
    }

    @Test
    void stopCancelsClockAndRestartStartsFreshFromZero() {
        FakeScheduler scheduler = new FakeScheduler();
        List<GameState> events = new ArrayList<>();
        GameManager manager = new GameManager(new TimerConfig(30, 45), scheduler, events::add);

        assertTrue(manager.start());
        assertTrue(manager.transitionTo(GameState.GRACE));
        FakeTask firstTask = scheduler.lastTask;
        scheduler.advanceSeconds(15);
        assertEquals(15, manager.getElapsedSeconds());

        assertTrue(manager.stop());
        assertTrue(firstTask.cancelled);
        assertEquals(1, scheduler.cancelCount);
        assertEquals(GameState.ENDED, manager.getState());

        // Stale ticks after cancellation must not mutate state
        firstTask.runnable.run();
        assertEquals(GameState.ENDED, manager.getState());
        assertTrue(events.isEmpty());

        assertTrue(manager.start());
        assertTrue(manager.transitionTo(GameState.GRACE));
        assertEquals(2, scheduler.scheduleCount);
        assertEquals(0, manager.getElapsedSeconds());
        assertEquals(GameState.GRACE, manager.getState());

        scheduler.advanceSeconds(30);
        assertEquals(GameState.PVP, manager.getState());
        assertEquals(List.of(GameState.PVP), events);
    }

    @Test
    void borderWarningsFireFiveMinutesOneMinuteAndTenSecondsBeforeShrink() {
        FakeScheduler scheduler = new FakeScheduler();
        List<BorderWarning> warnings = new ArrayList<>();
        GameManager manager = new GameManager(
            new TimerConfig(10, 400),
            scheduler,
            state -> {},
            warnings::add
        );

        assertTrue(manager.start());
        assertTrue(manager.transitionTo(GameState.GRACE));

        scheduler.advanceSeconds(99);
        assertEquals(List.of(), warnings);

        scheduler.advanceSeconds(1);
        assertEquals(List.of(BorderWarning.FIVE_MINUTES), warnings);

        scheduler.advanceSeconds(239);
        assertEquals(List.of(BorderWarning.FIVE_MINUTES), warnings);

        scheduler.advanceSeconds(1);
        assertEquals(List.of(BorderWarning.FIVE_MINUTES, BorderWarning.ONE_MINUTE), warnings);

        scheduler.advanceSeconds(49);
        assertEquals(List.of(BorderWarning.FIVE_MINUTES, BorderWarning.ONE_MINUTE), warnings);

        scheduler.advanceSeconds(1);
        assertEquals(
            List.of(
                BorderWarning.FIVE_MINUTES,
                BorderWarning.ONE_MINUTE,
                BorderWarning.TEN_SECONDS
            ),
            warnings
        );

        scheduler.advanceSeconds(10);
        assertEquals(GameState.SHRINKING, manager.getState());
        assertEquals(3, warnings.size());
    }

    @Test
    void manualAdvanceToEndedStopsClock() {
        FakeScheduler scheduler = new FakeScheduler();
        GameManager manager = new GameManager(new TimerConfig(30, 45), scheduler, state -> {});

        assertTrue(manager.start());
        assertTrue(manager.transitionTo(GameState.GRACE));
        FakeTask task = scheduler.lastTask;
        assertFalse(task.cancelled);

        assertTrue(manager.transitionTo(GameState.PVP));
        assertTrue(manager.transitionTo(GameState.SHRINKING));
        assertTrue(manager.advance());
        assertEquals(GameState.ENDED, manager.getState());
        assertTrue(task.cancelled);
    }

    @Test
    void bukkitTickSchedulerSchedulesOneSecondRepeatingTaskAndCancelsIt() {
        AtomicLong capturedDelay = new AtomicLong(-1);
        AtomicLong capturedPeriod = new AtomicLong(-1);
        AtomicReference<Runnable> capturedRunnable = new AtomicReference<>();
        AtomicBoolean taskCancelled = new AtomicBoolean(false);
        AtomicInteger scheduledCalls = new AtomicInteger(0);

        BukkitTask fakeBukkitTask = (BukkitTask) Proxy.newProxyInstance(
            BukkitTask.class.getClassLoader(),
            new Class<?>[]{BukkitTask.class},
            (proxy, method, args) -> {
                if ("cancel".equals(method.getName())) {
                    taskCancelled.set(true);
                    return null;
                }
                if ("isCancelled".equals(method.getName())) {
                    return taskCancelled.get();
                }
                return null;
            }
        );

        BukkitScheduler fakeBukkitScheduler = (BukkitScheduler) Proxy.newProxyInstance(
            BukkitScheduler.class.getClassLoader(),
            new Class<?>[]{BukkitScheduler.class},
            (proxy, method, args) -> {
                if ("runTaskTimer".equals(method.getName()) && args != null && args.length == 4
                    && args[1] instanceof Runnable runnable) {
                    scheduledCalls.incrementAndGet();
                    capturedRunnable.set(runnable);
                    capturedDelay.set((Long) args[2]);
                    capturedPeriod.set((Long) args[3]);
                    return fakeBukkitTask;
                }
                return null;
            }
        );

        Server fakeServer = (Server) Proxy.newProxyInstance(
            Server.class.getClassLoader(),
            new Class<?>[]{Server.class},
            (proxy, method, args) -> "getScheduler".equals(method.getName()) ? fakeBukkitScheduler : null
        );

        Plugin fakePlugin = (Plugin) Proxy.newProxyInstance(
            Plugin.class.getClassLoader(),
            new Class<?>[]{Plugin.class},
            (proxy, method, args) -> "getServer".equals(method.getName()) ? fakeServer : null
        );

        BukkitTickScheduler adapter = new BukkitTickScheduler(fakePlugin);
        AtomicInteger runs = new AtomicInteger(0);
        TickScheduler.CancelableTask handle = adapter.scheduleRepeatingPerSecond(runs::incrementAndGet);

        assertEquals(1, scheduledCalls.get());
        assertEquals(20L, capturedDelay.get());
        assertEquals(20L, capturedPeriod.get());
        assertNotNull(capturedRunnable.get());

        capturedRunnable.get().run();
        assertEquals(1, runs.get());

        assertFalse(taskCancelled.get());
        handle.cancel();
        assertTrue(taskCancelled.get());
    }

    private static final class FakeScheduler implements TickScheduler {
        int scheduleCount;
        int cancelCount;
        FakeTask lastTask;

        @Override
        public CancelableTask scheduleRepeatingPerSecond(Runnable tickTask) {
            scheduleCount++;
            FakeTask task = new FakeTask(tickTask, () -> cancelCount++);
            lastTask = task;
            return task;
        }

        void advanceSeconds(int seconds) {
            for (int i = 0; i < seconds; i++) {
                if (lastTask != null && !lastTask.cancelled) {
                    lastTask.runnable.run();
                }
            }
        }
    }

    private static final class FakeTask implements TickScheduler.CancelableTask {
        final Runnable runnable;
        final Runnable onCancel;
        boolean cancelled;

        FakeTask(Runnable runnable, Runnable onCancel) {
            this.runnable = runnable;
            this.onCancel = onCancel;
        }

        @Override
        public void cancel() {
            if (!cancelled) {
                cancelled = true;
                onCancel.run();
            }
        }
    }
}
