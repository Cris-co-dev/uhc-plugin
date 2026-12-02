package org.cdev.uhc.command;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.cdev.uhc.game.GameManager;
import org.cdev.uhc.game.GameState;
import org.cdev.uhc.spawn.PlayerSpawner;
import org.cdev.uhc.spawn.SpawnReport;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UhcCommandTest {

    @Test
    void startAndStopCommandsControlMatchLifecycle() throws Exception {
        GameManager manager = new GameManager();
        UhcCommand command = new UhcCommand(manager, immediateSpawner(0));
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        command.execute(source, new String[]{"start"});
        assertEquals(GameState.GRACE, manager.getState());
        assertTrue(messages.stream().anyMatch(message -> message.contains("Partida iniciada")));

        command.execute(source, new String[]{"start"});
        assertEquals(GameState.GRACE, manager.getState());
        assertTrue(messages.getLast().toLowerCase().contains("en curso"));

        command.execute(source, new String[]{"stop"});
        assertEquals(GameState.ENDED, manager.getState());
        assertTrue(messages.getLast().contains("ENDED"));

        command.execute(source, new String[]{"stop"});
        assertEquals(GameState.ENDED, manager.getState());
        assertTrue(messages.getLast().toLowerCase().contains("no hay"));

        command.execute(source, new String[]{"start"});
        assertEquals(GameState.GRACE, manager.getState());
    }

    @Test
    void startWaitsForSpawnerBeforeEnteringGrace() {
        GameManager manager = new GameManager();
        AtomicReference<Consumer<SpawnReport>> pending = new AtomicReference<>();
        UhcCommand command = new UhcCommand(manager, pending::set);
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        command.execute(source, new String[]{"start"});
        assertEquals(GameState.WAITING, manager.getState());
        assertTrue(messages.getLast().contains("Distribuyendo"));

        pending.get().accept(new SpawnReport(1, 1, 0, List.of(), List.of(), null));
        assertEquals(GameState.GRACE, manager.getState());
        assertTrue(messages.stream().anyMatch(message -> message.contains("Partida iniciada")));
    }

    @Test
    void startDoesNotBeginMatchWhenSpawningFails() {
        GameManager manager = new GameManager();
        UhcCommand command = new UhcCommand(
            manager,
            callback -> callback.accept(SpawnReport.error(1, "mundo no disponible"))
        );
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        command.execute(source, new String[]{"start"});

        assertEquals(GameState.WAITING, manager.getState());
        assertTrue(messages.getLast().contains("No se pudo iniciar la partida"));
    }

    @Test
    void startDoesNotBeginMatchWhenNoPlayerCouldBePlaced() {
        GameManager manager = new GameManager();
        UhcCommand command = new UhcCommand(
            manager,
            callback -> callback.accept(new SpawnReport(2, 0, 0, List.of("A", "B"), List.of(), null))
        );
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        command.execute(source, new String[]{"start"});

        assertEquals(GameState.WAITING, manager.getState());
        assertTrue(messages.getLast().contains("no se inició"));
    }

    @Test
    void rejectsSecondStartWhileSpreadIsInProgress() {
        GameManager manager = new GameManager();
        AtomicReference<Consumer<SpawnReport>> pending = new AtomicReference<>();
        UhcCommand command = new UhcCommand(manager, pending::set);
        List<String> messages = new ArrayList<>();
        CommandSourceStack source = createSource(messages);

        command.execute(source, new String[]{"start"});
        command.execute(source, new String[]{"start"});

        assertEquals(GameState.WAITING, manager.getState());
        assertTrue(messages.getLast().contains("distribuyendo"));

        pending.get().accept(new SpawnReport(1, 1, 0, List.of(), List.of(), null));
        assertEquals(GameState.GRACE, manager.getState());
    }

    @Test
    void invalidArgumentsSendUsageAndSuggestionsMatchPrefix() throws Exception {
        GameManager manager = new GameManager();
        UhcCommand command = new UhcCommand(manager, immediateSpawner(0));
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
        UhcCommand command = new UhcCommand(new GameManager(), immediateSpawner(0));
        assertEquals("uhc.admin", command.permission());

        CommandSender allowed = createSender(new ArrayList<>(), true);
        CommandSender denied = createSender(new ArrayList<>(), false);

        assertTrue(command.canUse(allowed));
        assertFalse(command.canUse(denied));
    }

    private static PlayerSpawner immediateSpawner(int placed) {
        return callback -> callback.accept(new SpawnReport(placed, placed, 0, List.of(), List.of(), null));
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
