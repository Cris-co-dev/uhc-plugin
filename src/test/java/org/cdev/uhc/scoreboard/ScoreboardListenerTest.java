package org.cdev.uhc.scoreboard;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.cdev.uhc.game.GameState;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoreboardListenerTest {

    @Test
    void joinQuitAndDeathUpdateKillsAndAliveCountInRealTime() {
        Map<Scoreboard, List<FakeScore>> boards = new LinkedHashMap<>();
        ScoreboardManager manager = (ScoreboardManager) Proxy.newProxyInstance(
            ScoreboardManager.class.getClassLoader(),
            new Class<?>[]{ScoreboardManager.class},
            (instance, method, args) -> {
                if ("getNewScoreboard".equals(method.getName())) {
                    List<FakeScore> scoreList = new ArrayList<>();
                    Scoreboard board = createScoreboard(scoreList);
                    boards.put(board, scoreList);
                    return board;
                }
                return null;
            }
        );

        UUID killerId = UUID.randomUUID();
        UUID victimId = UUID.randomUUID();
        AtomicReference<Scoreboard> killerBoard = new AtomicReference<>();
        AtomicReference<Scoreboard> victimBoard = new AtomicReference<>();
        AtomicReference<GameMode> victimMode = new AtomicReference<>(GameMode.SURVIVAL);

        Player killer = createPlayer("Killer", killerId, () -> GameMode.SURVIVAL, null, killerBoard);
        Player victim = createPlayer("Victim", victimId, victimMode::get, () -> killer, victimBoard);

        List<Player> online = new ArrayList<>();
        KillTracker killTracker = new KillTracker();
        AtomicReference<GameState> state = new AtomicReference<>(GameState.PVP);

        UhcScoreboardService service = new UhcScoreboardService(
            () -> manager,
            () -> online,
            state::get,
            () -> 90,
            () -> 2000.0,
            killTracker,
            task -> () -> {},
            ScoreboardListenerTest::dummyCriteria
        );
        ScoreboardListener listener = new ScoreboardListener(service, killTracker, state::get);

        online.add(killer);
        listener.onPlayerJoin(new PlayerJoinEvent(killer, Component.empty()));
        online.add(victim);
        listener.onPlayerJoin(new PlayerJoinEvent(victim, Component.empty()));

        assertTrue(renderedLines(boards.get(killerBoard.get())).contains("Vivos: 2"));
        assertTrue(renderedLines(boards.get(killerBoard.get())).contains("Kills: 0"));

        // Victim dies (e.g. UhcRulesListener already switched victim to SPECTATOR at NORMAL priority)
        victimMode.set(GameMode.SPECTATOR);
        listener.onPlayerDeath(new PlayerDeathEvent(
            victim,
            dummyDamageSource(),
            new ArrayList<>(),
            0,
            Component.empty(),
            false
        ));

        assertEquals(1, killTracker.getKills(killerId));
        List<String> afterDeath = renderedLines(boards.get(killerBoard.get()));
        assertTrue(afterDeath.contains("Vivos: 1"));
        assertTrue(afterDeath.contains("Kills: 1"));

        // Victim quits -> scoreboard removed from map and remaining players still see 1 alive
        listener.onPlayerQuit(new PlayerQuitEvent(
            victim,
            Component.empty(),
            PlayerQuitEvent.QuitReason.DISCONNECTED
        ));
        online.remove(victim);
        assertNull(service.trackedBoardFor(victimId));
        assertTrue(renderedLines(boards.get(killerBoard.get())).contains("Vivos: 1"));
    }

    private static List<String> renderedLines(List<FakeScore> scores) {
        return scores.stream()
            .sorted((a, b) -> Integer.compare(b.value, a.value))
            .map(s -> PlainTextComponentSerializer.plainText().serialize(s.customName))
            .toList();
    }

    private static DamageSource dummyDamageSource() {
        return (DamageSource) Proxy.newProxyInstance(
            DamageSource.class.getClassLoader(),
            new Class<?>[]{DamageSource.class},
            (proxy, method, args) -> method.getReturnType() == float.class
                ? 0.0f
                : (method.getReturnType() == boolean.class ? false : null)
        );
    }

    private static Player createPlayer(
        String name,
        UUID id,
        java.util.function.Supplier<GameMode> mode,
        java.util.function.Supplier<Player> killerSupplier,
        AtomicReference<Scoreboard> boardRef
    ) {
        return (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{Player.class},
            (instance, method, args) -> switch (method.getName()) {
                case "getName" -> name;
                case "getUniqueId" -> id;
                case "getGameMode" -> mode.get();
                case "getKiller" -> killerSupplier != null ? killerSupplier.get() : null;
                case "isOnline" -> true;
                case "getScoreboard" -> boardRef.get();
                case "setScoreboard" -> {
                    boardRef.set((Scoreboard) args[0]);
                    yield null;
                }
                case "hashCode" -> System.identityHashCode(instance);
                case "equals" -> instance == args[0];
                default -> method.getReturnType() == boolean.class ? false
                    : (method.getReturnType() == int.class ? 0 : null);
            }
        );
    }

    private static Criteria dummyCriteria() {
        return (Criteria) Proxy.newProxyInstance(
            Criteria.class.getClassLoader(),
            new Class<?>[]{Criteria.class},
            (instance, method, args) -> switch (method.getName()) {
                case "getName" -> "dummy";
                case "hashCode" -> System.identityHashCode(instance);
                case "equals" -> instance == args[0];
                default -> method.getReturnType() == boolean.class ? false : null;
            }
        );
    }

    private static Scoreboard createScoreboard(List<FakeScore> scores) {
        Map<String, FakeScore> byEntry = new LinkedHashMap<>();
        Objective objective = (Objective) Proxy.newProxyInstance(
            Objective.class.getClassLoader(),
            new Class<?>[]{Objective.class},
            (instance, method, args) -> switch (method.getName()) {
                case "getScore" -> byEntry.computeIfAbsent((String) args[0], entry -> {
                    FakeScore score = new FakeScore();
                    scores.add(score);
                    return score;
                }).proxy;
                case "setDisplaySlot", "numberFormat", "displayName" -> null;
                case "getDisplaySlot" -> DisplaySlot.SIDEBAR;
                case "hashCode" -> System.identityHashCode(instance);
                case "equals" -> instance == args[0];
                default -> null;
            }
        );
        return (Scoreboard) Proxy.newProxyInstance(
            Scoreboard.class.getClassLoader(),
            new Class<?>[]{Scoreboard.class},
            (instance, method, args) -> switch (method.getName()) {
                case "registerNewObjective", "getObjective" -> objective;
                case "hashCode" -> System.identityHashCode(instance);
                case "equals" -> instance == args[0];
                default -> null;
            }
        );
    }

    private static final class FakeScore {
        private int value;
        private Component customName = Component.empty();
        private final Score proxy = (Score) Proxy.newProxyInstance(
            Score.class.getClassLoader(),
            new Class<?>[]{Score.class},
            (instance, method, args) -> switch (method.getName()) {
                case "setScore" -> {
                    value = (int) args[0];
                    yield null;
                }
                case "customName" -> {
                    if (args != null && args.length == 1) {
                        customName = (Component) args[0];
                        yield null;
                    }
                    yield customName;
                }
                default -> null;
            }
        );
    }
}
