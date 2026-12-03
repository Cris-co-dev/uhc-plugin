package org.cdev.uhc.rules;

import org.bukkit.World;
import org.bukkit.event.world.WorldLoadEvent;
import org.cdev.uhc.game.GameState;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocatorBarControllerTest {

    @Test
    void keepsLocatorBarDisabledAcrossAllPhasesByDefault() {
        World overworld = createWorld("world");
        World nether = createWorld("world_nether");
        Map<World, Boolean> applied = new LinkedHashMap<>();
        AtomicReference<GameState> state = new AtomicReference<>(GameState.WAITING);

        LocatorBarController controller = new LocatorBarController(
            RulesConfig.defaults(),
            state::get,
            () -> List.of(overworld, nether),
            applied::put
        );

        for (GameState candidate : GameState.values()) {
            state.set(candidate);
            controller.syncAll();
            assertFalse(applied.get(overworld), "Expected disabled in " + candidate);
            assertFalse(applied.get(nether), "Expected disabled in " + candidate);
        }

        state.set(GameState.PVP);
        World end = createWorld("world_the_end");
        controller.onWorldLoad(new WorldLoadEvent(end));
        assertFalse(applied.get(end));
    }

    @Test
    void enablesLocatorBarOnlyDuringPvpAndShrinkingWhenConfigured() {
        World overworld = createWorld("world");
        Map<World, Boolean> applied = new LinkedHashMap<>();
        AtomicReference<GameState> state = new AtomicReference<>(GameState.STARTING);

        LocatorBarController controller = new LocatorBarController(
            new RulesConfig(true),
            state::get,
            () -> List.of(overworld),
            applied::put
        );

        controller.syncAll();
        assertFalse(applied.get(overworld));

        state.set(GameState.GRACE);
        controller.syncAll();
        assertFalse(applied.get(overworld));

        state.set(GameState.PVP);
        controller.syncAll();
        assertTrue(applied.get(overworld));

        World nether = createWorld("world_nether");
        controller.onWorldLoad(new WorldLoadEvent(nether));
        assertTrue(applied.get(nether));

        state.set(GameState.SHRINKING);
        controller.syncAll();
        assertTrue(applied.get(overworld));

        state.set(GameState.ENDED);
        controller.syncAll();
        assertFalse(applied.get(overworld));

        state.set(GameState.PVP);
        controller.disableAll();
        assertEquals(false, applied.get(overworld));
    }

    private static World createWorld(String name) {
        return (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{World.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getName" -> name;
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                default -> method.getReturnType() == boolean.class ? false : null;
            }
        );
    }
}
