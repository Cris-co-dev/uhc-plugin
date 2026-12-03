package org.cdev.uhc.start;

import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.Vector;
import org.cdev.uhc.freeze.PlayerFreezer;
import org.cdev.uhc.game.GameManager;
import org.cdev.uhc.game.GameState;
import org.cdev.uhc.game.TickScheduler;
import org.cdev.uhc.spawn.PlayerSpawner;
import org.cdev.uhc.spawn.SpawnReport;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StartAttemptIsolationTest {

    @Test
    void staleSpreadFromStoppedStartCannotRunTheRestartedMatch() {
        Fixture fixture = new Fixture();
        List<StartEvent> first = new ArrayList<>();
        List<StartEvent> second = new ArrayList<>();

        fixture.starter.start(first::add);
        fixture.starter.stop();
        fixture.starter.start(second::add);
        assertEquals(2, fixture.spawner.done.size());

        fixture.spawner.complete(0, ok());
        assertFalse(fixture.countdown.isRunning(), "stale spread must not start the new countdown");
        assertTrue(second.stream().noneMatch(StartEvent.CountdownStarted.class::isInstance));

        fixture.scheduler.tick();
        fixture.scheduler.tick();
        assertEquals(GameState.STARTING, fixture.manager.getState());
        assertTrue(second.stream().noneMatch(StartEvent.MatchStarted.class::isInstance));

        Player later = new TestPlayer().player;
        fixture.spawner.onPlaced(1).accept(later);
        fixture.spawner.complete(1, ok());
        assertTrue(fixture.countdown.isRunning(), "current spread must start the countdown");
        fixture.scheduler.tick();
        fixture.scheduler.tick();
        assertEquals(GameState.GRACE, fixture.manager.getState());
        assertFalse(fixture.freezer.isFrozen(later));
        assertInstanceOf(StartEvent.MatchStarted.class, second.getLast());
    }

    private static SpawnReport ok() {
        return new SpawnReport(1, 1, 0, List.of(), List.of(), null);
    }

    private static final class Fixture {
        final GameManager manager = new GameManager();
        final PlayerFreezer freezer = new PlayerFreezer();
        final FakeScheduler scheduler = new FakeScheduler();
        final FakeSpawner spawner = new FakeSpawner();
        final StartCountdown countdown = new StartCountdown(2, scheduler, new SilentDisplay());
        final DefaultMatchStarter starter = new DefaultMatchStarter(
            manager,
            spawner,
            freezer,
            countdown
        );
    }

    private static final class FakeSpawner implements PlayerSpawner {
        private final List<Consumer<SpawnReport>> done = new ArrayList<>();
        private final List<Consumer<Player>> placed = new ArrayList<>();

        @Override
        public void spreadOnlinePlayers(Consumer<SpawnReport> whenDone) {
            done.add(whenDone);
        }

        @Override
        public void spreadOnlinePlayers(Consumer<Player> onPlaced, Consumer<SpawnReport> whenDone) {
            done.add(whenDone);
            placed.add(onPlaced);
        }

        void complete(int attempt, SpawnReport report) {
            done.get(attempt).accept(report);
        }

        Consumer<Player> onPlaced(int attempt) {
            return placed.get(attempt);
        }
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

    private static final class SilentDisplay implements CountdownDisplay {
        @Override
        public void showCountdown(int secondsRemaining) {
        }

        @Override
        public void showStart() {
        }
    }

    private static final class TestPlayer {
        final UUID id = UUID.randomUUID();
        boolean gravity = true;
        boolean invulnerable = false;
        final PlayerInventory inventory = (PlayerInventory) Proxy.newProxyInstance(
            PlayerInventory.class.getClassLoader(),
            new Class<?>[]{PlayerInventory.class},
            (proxy, method, args) -> defaultValue(method.getReturnType())
        );
        final Player player = (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{Player.class},
            (proxy, method, args) -> {
                switch (method.getName()) {
                    case "getInventory":
                        return inventory;
                    case "getUniqueId":
                        return id;
                    case "hasGravity":
                        return gravity;
                    case "setGravity":
                        gravity = (Boolean) args[0];
                        return null;
                    case "isInvulnerable":
                        return invulnerable;
                    case "setInvulnerable":
                        invulnerable = (Boolean) args[0];
                        return null;
                    case "setFallDistance":
                    case "setVelocity":
                        return null;
                    case "getVelocity":
                        return new Vector(0, 0, 0);
                    case "equals":
                        return proxy == args[0];
                    case "hashCode":
                        return System.identityHashCode(proxy);
                    case "toString":
                        return "TestPlayer";
                    default:
                        return defaultValue(method.getReturnType());
                }
            });
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == double.class) {
            return 0.0;
        }
        if (type == float.class) {
            return 0.0f;
        }
        return null;
    }
}
