package org.cdev.uhc.scoreboard;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Maintains a flicker-free per-player sidebar scoreboard updated every second.
 *
 * <p>Each player receives one dedicated {@link Scoreboard} and {@link Objective}
 * with fixed score entries; updates mutate only {@link Score#customName(Component)}
 * for lines whose content actually changed.</p>
 */
public final class UhcScoreboardService {

    private static final String OBJECTIVE_NAME = "uhc_sidebar";
    private static final String ENTRY_PREFIX = "uhc_line_";

    private final Supplier<ScoreboardManager> scoreboardManagerSupplier;
    private final Supplier<? extends Collection<? extends Player>> onlinePlayersSupplier;
    private final Supplier<GameState> stateSupplier;
    private final IntSupplier elapsedSecondsSupplier;
    private final DoubleSupplier borderSizeSupplier;
    private final KillTracker killTracker;
    private final TickScheduler scheduler;
    private final Supplier<Criteria> criteriaSupplier;

    private final Map<UUID, PlayerBoard> playerBoards = new HashMap<>();
    private TickScheduler.CancelableTask activeTask;

    /**
     * Creates the scoreboard service using {@link Criteria#DUMMY}.
     *
     * @param scoreboardManagerSupplier provides the Bukkit scoreboard manager
     * @param onlinePlayersSupplier     provides currently online players
     * @param stateSupplier             provides the current {@link GameState}
     * @param elapsedSecondsSupplier    provides elapsed match seconds
     * @param borderSizeSupplier        provides current world border size in blocks
     * @param killTracker               provides per-player kill counts
     * @param scheduler                 one-second repeating scheduler
     */
    public UhcScoreboardService(
        Supplier<ScoreboardManager> scoreboardManagerSupplier,
        Supplier<? extends Collection<? extends Player>> onlinePlayersSupplier,
        Supplier<GameState> stateSupplier,
        IntSupplier elapsedSecondsSupplier,
        DoubleSupplier borderSizeSupplier,
        KillTracker killTracker,
        TickScheduler scheduler
    ) {
        this(
            scoreboardManagerSupplier,
            onlinePlayersSupplier,
            stateSupplier,
            elapsedSecondsSupplier,
            borderSizeSupplier,
            killTracker,
            scheduler,
            () -> Criteria.DUMMY
        );
    }

    /**
     * Creates the scoreboard service with a custom {@link Criteria} supplier (for testing).
     *
     * @param scoreboardManagerSupplier provides the Bukkit scoreboard manager
     * @param onlinePlayersSupplier     provides currently online players
     * @param stateSupplier             provides the current {@link GameState}
     * @param elapsedSecondsSupplier    provides elapsed match seconds
     * @param borderSizeSupplier        provides current world border size in blocks
     * @param killTracker               provides per-player kill counts
     * @param scheduler                 one-second repeating scheduler
     * @param criteriaSupplier          provides the sidebar objective criteria
     */
    public UhcScoreboardService(
        Supplier<ScoreboardManager> scoreboardManagerSupplier,
        Supplier<? extends Collection<? extends Player>> onlinePlayersSupplier,
        Supplier<GameState> stateSupplier,
        IntSupplier elapsedSecondsSupplier,
        DoubleSupplier borderSizeSupplier,
        KillTracker killTracker,
        TickScheduler scheduler,
        Supplier<Criteria> criteriaSupplier
    ) {
        this.scoreboardManagerSupplier = Objects.requireNonNull(
            scoreboardManagerSupplier,
            "scoreboardManagerSupplier"
        );
        this.onlinePlayersSupplier = Objects.requireNonNull(
            onlinePlayersSupplier,
            "onlinePlayersSupplier"
        );
        this.stateSupplier = Objects.requireNonNull(stateSupplier, "stateSupplier");
        this.elapsedSecondsSupplier = Objects.requireNonNull(
            elapsedSecondsSupplier,
            "elapsedSecondsSupplier"
        );
        this.borderSizeSupplier = Objects.requireNonNull(borderSizeSupplier, "borderSizeSupplier");
        this.killTracker = Objects.requireNonNull(killTracker, "killTracker");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.criteriaSupplier = Objects.requireNonNull(criteriaSupplier, "criteriaSupplier");
    }

    /**
     * Renders initial scoreboards for all online players and starts the per-second updater.
     */
    public void start() {
        stopTask();
        updateAll();
        activeTask = Objects.requireNonNull(
            scheduler.scheduleRepeatingPerSecond(this::updateAll),
            "scheduled scoreboard task"
        );
    }

    /**
     * Refreshes every online player's scoreboard with current match metrics.
     */
    public void updateAll() {
        updateAllExcluding(null);
    }

    /**
     * Ensures {@code player} has a scoreboard initialized and refreshes all online players.
     *
     * @param player joining or active player
     */
    public void ensurePlayer(Player player) {
        Objects.requireNonNull(player, "player");
        ScoreboardManager manager = scoreboardManagerSupplier.get();
        if (manager == null) {
            return;
        }
        getOrCreateBoard(player, manager);
        updateAll();
    }

    /**
     * Removes {@code playerId}'s tracked board and refreshes remaining online players.
     *
     * @param playerId UUID of the quitting player
     */
    public void removePlayer(UUID playerId) {
        if (playerId == null) {
            return;
        }
        playerBoards.remove(playerId);
        updateAllExcluding(playerId);
    }

    /**
     * Stops the repeating task and cleans up all tracked scoreboards.
     */
    public void shutdown() {
        stopTask();
        for (PlayerBoard board : playerBoards.values()) {
            board.objective.unregister();
        }
        playerBoards.clear();
    }

    Scoreboard trackedBoardFor(UUID playerId) {
        PlayerBoard board = playerBoards.get(playerId);
        return board != null ? board.scoreboard : null;
    }

    private void updateAllExcluding(UUID excludedPlayerId) {
        ScoreboardManager manager = scoreboardManagerSupplier.get();
        if (manager == null) {
            return;
        }
        Collection<? extends Player> players = onlinePlayersSupplier.get();
        if (players == null) {
            return;
        }

        GameState state = stateSupplier.get();
        int elapsedSeconds = elapsedSecondsSupplier.getAsInt();
        int borderSize = Math.max(0, (int) Math.round(borderSizeSupplier.getAsDouble()));
        int alivePlayers = countAlivePlayers(players, excludedPlayerId);

        for (Player player : players) {
            if (!player.isOnline() || player.getUniqueId().equals(excludedPlayerId)) {
                continue;
            }
            PlayerBoard board = getOrCreateBoard(player, manager);
            if (player.getScoreboard() != board.scoreboard) {
                player.setScoreboard(board.scoreboard);
            }
            ScoreboardSnapshot snapshot = new ScoreboardSnapshot(
                elapsedSeconds,
                alivePlayers,
                killTracker.getKills(player.getUniqueId()),
                borderSize,
                state
            );
            board.render(ScoreboardLayout.title(), ScoreboardLayout.renderLines(snapshot));
        }
    }

    private PlayerBoard getOrCreateBoard(Player player, ScoreboardManager manager) {
        PlayerBoard existing = playerBoards.get(player.getUniqueId());
        if (existing != null) {
            return existing;
        }
        Scoreboard scoreboard = manager.getNewScoreboard();
        Objective objective = scoreboard.registerNewObjective(
            OBJECTIVE_NAME,
            criteriaSupplier.get(),
            ScoreboardLayout.title()
        );
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.numberFormat(NumberFormat.blank());

        List<Score> scores = new ArrayList<>(ScoreboardLayout.LINE_COUNT);
        for (int index = 0; index < ScoreboardLayout.LINE_COUNT; index++) {
            Score score = objective.getScore(ENTRY_PREFIX + index);
            score.setScore(ScoreboardLayout.LINE_COUNT - index);
            scores.add(score);
        }

        PlayerBoard created = new PlayerBoard(scoreboard, objective, scores);
        playerBoards.put(player.getUniqueId(), created);
        player.setScoreboard(scoreboard);
        return created;
    }

    private void stopTask() {
        if (activeTask != null) {
            TickScheduler.CancelableTask task = activeTask;
            activeTask = null;
            task.cancel();
        }
    }

    private static int countAlivePlayers(
        Collection<? extends Player> players,
        UUID excludedPlayerId
    ) {
        int alive = 0;
        for (Player player : players) {
            if (player.isOnline()
                && !player.getUniqueId().equals(excludedPlayerId)
                && player.getGameMode() == GameMode.SURVIVAL) {
                alive++;
            }
        }
        return alive;
    }

    private static final class PlayerBoard {

        private final Scoreboard scoreboard;
        private final Objective objective;
        private final List<Score> lineScores;
        private final Component[] lastLines = new Component[ScoreboardLayout.LINE_COUNT];
        private Component lastTitle;

        private PlayerBoard(Scoreboard scoreboard, Objective objective, List<Score> lineScores) {
            this.scoreboard = scoreboard;
            this.objective = objective;
            this.lineScores = lineScores;
            this.lastTitle = ScoreboardLayout.title();
        }

        private void render(Component title, List<Component> lines) {
            if (!Objects.equals(lastTitle, title)) {
                objective.displayName(title);
                lastTitle = title;
            }
            for (int index = 0; index < lineScores.size() && index < lines.size(); index++) {
                Component line = lines.get(index);
                if (!Objects.equals(lastLines[index], line)) {
                    lineScores.get(index).customName(line);
                    lastLines[index] = line;
                }
            }
        }
    }
}
