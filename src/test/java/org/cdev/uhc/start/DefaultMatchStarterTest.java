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

class DefaultMatchStarterTest {

    @Test
    void appliesTheStartHookBeforeSpreadingAndFreezesEachPlacedPlayer() {
        Fixture fixture = new Fixture();
        List<StartEvent> events = new ArrayList<>();

        fixture.starter.start(events::add);

        assertEquals(GameState.STARTING, fixture.manager.getState());
        assertEquals(List.of("start", "spread"), fixture.log);
        assertTrue(events.isEmpty());

        Player player = new TestPlayer().player;
        fixture.spawner.onPlaced.accept(player);
        assertTrue(fixture.freezer.isFrozen(player));

        fixture.spawner.complete(new SpawnReport(1, 1, 0, List.of(), List.of(), null));

        StartEvent.CountdownStarted started = assertInstanceOf(
            StartEvent.CountdownStarted.class,
            events.getFirst()
        );
        assertEquals(2, started.countdownSeconds());
        assertTrue(fixture.countdown.isRunning());

        fixture.scheduler.tick();
        fixture.scheduler.tick();

        assertEquals(GameState.GRACE, fixture.manager.getState());
        assertFalse(fixture.freezer.isFrozen(player));
        assertInstanceOf(StartEvent.MatchStarted.class, events.getLast());
        assertEquals(List.of("start", "spread"), fixture.log);
    }

    @Test
    void clearsInventoryWhenPlayerIsPlacedAfterTeleport() {
        Fixture fixture = new Fixture();
        TestPlayer participant = new TestPlayer();
        fixture.starter.start(event -> {});

        fixture.spawner.onPlaced.accept(participant.player);

        assertTrue(participant.inventoryCleared);
    }

    @Test
    void stopDuringCountdownReturnsToWaitingAndUnfreezesEveryone() {
        Fixture fixture = new Fixture();
        fixture.starter.start(event -> {});

        Player player = new TestPlayer().player;
        fixture.spawner.onPlaced.accept(player);
        fixture.spawner.complete(new SpawnReport(1, 1, 0, List.of(), List.of(), null));
        assertTrue(fixture.countdown.isRunning());

        assertTrue(fixture.starter.stop());

        assertEquals(GameState.WAITING, fixture.manager.getState());
        assertFalse(fixture.freezer.isFrozen(player));
        assertFalse(fixture.countdown.isRunning());
        assertEquals(List.of("start", "spread"), fixture.log);
    }

    @Test
    void spawnErrorAbortsBackToWaitingAndUnfreezes() {
        Fixture fixture = new Fixture();
        List<StartEvent> events = new ArrayList<>();
        fixture.starter.start(events::add);

        Player player = new TestPlayer().player;
        fixture.spawner.onPlaced.accept(player);
        fixture.spawner.complete(SpawnReport.error(1, "mundo no disponible"));

        assertEquals(GameState.WAITING, fixture.manager.getState());
        assertFalse(fixture.freezer.isFrozen(player));
        assertInstanceOf(StartEvent.Failed.class, events.getFirst());
        assertFalse(fixture.countdown.isRunning());
        assertEquals(List.of("start", "spread"), fixture.log);
    }

    @Test
    void noPlacedPlayersAbortsBackToWaiting() {
        Fixture fixture = new Fixture();
        List<StartEvent> events = new ArrayList<>();
        fixture.starter.start(events::add);

        fixture.spawner.complete(new SpawnReport(2, 0, 0, List.of("A", "B"), List.of(), null));

        assertEquals(GameState.WAITING, fixture.manager.getState());
        StartEvent.Failed failed = assertInstanceOf(StartEvent.Failed.class, events.getFirst());
        assertTrue(failed.reason().contains("no se inició"));
    }

    @Test
    void startWhileMatchIsActiveEmitsAlreadyRunning() {
        Fixture fixture = new Fixture();
        fixture.manager.start();
        List<StartEvent> events = new ArrayList<>();

        fixture.starter.start(events::add);

        assertInstanceOf(StartEvent.AlreadyRunning.class, events.getFirst());
        assertEquals(GameState.STARTING, fixture.manager.getState());
        assertEquals(List.of(), fixture.log);
    }

    @Test
    void latePlacementsAfterStopAreIgnored() {
        Fixture fixture = new Fixture();
        List<StartEvent> events = new ArrayList<>();
        fixture.starter.start(events::add);

        fixture.starter.stop();
        Player late = new TestPlayer().player;
        fixture.spawner.onPlaced.accept(late);
        assertFalse(fixture.freezer.isFrozen(late));

        fixture.spawner.complete(new SpawnReport(1, 1, 0, List.of(), List.of(), null));

        assertEquals(GameState.WAITING, fixture.manager.getState());
        assertFalse(fixture.freezer.isFrozen(late));
        assertFalse(fixture.countdown.isRunning());
        assertTrue(events.isEmpty());
    }

    @Test
    void invokesStopHookOnStopAndAbort() {
        List<String> log = new ArrayList<>();
        GameManager manager = new GameManager();
        PlayerFreezer freezer = new PlayerFreezer();
        FakeScheduler scheduler = new FakeScheduler();
        FakeSpawner spawner = new FakeSpawner(log);
        StartCountdown countdown = new StartCountdown(2, scheduler, new SilentDisplay());
        DefaultMatchStarter starter = new DefaultMatchStarter(
            manager,
            spawner,
            freezer,
            countdown,
            () -> log.add("start"),
            () -> log.add("stop")
        );

        starter.start(event -> {});
        spawner.complete(SpawnReport.error(1, "error"));
        assertEquals(List.of("start", "spread", "stop"), log);

        starter.start(event -> {});
        assertTrue(starter.stop());
        assertEquals(List.of("start", "spread", "stop", "start", "spread", "stop"), log);
    }

    private static final class Fixture {
        final List<String> log = new ArrayList<>();
        final GameManager manager = new GameManager();
        final PlayerFreezer freezer = new PlayerFreezer();
        final FakeScheduler scheduler = new FakeScheduler();
        final FakeSpawner spawner = new FakeSpawner(log);
        final StartCountdown countdown = new StartCountdown(2, scheduler, new SilentDisplay());
        final DefaultMatchStarter starter = new DefaultMatchStarter(
            manager,
            spawner,
            freezer,
            countdown,
            () -> log.add("start")
        );
    }

    private static final class FakeSpawner implements PlayerSpawner {
        private final List<String> log;
        private Consumer<Player> onPlaced;
        private Consumer<SpawnReport> whenDone;

        FakeSpawner(List<String> log) {
            this.log = log;
        }

        @Override
        public void spreadOnlinePlayers(Consumer<SpawnReport> whenDone) {
            this.whenDone = whenDone;
        }

        @Override
        public void spreadOnlinePlayers(Consumer<Player> onPlaced, Consumer<SpawnReport> whenDone) {
            log.add("spread");
            this.onPlaced = onPlaced;
            this.whenDone = whenDone;
        }

        void complete(SpawnReport report) {
            whenDone.accept(report);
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
        boolean inventoryCleared;
        final Player player;

        TestPlayer() {
            PlayerInventory inventory = (PlayerInventory) Proxy.newProxyInstance(
                PlayerInventory.class.getClassLoader(),
                new Class<?>[]{PlayerInventory.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("clear")) {
                        inventoryCleared = true;
                    }
                    return defaultValue(method.getReturnType());
                }
            );
            this.player = (Player) Proxy.newProxyInstance(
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
                }
            );
        }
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
