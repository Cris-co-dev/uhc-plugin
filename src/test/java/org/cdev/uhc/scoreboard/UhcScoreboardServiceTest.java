package org.cdev.uhc.scoreboard;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.cdev.uhc.game.GameState;
import org.cdev.uhc.game.TickScheduler;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UhcScoreboardServiceTest {

    @Test
    void assignsSeparatePerPlayerBoardsWithLiveOwnKillsAndSharedStats() {
        FakeScoreboardManager manager = new FakeScoreboardManager();
        FakePlayer alice = new FakePlayer("Alice", UUID.randomUUID(), GameMode.SURVIVAL);
        FakePlayer bob = new FakePlayer("Bob", UUID.randomUUID(), GameMode.SURVIVAL);
        FakePlayer spectator = new FakePlayer("Spec", UUID.randomUUID(), GameMode.SPECTATOR);
        List<Player> online = List.of(alice.proxy, bob.proxy, spectator.proxy);

        KillTracker killTracker = new KillTracker();
        killTracker.recordKill(alice.id, UUID.randomUUID(), GameState.PVP);
        killTracker.recordKill(alice.id, UUID.randomUUID(), GameState.PVP);

        AtomicReference<GameState> state = new AtomicReference<>(GameState.GRACE);
        AtomicInteger elapsed = new AtomicInteger(75);
        AtomicInteger borderSize = new AtomicInteger(4000);
        FakeTickScheduler scheduler = new FakeTickScheduler();

        UhcScoreboardService service = new UhcScoreboardService(
            () -> manager.proxy,
            () -> online,
            state::get,
            elapsed::get,
            borderSize::get,
            killTracker,
            scheduler,
            () -> dummyCriteria()
        );

        service.start();

        assertEquals(3, manager.createdBoards.size());
        assertNotSame(alice.board.get(), bob.board.get());
        assertEquals(1, alice.setScoreboardCalls.get());

        List<String> aliceLines = manager.boardFor(alice.board.get()).renderedLines();
        List<String> bobLines = manager.boardFor(bob.board.get()).renderedLines();

        assertTrue(aliceLines.contains("Estado: Gracia"));
        assertTrue(aliceLines.contains("Tiempo: 01:15"));
        assertTrue(aliceLines.contains("Vivos: 2"));
        assertTrue(aliceLines.contains("Kills: 2"));
        assertTrue(aliceLines.contains("Borde: 4000x4000"));

        assertTrue(bobLines.contains("Kills: 0"));
        assertTrue(bobLines.contains("Vivos: 2"));

        // Advance second tick: change time, border, state; verify flicker-free update
        state.set(GameState.SHRINKING);
        elapsed.set(2705);
        borderSize.set(3500);
        scheduler.tick();

        assertEquals(1, alice.setScoreboardCalls.get());
        FakeScoreboard aliceBoard = manager.boardFor(alice.board.get());
        assertEquals(0, aliceBoard.resetScoresCalls);
        assertEquals(0, aliceBoard.objective.unregisterCalls);

        List<String> updatedAlice = aliceBoard.renderedLines();
        assertTrue(updatedAlice.contains("Estado: PvP (Borde)"));
        assertTrue(updatedAlice.contains("Tiempo: 45:05"));
        assertTrue(updatedAlice.contains("Borde: 3500x3500"));
        assertEquals(NumberFormat.blank(), aliceBoard.objective.numberFormat);
        assertEquals(DisplaySlot.SIDEBAR, aliceBoard.objective.displaySlot);
    }

    @Test
    void avoidsRedundantCustomNameUpdatesWhenUnchangedAndStopsCleanly() {
        FakeScoreboardManager manager = new FakeScoreboardManager();
        FakePlayer alice = new FakePlayer("Alice", UUID.randomUUID(), GameMode.SURVIVAL);
        FakePlayer bob = new FakePlayer("Bob", UUID.randomUUID(), GameMode.SURVIVAL);
        List<Player> online = new ArrayList<>(List.of(alice.proxy, bob.proxy));

        KillTracker killTracker = new KillTracker();
        AtomicInteger elapsed = new AtomicInteger(10);
        FakeTickScheduler scheduler = new FakeTickScheduler();

        UhcScoreboardService service = new UhcScoreboardService(
            () -> manager.proxy,
            () -> online,
            () -> GameState.PVP,
            elapsed::get,
            () -> 1500.4,
            killTracker,
            scheduler,
            () -> dummyCriteria()
        );

        service.start();
        FakeScoreboard aliceBoard = manager.boardFor(alice.board.get());
        int initialCustomNameCalls = aliceBoard.totalCustomNameCalls();

        // Tick with identical snapshot -> 0 extra customName updates
        scheduler.tick();
        assertEquals(initialCustomNameCalls, aliceBoard.totalCustomNameCalls());

        // Tick with only elapsed time changed -> only the time line updates
        elapsed.set(11);
        scheduler.tick();
        assertEquals(initialCustomNameCalls + 1, aliceBoard.totalCustomNameCalls());

        // Quitting player is excluded immediately even if still present in Bukkit online list
        service.removePlayer(bob.id);
        assertTrue(aliceBoard.renderedLines().contains("Vivos: 1"));

        service.shutdown();
        assertTrue(scheduler.cancelled.get());
    }

    private static final class FakeTickScheduler implements TickScheduler {
        private Runnable task;
        private final AtomicBoolean cancelled = new AtomicBoolean(false);

        @Override
        public CancelableTask scheduleRepeatingPerSecond(Runnable tickTask) {
            this.task = tickTask;
            return () -> cancelled.set(true);
        }

        void tick() {
            task.run();
        }
    }

    private static final class FakePlayer {
        private final UUID id;
        private final AtomicReference<Scoreboard> board = new AtomicReference<>();
        private final AtomicInteger setScoreboardCalls = new AtomicInteger();
        private final Player proxy;

        FakePlayer(String name, UUID id, GameMode mode) {
            this.id = id;
            this.proxy = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (instance, method, args) -> switch (method.getName()) {
                    case "getName" -> name;
                    case "getUniqueId" -> id;
                    case "getGameMode" -> mode;
                    case "isOnline" -> true;
                    case "getScoreboard" -> board.get();
                    case "setScoreboard" -> {
                        board.set((Scoreboard) args[0]);
                        setScoreboardCalls.incrementAndGet();
                        yield null;
                    }
                    default -> defaultValue(method.getReturnType());
                }
            );
        }
    }

    private static final class FakeScoreboardManager {
        private final Map<Scoreboard, FakeScoreboard> createdBoards = new LinkedHashMap<>();
        private final ScoreboardManager proxy = (ScoreboardManager) Proxy.newProxyInstance(
            ScoreboardManager.class.getClassLoader(),
            new Class<?>[]{ScoreboardManager.class},
            (instance, method, args) -> {
                if ("getNewScoreboard".equals(method.getName())) {
                    FakeScoreboard sb = new FakeScoreboard();
                    createdBoards.put(sb.proxy, sb);
                    return sb.proxy;
                }
                return null;
            }
        );

        FakeScoreboard boardFor(Scoreboard proxy) {
            return createdBoards.get(proxy);
        }
    }

    private static final class FakeScoreboard {
        private FakeObjective objective;
        private int resetScoresCalls;
        private final Scoreboard proxy = (Scoreboard) Proxy.newProxyInstance(
            Scoreboard.class.getClassLoader(),
            new Class<?>[]{Scoreboard.class},
            (instance, method, args) -> switch (method.getName()) {
                case "registerNewObjective" -> {
                    Component title = args.length >= 3 && args[2] instanceof Component c
                        ? c
                        : Component.empty();
                    objective = new FakeObjective(this, (String) args[0], title);
                    yield objective.proxy;
                }
                case "getObjective" -> objective != null ? objective.proxy : null;
                case "resetScores" -> {
                    resetScoresCalls++;
                    yield null;
                }
                case "hashCode" -> System.identityHashCode(instance);
                case "equals" -> instance == args[0];
                default -> defaultValue(method.getReturnType());
            }
        );

        List<String> renderedLines() {
            return objective.scores.values().stream()
                .sorted((a, b) -> Integer.compare(b.value, a.value))
                .map(score -> PlainTextComponentSerializer.plainText().serialize(score.customName))
                .toList();
        }

        int totalCustomNameCalls() {
            return objective.scores.values().stream()
                .mapToInt(score -> score.customNameCalls)
                .sum();
        }
    }

    private static final class FakeObjective {
        private final Map<String, FakeScore> scores = new LinkedHashMap<>();
        private Component displayName;
        private DisplaySlot displaySlot;
        private NumberFormat numberFormat;
        private int unregisterCalls;
        private final Objective proxy;

        FakeObjective(FakeScoreboard board, String name, Component displayName) {
            this.displayName = displayName;
            this.proxy = (Objective) Proxy.newProxyInstance(
                Objective.class.getClassLoader(),
                new Class<?>[]{Objective.class},
                (instance, method, args) -> switch (method.getName()) {
                    case "getName" -> name;
                    case "displayName" -> {
                        if (args != null && args.length == 1) {
                            this.displayName = (Component) args[0];
                            yield null;
                        }
                        yield this.displayName;
                    }
                    case "setDisplaySlot" -> {
                        this.displaySlot = (DisplaySlot) args[0];
                        yield null;
                    }
                    case "getDisplaySlot" -> this.displaySlot;
                    case "numberFormat" -> {
                        if (args != null && args.length == 1) {
                            this.numberFormat = (NumberFormat) args[0];
                            yield null;
                        }
                        yield this.numberFormat;
                    }
                    case "getScore" -> scores.computeIfAbsent((String) args[0], entry -> new FakeScore(entry)).proxy;
                    case "unregister" -> {
                        unregisterCalls++;
                        yield null;
                    }
                    case "getTrackedCriteria" -> dummyCriteria();
                    case "getScoreboard" -> board.proxy;
                    case "hashCode" -> System.identityHashCode(instance);
                    case "equals" -> instance == args[0];
                    default -> defaultValue(method.getReturnType());
                }
            );
        }
    }

    private static final class FakeScore {
        private int value;
        private Component customName = Component.empty();
        private int customNameCalls;
        private final Score proxy;

        FakeScore(String entry) {
            this.proxy = (Score) Proxy.newProxyInstance(
                Score.class.getClassLoader(),
                new Class<?>[]{Score.class},
                (instance, method, args) -> switch (method.getName()) {
                    case "getEntry" -> entry;
                    case "getScore" -> value;
                    case "setScore" -> {
                        value = (int) args[0];
                        yield null;
                    }
                    case "customName" -> {
                        if (args != null && args.length == 1) {
                            customName = (Component) args[0];
                            customNameCalls++;
                            yield null;
                        }
                        yield customName;
                    }
                    default -> defaultValue(method.getReturnType());
                }
            );
        }
    }

    private static Criteria dummyCriteria() {
        return (Criteria) Proxy.newProxyInstance(
            Criteria.class.getClassLoader(),
            new Class<?>[]{Criteria.class},
            (instance, method, args) -> switch (method.getName()) {
                case "getName" -> "dummy";
                case "hashCode" -> System.identityHashCode(instance);
                case "equals" -> instance == args[0];
                default -> defaultValue(method.getReturnType());
            }
        );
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
