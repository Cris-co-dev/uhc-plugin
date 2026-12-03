package org.cdev.uhc.rules;

import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.damage.DamageSource;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.projectiles.ProjectileSource;
import org.cdev.uhc.game.GameState;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PvpProtectionListenerTest {

    @Test
    void cancelsPlayerMeleeDamageDuringGrace() {
        PvpProtectionListener listener = listenerFor(GameState.GRACE);
        EntityDamageByEntityEvent event = melee(player("Attacker"), player("Victim"));

        listener.onEntityDamageByEntity(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void cancelsPlayerProjectileDamageDuringGrace() {
        PvpProtectionListener listener = listenerFor(GameState.GRACE);
        EntityDamageByEntityEvent event = new EntityDamageByEntityEvent(
            projectile(player("Archer")),
            player("Victim"),
            DamageCause.PROJECTILE,
            damageSource(),
            4.0
        );

        listener.onEntityDamageByEntity(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void allowsPlayerDamageOncePvpStarted() {
        PvpProtectionListener listener = listenerFor(GameState.PVP);
        EntityDamageByEntityEvent event = melee(player("Attacker"), player("Victim"));

        listener.onEntityDamageByEntity(event);

        assertFalse(event.isCancelled());
    }

    @Test
    void allowsPlayerDamageDuringShrinking() {
        PvpProtectionListener listener = listenerFor(GameState.SHRINKING);
        EntityDamageByEntityEvent event = melee(player("Attacker"), player("Victim"));

        listener.onEntityDamageByEntity(event);

        assertFalse(event.isCancelled());
    }

    @Test
    void ignoresNonPlayerVictimsDuringGrace() {
        PvpProtectionListener listener = listenerFor(GameState.GRACE);
        EntityDamageByEntityEvent event = melee(player("Attacker"), entity(EntityType.PIG));

        listener.onEntityDamageByEntity(event);

        assertFalse(event.isCancelled());
    }

    @Test
    void ignoresNonPlayerAttackersDuringGrace() {
        PvpProtectionListener listener = listenerFor(GameState.GRACE);
        EntityDamageByEntityEvent event = melee(entity(EntityType.ZOMBIE), player("Victim"));

        listener.onEntityDamageByEntity(event);

        assertFalse(event.isCancelled());
    }

    @Test
    void ignoresProjectilesNotFiredByPlayersDuringGrace() {
        PvpProtectionListener listener = listenerFor(GameState.GRACE);
        EntityDamageByEntityEvent event = new EntityDamageByEntityEvent(
            projectile(nonPlayerSource()),
            player("Victim"),
            DamageCause.PROJECTILE,
            damageSource(),
            4.0
        );

        listener.onEntityDamageByEntity(event);

        assertFalse(event.isCancelled());
    }

    @Test
    void allowsSelfDamageDuringGrace() {
        PvpProtectionListener listener = listenerFor(GameState.GRACE);
        Player player = player("Solo");
        EntityDamageByEntityEvent event = melee(player, player);

        listener.onEntityDamageByEntity(event);

        assertFalse(event.isCancelled());
    }

    private static PvpProtectionListener listenerFor(GameState state) {
        AtomicReference<GameState> current = new AtomicReference<>(state);
        return new PvpProtectionListener(current::get);
    }

    private static EntityDamageByEntityEvent melee(Entity damager, Entity victim) {
        return new EntityDamageByEntityEvent(
            damager,
            victim,
            DamageCause.ENTITY_ATTACK,
            damageSource(),
            4.0
        );
    }

    private static DamageSource damageSource() {
        return (DamageSource) Proxy.newProxyInstance(
            DamageSource.class.getClassLoader(),
            new Class<?>[]{DamageSource.class},
            (proxy, method, args) -> defaultValue(method.getReturnType())
        );
    }

    private static Player player(String name) {
        UUID id = UUID.randomUUID();
        return (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{Player.class},
            (proxy, method, args) -> {
                if ("equals".equals(method.getName())) {
                    return proxy == args[0];
                }
                if ("hashCode".equals(method.getName())) {
                    return System.identityHashCode(proxy);
                }
                if ("toString".equals(method.getName())) {
                    return name;
                }
                if ("getName".equals(method.getName())) {
                    return name;
                }
                if ("getUniqueId".equals(method.getName())) {
                    return id;
                }
                if ("getType".equals(method.getName())) {
                    return EntityType.PLAYER;
                }
                return defaultValue(method.getReturnType());
            }
        );
    }

    private static Entity entity(EntityType type) {
        UUID id = UUID.randomUUID();
        return (Entity) Proxy.newProxyInstance(
            Entity.class.getClassLoader(),
            new Class<?>[]{Entity.class},
            (proxy, method, args) -> {
                if ("getType".equals(method.getName())) {
                    return type;
                }
                if ("getUniqueId".equals(method.getName())) {
                    return id;
                }
                return defaultValue(method.getReturnType());
            }
        );
    }

    private static Projectile projectile(ProjectileSource shooter) {
        UUID id = UUID.randomUUID();
        return (Projectile) Proxy.newProxyInstance(
            Projectile.class.getClassLoader(),
            new Class<?>[]{Projectile.class},
            (proxy, method, args) -> {
                if ("getShooter".equals(method.getName())) {
                    return shooter;
                }
                if ("getUniqueId".equals(method.getName())) {
                    return id;
                }
                return defaultValue(method.getReturnType());
            }
        );
    }

    private static ProjectileSource nonPlayerSource() {
        return (ProjectileSource) Proxy.newProxyInstance(
            ProjectileSource.class.getClassLoader(),
            new Class<?>[]{ProjectileSource.class},
            (proxy, method, args) -> defaultValue(method.getReturnType())
        );
    }

    private static Object defaultValue(Class<?> returnType) {
        if (returnType == boolean.class) {
            return false;
        }
        if (returnType == int.class) {
            return 0;
        }
        if (returnType == long.class) {
            return 0L;
        }
        if (returnType == double.class) {
            return 0.0;
        }
        if (returnType == float.class) {
            return 0.0f;
        }
        return null;
    }
}
