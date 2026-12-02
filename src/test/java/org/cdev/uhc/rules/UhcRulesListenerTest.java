package org.cdev.uhc.rules;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class UhcRulesListenerTest {

    @Test
    void disablesNaturalRegenerationOnLoadedAndNewlyLoadedWorlds() {
        List<Boolean> configuredValues = new ArrayList<>();
        UhcRulesListener listener = new UhcRulesListener(
            ignored -> {},
            (world, enabled) -> configuredValues.add(enabled)
        );

        World overworld = createWorld(new HashMap<>());
        World nether = createWorld(new HashMap<>());

        listener.applyWorldRules(List.of(overworld));
        listener.onWorldLoad(new WorldLoadEvent(nether));
        assertEquals(List.of(false, false), configuredValues);
    }

    @Test
    void blocksEatingAndWaitingRegenButAllowsApplesAndPotionsForPlayers() {
        UhcRulesListener listener = new UhcRulesListener(ignored -> {});
        Player player = createPlayer("Steve", UUID.randomUUID(), new AtomicReference<>(GameMode.SURVIVAL));

        for (RegainReason reason : RegainReason.values()) {
            EntityRegainHealthEvent event = new EntityRegainHealthEvent(player, 2.0, reason);
            listener.onEntityRegainHealth(event);
            boolean expectedAllowed = reason == RegainReason.MAGIC || reason == RegainReason.MAGIC_REGEN;
            assertEquals(!expectedAllowed, event.isCancelled(), "Unexpected cancellation for " + reason);
        }

        Entity nonPlayer = (Entity) Proxy.newProxyInstance(
            Entity.class.getClassLoader(),
            new Class<?>[]{Entity.class},
            (proxy, method, args) -> method.getReturnType() == boolean.class ? false : null
        );
        EntityRegainHealthEvent mobEvent = new EntityRegainHealthEvent(nonPlayer, 2.0, RegainReason.REGEN);
        listener.onEntityRegainHealth(mobEvent);
        assertFalse(mobEvent.isCancelled());
    }

    @Test
    void announcesDeathAndSetsSpectatorOnDeathAndRespawn() {
        List<Component> broadcasts = new ArrayList<>();
        UhcRulesListener listener = new UhcRulesListener(
            broadcasts::add
        );

        AtomicReference<GameMode> mode = new AtomicReference<>(GameMode.SURVIVAL);
        Player player = createPlayer("Steve", UUID.randomUUID(), mode);
        DamageSource damageSource = (DamageSource) Proxy.newProxyInstance(
            DamageSource.class.getClassLoader(),
            new Class<?>[]{DamageSource.class},
            (proxy, method, args) -> {
                if (method.getReturnType() == boolean.class) {
                    return false;
                }
                if (method.getReturnType() == float.class) {
                    return 0.0f;
                }
                return null;
            }
        );

        PlayerDeathEvent deathEvent = new PlayerDeathEvent(
            player,
            damageSource,
            new ArrayList<>(),
            0,
            Component.text("Steve fell from a high place"),
            false
        );

        listener.onPlayerDeath(deathEvent);

        assertEquals(GameMode.SPECTATOR, mode.get());
        assertNull(deathEvent.deathMessage());
        assertEquals(1, broadcasts.size());
        assertEquals("☠ Steve ha muerto.", plainText(broadcasts.getLast()));
        assertEquals(NamedTextColor.RED, broadcasts.getLast().color());

        // Simulate switching back externally before testing respawn tracking, then verify respawn sets SPECTATOR once
        mode.set(GameMode.SURVIVAL);
        Location respawnLoc = new Location(null, 0, 64, 0);
        listener.onPlayerRespawn(new PlayerRespawnEvent(player, respawnLoc, false));
        assertEquals(GameMode.SPECTATOR, mode.get());

        // Subsequent respawn without a new death must not overwrite game mode
        mode.set(GameMode.SURVIVAL);
        listener.onPlayerRespawn(new PlayerRespawnEvent(player, respawnLoc, false));
        assertEquals(GameMode.SURVIVAL, mode.get());
    }

    @Test
    void announcesFallbackMessageWhenDeathMessageIsNullAndClearsPendingOnQuit() {
        List<Component> broadcasts = new ArrayList<>();
        UhcRulesListener listener = new UhcRulesListener(
            broadcasts::add
        );

        AtomicReference<GameMode> mode = new AtomicReference<>(GameMode.SURVIVAL);
        Player player = createPlayer("Alex", UUID.randomUUID(), mode);
        DamageSource damageSource = (DamageSource) Proxy.newProxyInstance(
            DamageSource.class.getClassLoader(),
            new Class<?>[]{DamageSource.class},
            (proxy, method, args) -> method.getReturnType() == float.class ? 0.0f : (method.getReturnType() == boolean.class ? false : null)
        );

        PlayerDeathEvent deathEvent = new PlayerDeathEvent(
            player,
            damageSource,
            new ArrayList<>(),
            0,
            (Component) null,
            false
        );

        listener.onPlayerDeath(deathEvent);
        assertEquals(GameMode.SPECTATOR, mode.get());
        assertEquals(1, broadcasts.size());
        assertEquals("☠ Alex ha muerto.", plainText(broadcasts.getLast()));
        assertEquals(NamedTextColor.RED, broadcasts.getLast().color());

        listener.onPlayerQuit(new PlayerQuitEvent(player, Component.empty()));
        mode.set(GameMode.SURVIVAL);
        listener.onPlayerRespawn(new PlayerRespawnEvent(player, new Location(null, 0, 64, 0), false));
        assertEquals(GameMode.SURVIVAL, mode.get());
    }

    private static World createWorld(Map<GameRule<?>, Object> rules) {
        return (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{World.class},
            (proxy, method, args) -> {
                if ("setGameRule".equals(method.getName()) && args != null && args.length == 2
                    && args[0] instanceof GameRule<?> rule) {
                    rules.put(rule, args[1]);
                    return true;
                }
                if ("getGameRuleValue".equals(method.getName()) && args != null && args.length == 1
                    && args[0] instanceof GameRule<?> rule) {
                    return rules.get(rule);
                }
                if (method.getReturnType() == boolean.class) {
                    return false;
                }
                return null;
            }
        );
    }

    private static Player createPlayer(String name, UUID uuid, AtomicReference<GameMode> mode) {
        return (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{Player.class},
            (proxy, method, args) -> {
                if ("getName".equals(method.getName())) {
                    return name;
                }
                if ("getUniqueId".equals(method.getName())) {
                    return uuid;
                }
                if ("setGameMode".equals(method.getName()) && args != null && args.length == 1
                    && args[0] instanceof GameMode newMode) {
                    mode.set(newMode);
                    return null;
                }
                if ("getGameMode".equals(method.getName())) {
                    return mode.get();
                }
                if (method.getReturnType() == boolean.class) {
                    return false;
                }
                if (method.getReturnType() == int.class) {
                    return 0;
                }
                if (method.getReturnType() == double.class) {
                    return 0.0;
                }
                return null;
            }
        );
    }

    private static String plainText(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
