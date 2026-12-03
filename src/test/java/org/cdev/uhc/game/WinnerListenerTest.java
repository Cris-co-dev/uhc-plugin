package org.cdev.uhc.game;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WinnerListenerTest {

    @Test
    void announcesTheLastLivingPlayerAndEndsTheMatchAfterADeath() {
        GameManager manager = runningMatch();
        List<Player> onlinePlayers = new ArrayList<>();
        List<Component> broadcasts = new ArrayList<>();
        Player eliminated = player("Alex", GameMode.SURVIVAL);
        Player winner = player("Steve", GameMode.SURVIVAL);
        onlinePlayers.addAll(List.of(eliminated, winner));
        WinnerListener listener = new WinnerListener(manager, () -> onlinePlayers, broadcasts::add, () -> {});

        listener.onPlayerDeath(deathEvent(eliminated));

        assertEquals(GameState.ENDED, manager.getState());
        assertEquals(List.of("🏆 Steve es el ganador de la partida."), plainMessages(broadcasts));
    }

    @Test
    void announcesTheLastLivingPlayerWhenAnotherPlayerLeaves() {
        GameManager manager = runningMatch();
        List<Player> onlinePlayers = new ArrayList<>();
        List<Component> broadcasts = new ArrayList<>();
        Player leaving = player("Alex", GameMode.SURVIVAL);
        Player winner = player("Steve", GameMode.SURVIVAL);
        onlinePlayers.addAll(List.of(leaving, winner));
        WinnerListener listener = new WinnerListener(manager, () -> onlinePlayers, broadcasts::add, () -> {});

        listener.onPlayerQuit(new PlayerQuitEvent(leaving, Component.empty()));

        assertEquals(GameState.ENDED, manager.getState());
        assertEquals(List.of("🏆 Steve es el ganador de la partida."), plainMessages(broadcasts));
    }

    @Test
    void doesNotAnnounceWinnerBeforeMatchOrWhenNoLivingPlayerRemains() {
        GameManager manager = new GameManager();
        List<Player> onlinePlayers = new ArrayList<>();
        List<Component> broadcasts = new ArrayList<>();
        Player player = player("Alex", GameMode.SURVIVAL);
        onlinePlayers.add(player);
        WinnerListener listener = new WinnerListener(manager, () -> onlinePlayers, broadcasts::add, () -> {});

        listener.onPlayerQuit(new PlayerQuitEvent(player, Component.empty()));
        manager.start();
        manager.transitionTo(GameState.GRACE);
        listener.onPlayerQuit(new PlayerQuitEvent(player, Component.empty()));

        assertEquals(GameState.GRACE, manager.getState());
        assertEquals(List.of(), broadcasts);
    }

    private static GameManager runningMatch() {
        GameManager manager = new GameManager();
        manager.start();
        manager.transitionTo(GameState.GRACE);
        return manager;
    }

    private static PlayerDeathEvent deathEvent(Player player) {
        DamageSource damageSource = (DamageSource) Proxy.newProxyInstance(
            DamageSource.class.getClassLoader(),
            new Class<?>[]{DamageSource.class},
            (proxy, method, args) -> method.getReturnType() == boolean.class ? false : null
        );
        return new PlayerDeathEvent(player, damageSource, new ArrayList<>(), 0, Component.empty(), false);
    }

    private static Player player(String name, GameMode gameMode) {
        UUID uuid = UUID.randomUUID();
        AtomicReference<GameMode> mode = new AtomicReference<>(gameMode);
        return (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{Player.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getName" -> name;
                case "getUniqueId" -> uuid;
                case "getGameMode" -> mode.get();
                case "isOnline" -> true;
                default -> method.getReturnType() == boolean.class ? false : null;
            }
        );
    }

    private static List<String> plainMessages(List<Component> broadcasts) {
        return broadcasts.stream()
            .map(PlainTextComponentSerializer.plainText()::serialize)
            .toList();
    }
}
