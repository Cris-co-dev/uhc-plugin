package org.cdev.uhc.command;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.cdev.uhc.game.GameManager;
import org.cdev.uhc.game.GameState;
import org.cdev.uhc.spawn.SpawnReport;
import org.cdev.uhc.start.MatchStarter;
import org.cdev.uhc.start.StartEvent;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UhcCommandTest {

    @Test
    void startReportsCountdownAndMatchStart() {
        GameManager manager = new GameManager();
        FakeMatchStarter starter = new FakeMatchStarter(manager);
        UhcCommand command = new UhcCommand(manager, starter);
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        command.execute(source, new String[]{"start"});
        assertEquals(GameState.STARTING, manager.getState());
        assertTrue(messages.getFirst().contains("Distribuyendo"));

        starter.emit(new StartEvent.CountdownStarted(
            new SpawnReport(2, 2, 0, List.of(), List.of(), null),
            10
        ));
        assertTrue(messages.stream().anyMatch(m -> m.contains("Jugadores distribuidos y congelados: 2/2")));
        assertTrue(messages.stream().anyMatch(m -> m.contains("La partida comienza en 10 s.")));

        manager.transitionTo(GameState.GRACE);
        starter.emit(new StartEvent.MatchStarted());
        assertTrue(messages.getLast().contains("ha comenzado"));
        assertEquals(GameState.GRACE, manager.getState());
    }

    @Test
    void startIsRejectedWhileAMatchIsActive() {
        GameManager manager = new GameManager();
        manager.start();
        FakeMatchStarter starter = new FakeMatchStarter(manager);
        UhcCommand command = new UhcCommand(manager, starter);
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        command.execute(source, new String[]{"start"});

        assertEquals(GameState.STARTING, manager.getState());
        assertTrue(messages.getLast().toLowerCase().contains("en curso"));
        assertFalse(starter.called);
    }

    @Test
    void startReportsSpawnWarningsAndTeleportFailures() {
        GameManager manager = new GameManager();
        FakeMatchStarter starter = new FakeMatchStarter(manager);
        UhcCommand command = new UhcCommand(manager, starter);
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        command.execute(source, new String[]{"start"});
        starter.emit(new StartEvent.CountdownStarted(
            new SpawnReport(3, 1, 1, List.of("A"), List.of("B"), null),
            10
        ));

        assertTrue(messages.stream().anyMatch(m -> m.contains("separación mínima")));
        assertTrue(messages.stream().anyMatch(m -> m.contains("No se pudo ubicar a: A")));
        assertTrue(messages.stream().anyMatch(m -> m.contains("Falló el teletransporte de: B")));
    }

    @Test
    void startFailureIsReported() {
        GameManager manager = new GameManager();
        FakeMatchStarter starter = new FakeMatchStarter(manager);
        UhcCommand command = new UhcCommand(manager, starter);
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        command.execute(source, new String[]{"start"});
        starter.emit(new StartEvent.Failed("No se pudo ubicar a ningún jugador; la partida no se inició."));

        assertTrue(messages.getLast().contains("No se pudo iniciar la partida"));
    }

    @Test
    void stopDuringStartingReturnsToWaiting() {
        GameManager manager = new GameManager();
        FakeMatchStarter starter = new FakeMatchStarter(manager);
        UhcCommand command = new UhcCommand(manager, starter);
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        command.execute(source, new String[]{"start"});
        command.execute(source, new String[]{"stop"});

        assertEquals(GameState.WAITING, manager.getState());
        assertTrue(messages.getLast().contains("WAITING"));
    }

    @Test
    void stopDuringActiveMatchEndsIt() {
        GameManager manager = new GameManager();
        FakeMatchStarter starter = new FakeMatchStarter(manager);
        UhcCommand command = new UhcCommand(manager, starter);
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        manager.start();
        manager.transitionTo(GameState.GRACE);
        command.execute(source, new String[]{"stop"});

        assertEquals(GameState.ENDED, manager.getState());
        assertTrue(messages.getLast().contains("ENDED"));
    }

    @Test
    void stopWithoutMatchReportsNoMatch() {
        GameManager manager = new GameManager();
        UhcCommand command = new UhcCommand(manager, new FakeMatchStarter(manager));
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        command.execute(source, new String[]{"stop"});

        assertEquals(GameState.WAITING, manager.getState());
        assertTrue(messages.getLast().toLowerCase().contains("no hay"));
    }

    @Test
    void invalidArgumentsSendUsageAndSuggestionsMatchPrefix() throws Exception {
        GameManager manager = new GameManager();
        UhcCommand command = new UhcCommand(manager, new FakeMatchStarter(manager));
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        command.execute(source, new String[]{});
        assertEquals(GameState.WAITING, manager.getState());
        assertTrue(messages.getLast().contains("/uhc <start|stop>"));

        command.execute(source, new String[]{"unknown"});
        assertEquals(GameState.WAITING, manager.getState());
        assertTrue(messages.getLast().contains("/uhc <start|stop>"));

        Collection<String> all = command.suggest(source, new String[]{});
        assertEquals(List.of("start", "stop"), new ArrayList<>(all));

        Collection<String> filtered = command.suggest(source, new String[]{"st"});
        assertEquals(List.of("start", "stop"), new ArrayList<>(filtered));

        Collection<String> startOnly = command.suggest(source, new String[]{"sta"});
        assertEquals(List.of("start"), new ArrayList<>(startOnly));
    }

    @Test
    void requiresUhcAdminPermission() {
        GameManager manager = new GameManager();
        UhcCommand command = new UhcCommand(manager, new FakeMatchStarter(manager));
        assertEquals("uhc.admin", command.permission());

        CommandSender allowed = createSender(new ArrayList<>(), true);
        CommandSender denied = createSender(new ArrayList<>(), false);

        assertTrue(command.canUse(allowed));
        assertFalse(command.canUse(denied));
    }

    private static final class FakeMatchStarter implements MatchStarter {
        private final GameManager manager;
        private final List<Consumer<StartEvent>> listeners = new ArrayList<>();
        private boolean called;

        FakeMatchStarter(GameManager manager) {
            this.manager = manager;
        }

        @Override
        public void start(Consumer<StartEvent> listener) {
            called = true;
            listeners.add(listener);
            manager.start();
        }

        void emit(StartEvent event) {
            listeners.getLast().accept(event);
        }

        @Override
        public boolean stop() {
            return manager.stop();
        }
    }

    private static CommandSourceStack createSource(List<String> capturedMessages) {
        CommandSender sender = createSender(capturedMessages, true);

        return (CommandSourceStack) Proxy.newProxyInstance(
            CommandSourceStack.class.getClassLoader(),
            new Class<?>[]{CommandSourceStack.class},
            (proxy, method, args) -> {
                if ("getSender".equals(method.getName())) {
                    return sender;
                }
                return null;
            }
        );
    }

    private static CommandSender createSender(List<String> capturedMessages, boolean hasPermission) {
        return (CommandSender) Proxy.newProxyInstance(
            CommandSender.class.getClassLoader(),
            new Class<?>[]{CommandSender.class},
            (proxy, method, args) -> {
                if ("sendMessage".equals(method.getName()) && args != null && args.length >= 1) {
                    if (args[0] instanceof Component component) {
                        capturedMessages.add(PlainTextComponentSerializer.plainText().serialize(component));
                    } else if (args[0] instanceof String text) {
                        capturedMessages.add(text);
                    }
                    return null;
                }
                if ("hasPermission".equals(method.getName())) {
                    return hasPermission;
                }
                if (method.getReturnType() == boolean.class) {
                    return false;
                }
                return null;
            }
        );
    }
}
