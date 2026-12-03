package org.cdev.uhc.freeze;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrozenPlayerListenerTest {

    @Test
    void blocksPositionChangeButKeepsHeadRotation() {
        TestPlayer player = new TestPlayer();
        PlayerFreezer freezer = new PlayerFreezer();
        freezer.freeze(player.player);
        FrozenPlayerListener listener = new FrozenPlayerListener(freezer);

        Location from = new Location(world(), 0, 64, 0, 0f, 0f);
        Location to = new Location(world(), 5, 64, 2, 90f, 45f);
        PlayerMoveEvent event = new PlayerMoveEvent(player.player, from, to);

        listener.onPlayerMove(event);

        Location result = event.getTo();
        assertEquals(0, result.getX());
        assertEquals(64, result.getY());
        assertEquals(0, result.getZ());
        assertEquals(90f, result.getYaw());
        assertEquals(45f, result.getPitch());
    }

    @Test
    void allowsRotationOnlyWhileFrozen() {
        TestPlayer player = new TestPlayer();
        PlayerFreezer freezer = new PlayerFreezer();
        freezer.freeze(player.player);
        FrozenPlayerListener listener = new FrozenPlayerListener(freezer);

        Location from = new Location(world(), 0, 64, 0, 0f, 0f);
        Location to = new Location(world(), 0, 64, 0, 90f, 45f);
        PlayerMoveEvent event = new PlayerMoveEvent(player.player, from, to);

        listener.onPlayerMove(event);

        assertEquals(90f, event.getTo().getYaw());
        assertEquals(45f, event.getTo().getPitch());
    }

    @Test
    void doesNotLockMovementForNonFrozenPlayers() {
        TestPlayer player = new TestPlayer();
        FrozenPlayerListener listener = new FrozenPlayerListener(new PlayerFreezer());

        Location from = new Location(world(), 0, 64, 0, 0f, 0f);
        Location to = new Location(world(), 5, 64, 2, 0f, 0f);
        PlayerMoveEvent event = new PlayerMoveEvent(player.player, from, to);

        listener.onPlayerMove(event);

        assertEquals(5, event.getTo().getX());
    }

    @Test
    void cancelsBlockBreakForFrozenPlayers() {
        TestPlayer player = new TestPlayer();
        PlayerFreezer freezer = new PlayerFreezer();
        freezer.freeze(player.player);
        FrozenPlayerListener listener = new FrozenPlayerListener(freezer);

        BlockBreakEvent event = new BlockBreakEvent(block(), player.player);

        listener.onBlockBreak(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void cancelsInteractionsForFrozenPlayers() {
        TestPlayer player = new TestPlayer();
        PlayerFreezer freezer = new PlayerFreezer();
        freezer.freeze(player.player);
        FrozenPlayerListener listener = new FrozenPlayerListener(freezer);

        PlayerInteractEvent blockEvent = new PlayerInteractEvent(
            player.player,
            Action.RIGHT_CLICK_BLOCK,
            null,
            block(),
            BlockFace.SELF
        );
        PlayerInteractEntityEvent entityEvent = new PlayerInteractEntityEvent(
            player.player,
            entity()
        );

        listener.onInteract(blockEvent);
        listener.onInteractEntity(entityEvent);

        assertTrue(blockEvent.isCancelled());
        assertTrue(entityEvent.isCancelled());
    }

    @Test
    void cancelsDamageToFrozenPlayers() {
        TestPlayer player = new TestPlayer();
        PlayerFreezer freezer = new PlayerFreezer();
        freezer.freeze(player.player);
        FrozenPlayerListener listener = new FrozenPlayerListener(freezer);

        EntityDamageEvent event = new EntityDamageEvent(
            player.player,
            DamageCause.ENTITY_ATTACK,
            damageSource(),
            4.0
        );

        listener.onDamage(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void allowsDamageToNonFrozenPlayers() {
        TestPlayer player = new TestPlayer();
        FrozenPlayerListener listener = new FrozenPlayerListener(new PlayerFreezer());

        EntityDamageEvent event = new EntityDamageEvent(
            player.player,
            DamageCause.ENTITY_ATTACK,
            damageSource(),
            4.0
        );

        listener.onDamage(event);

        assertFalse(event.isCancelled());
    }

    @Test
    void unfreezesPlayerOnQuit() {
        TestPlayer player = new TestPlayer();
        PlayerFreezer freezer = new PlayerFreezer();
        freezer.freeze(player.player);
        FrozenPlayerListener listener = new FrozenPlayerListener(freezer);

        listener.onQuit(new PlayerQuitEvent(player.player, Component.empty()));

        assertFalse(freezer.isFrozen(player.player));
        assertTrue(player.gravity);
    }

    private static Block block() {
        return (Block) Proxy.newProxyInstance(
            Block.class.getClassLoader(),
            new Class<?>[]{Block.class},
            (proxy, method, args) -> {
                if ("getType".equals(method.getName())) {
                    return Material.AIR;
                }
                return defaultValue(method.getReturnType());
            }
        );
    }

    private static World world() {
        return (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{World.class},
            (proxy, method, args) -> {
                if ("getName".equals(method.getName())) {
                    return "test";
                }
                return defaultValue(method.getReturnType());
            }
        );
    }

    private static Entity entity() {
        UUID id = UUID.randomUUID();
        return (Entity) Proxy.newProxyInstance(
            Entity.class.getClassLoader(),
            new Class<?>[]{Entity.class},
            (proxy, method, args) -> {
                if ("getUniqueId".equals(method.getName())) {
                    return id;
                }
                return defaultValue(method.getReturnType());
            }
        );
    }

    private static DamageSource damageSource() {
        return (DamageSource) Proxy.newProxyInstance(
            DamageSource.class.getClassLoader(),
            new Class<?>[]{DamageSource.class},
            (proxy, method, args) -> defaultValue(method.getReturnType())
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

    private static final class TestPlayer {
        final UUID id = UUID.randomUUID();
        boolean gravity = true;
        boolean invulnerable = false;
        final Player player;

        TestPlayer() {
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
                        case "setVelocity":
                            return null;
                        case "equals":
                            return proxy == args[0];
                        case "hashCode":
                            return System.identityHashCode(proxy);
                        case "toString":
                            return "TestPlayer";
                        case "getWorld":
                            return (World) null;
                        default:
                            return defaultValue(method.getReturnType());
                    }
                }
            );
        }
    }
}
