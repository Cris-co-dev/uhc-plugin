package org.cdev.uhc.command;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.cdev.uhc.game.GameManager;
import org.cdev.uhc.spawn.PlayerSpawner;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Handles {@code /uhc start} and {@code /uhc stop} administrative commands.
 */
public final class UhcCommand implements BasicCommand {

    private static final String ADMIN_PERMISSION = "uhc.admin";
    private static final List<String> SUBCOMMANDS = List.of("start", "stop");

    private final GameManager gameManager;
    private final PlayerSpawner playerSpawner;

    private boolean spreadInProgress;

    public UhcCommand(GameManager gameManager, PlayerSpawner playerSpawner) {
        this.gameManager = Objects.requireNonNull(gameManager, "gameManager");
        this.playerSpawner = Objects.requireNonNull(playerSpawner, "playerSpawner");
    }

    @Override
    public void execute(CommandSourceStack commandSourceStack, String[] args) {
        CommandSender sender = commandSourceStack.getSender();
        if (args.length != 1) {
            sender.sendMessage(Component.text("Uso: /uhc <start|stop>", NamedTextColor.RED));
            return;
        }

        String subcommand = args[0].toLowerCase(Locale.ROOT);
        switch (subcommand) {
            case "start" -> handleStart(sender);
            case "stop" -> handleStop(sender);
            default -> sender.sendMessage(Component.text("Uso: /uhc <start|stop>", NamedTextColor.RED));
        }
    }

    @Override
    public Collection<String> suggest(CommandSourceStack commandSourceStack, String[] args) {
        if (args.length == 0) {
            return SUBCOMMANDS;
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return SUBCOMMANDS.stream()
                .filter(option -> option.startsWith(prefix))
                .toList();
        }
        return List.of();
    }

    @Override
    public @Nullable String permission() {
        return ADMIN_PERMISSION;
    }

    private void handleStart(CommandSender sender) {
        if (spreadInProgress) {
            sender.sendMessage(Component.text(
                "Ya se están distribuyendo los jugadores.",
                NamedTextColor.RED
            ));
            return;
        }
        if (gameManager.getState().isActive()) {
            sender.sendMessage(Component.text(
                "Ya hay una partida en curso (estado actual: " + gameManager.getState() + ").",
                NamedTextColor.RED
            ));
            return;
        }

        spreadInProgress = true;
        sender.sendMessage(Component.text("Distribuyendo jugadores...", NamedTextColor.YELLOW));
        playerSpawner.spreadOnlinePlayers(report -> {
            spreadInProgress = false;
            if (report.error() != null) {
                sender.sendMessage(Component.text(
                    "No se pudo iniciar la partida: " + report.error(),
                    NamedTextColor.RED
                ));
                return;
            }
            if (report.requested() > 0 && report.placed() == 0) {
                sender.sendMessage(Component.text(
                    "No se pudo ubicar a ningún jugador; la partida no se inició.",
                    NamedTextColor.RED
                ));
                return;
            }
            if (!gameManager.start()) {
                sender.sendMessage(Component.text(
                    "Ya hay una partida en curso (estado actual: " + gameManager.getState() + ").",
                    NamedTextColor.RED
                ));
                return;
            }
            sender.sendMessage(Component.text(
                "Partida iniciada. Estado actual: " + gameManager.getState(),
                NamedTextColor.GREEN
            ));
            sender.sendMessage(Component.text(
                "Jugadores distribuidos: " + report.placed() + "/" + report.requested(),
                NamedTextColor.GREEN
            ));
            if (report.relaxedSeparation() > 0) {
                sender.sendMessage(Component.text(
                    "Aviso: " + report.relaxedSeparation()
                        + " jugador(es) fueron ubicados sin respetar la separación mínima.",
                    NamedTextColor.GOLD
                ));
            }
            if (!report.failedPlayers().isEmpty()) {
                sender.sendMessage(Component.text(
                    "No se pudo ubicar a: " + String.join(", ", report.failedPlayers()),
                    NamedTextColor.RED
                ));
            }
            if (!report.teleportFailed().isEmpty()) {
                sender.sendMessage(Component.text(
                    "Falló el teletransporte de: " + String.join(", ", report.teleportFailed()),
                    NamedTextColor.RED
                ));
            }
        });
    }

    private void handleStop(CommandSender sender) {
        if (gameManager.stop()) {
            sender.sendMessage(Component.text(
                "Partida detenida. Estado actual: " + gameManager.getState(),
                NamedTextColor.YELLOW
            ));
            return;
        }
        sender.sendMessage(Component.text(
            "No hay ninguna partida en curso (estado actual: " + gameManager.getState() + ").",
            NamedTextColor.RED
        ));
    }
}
