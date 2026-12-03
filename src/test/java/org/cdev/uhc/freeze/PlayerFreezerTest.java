package org.cdev.uhc.freeze;

import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerFreezerTest {

    @Test
    void freezeDisablesGravitySetsInvulnerableAndZeroesMotion() {
        FakePlayer fake = new FakePlayer(true, false);
        PlayerFreezer freezer = new PlayerFreezer();

        assertTrue(freezer.freeze(fake.player));

        assertFalse(fake.gravity);
        assertTrue(fake.invulnerable);
        assertEquals(0.0f, fake.fallDistance);
        assertEquals(new Vector(0, 0, 0), fake.velocity);
        assertTrue(freezer.isFrozen(fake.player));
        assertEquals(1, freezer.frozenCount());
    }

    @Test
    void unfreezeRestoresOriginalState() {
        FakePlayer fake = new FakePlayer(true, false);
        PlayerFreezer freezer = new PlayerFreezer();
        freezer.freeze(fake.player);

        assertTrue(freezer.unfreeze(fake.player));

        assertTrue(fake.gravity);
        assertFalse(fake.invulnerable);
        assertFalse(freezer.isFrozen(fake.player));
    }

    @Test
    void unfreezeRestoresPreviouslyInvulnerablePlayer() {
        FakePlayer fake = new FakePlayer(false, true);
        PlayerFreezer freezer = new PlayerFreezer();
        freezer.freeze(fake.player);
        freezer.unfreeze(fake.player);

        assertFalse(fake.gravity);
        assertTrue(fake.invulnerable);
    }

    @Test
    void unfreezeAllRestoresEveryone() {
        FakePlayer first = new FakePlayer(true, false);
        FakePlayer second = new FakePlayer(true, false);
        PlayerFreezer freezer = new PlayerFreezer();
        freezer.freeze(first.player);
        freezer.freeze(second.player);

        freezer.unfreezeAll();

        assertEquals(0, freezer.frozenCount());
        assertTrue(first.gravity);
        assertTrue(second.gravity);
    }

    @Test
    void freezingTwiceKeepsOriginalSnapshot() {
        FakePlayer fake = new FakePlayer(true, false);
        PlayerFreezer freezer = new PlayerFreezer();
        assertTrue(freezer.freeze(fake.player));
        assertFalse(freezer.freeze(fake.player));

        freezer.unfreeze(fake.player);
        assertTrue(fake.gravity);
    }

    @Test
    void unfreezingUnknownPlayerReturnsFalse() {
        PlayerFreezer freezer = new PlayerFreezer();
        assertFalse(freezer.unfreeze(new FakePlayer(true, false).player));
    }

    @Test
    void lifecycleHooksRunOnFreezeAndUnfreeze() {
        List<String> events = new ArrayList<>();
        PlayerFreezer freezer = new PlayerFreezer(
            player -> events.add("freeze"),
            player -> events.add("unfreeze")
        );
        FakePlayer fake = new FakePlayer(true, false);

        assertTrue(freezer.freeze(fake.player));
        assertFalse(freezer.freeze(fake.player));
        assertEquals(List.of("freeze"), events);

        assertTrue(freezer.unfreeze(fake.player));
        assertEquals(List.of("freeze", "unfreeze"), events);

        assertFalse(freezer.unfreeze(fake.player));
        assertEquals(List.of("freeze", "unfreeze"), events);
    }

    @Test
    void unfreezeAllRunsTheUnfreezeHookForEveryPlayer() {
        List<String> events = new ArrayList<>();
        PlayerFreezer freezer = new PlayerFreezer(
            player -> events.add("freeze"),
            player -> events.add("unfreeze")
        );
        freezer.freeze(new FakePlayer(true, false).player);
        freezer.freeze(new FakePlayer(true, false).player);

        freezer.unfreezeAll();

        assertEquals(List.of("freeze", "freeze", "unfreeze", "unfreeze"), events);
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

    private static final class FakePlayer {
        final UUID id = UUID.randomUUID();
        boolean gravity;
        boolean invulnerable;
        float fallDistance = 5.0f;
        Vector velocity = new Vector(1, 1, 1);
        final Player player;

        FakePlayer(boolean initialGravity, boolean initialInvulnerable) {
            this.gravity = initialGravity;
            this.invulnerable = initialInvulnerable;
            this.player = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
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
                            fallDistance = (Float) args[0];
                            return null;
                        case "setVelocity":
                            velocity = (Vector) args[0];
                            return null;
                        case "equals":
                            return proxy == args[0];
                        case "hashCode":
                            return System.identityHashCode(proxy);
                        case "toString":
                            return "FakePlayer";
                        default:
                            return defaultValue(method.getReturnType());
                    }
                }
            );
        }
    }
}
