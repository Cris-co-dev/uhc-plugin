package org.cdev.uhc.rules;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Applies configured bonus drops while retaining vanilla apple drops and Fortune modifiers.
 */
public final class ExtraDropsListener implements Listener {

    private static final Set<Material> APPLE_LEAVES = EnumSet.of(
        Material.OAK_LEAVES,
        Material.DARK_OAK_LEAVES
    );
    private static final double[] APPLE_DROP_CHANCES_BY_FORTUNE = {
        1.0 / 200,
        1.0 / 180,
        1.0 / 160,
        1.0 / 120
    };
    private static final Set<Material> GOLD_ORES = EnumSet.of(
        Material.GOLD_ORE,
        Material.DEEPSLATE_GOLD_ORE,
        Material.NETHER_GOLD_ORE
    );
    private static final Set<EntityType> LEATHER_MOBS = EnumSet.of(
        EntityType.COW,
        EntityType.HORSE,
        EntityType.LLAMA,
        EntityType.RABBIT
    );

    private final ExtraDropsConfig config;

    public ExtraDropsListener(ExtraDropsConfig config) {
        this.config = Objects.requireNonNull(config, "config");
    }

    @EventHandler(ignoreCancelled = true)
    public void onGoldOreDrop(BlockDropItemEvent event) {
        Material block = event.getBlockState().getType();
        World.Environment environment = event.getBlockState().getWorld().getEnvironment();
        if (!GOLD_ORES.contains(block)
            || (block == Material.NETHER_GOLD_ORE) != (environment == World.Environment.NETHER)
            || config.goldMultiplier() == 1) {
            return;
        }

        for (org.bukkit.entity.Item drop : event.getItems()) {
            ItemStack stack = drop.getItemStack();
            if (stack.getType() == Material.RAW_GOLD || stack.getType() == Material.GOLD_NUGGET) {
                stack.setAmount(stack.getAmount() * config.goldMultiplier());
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onAppleLeavesDrop(BlockDropItemEvent event) {
        if (!APPLE_LEAVES.contains(event.getBlockState().getType())
            || config.appleMultiplier() == 1
            || event.getItems().stream().anyMatch(item ->
                item.getItemStack().getType() == Material.APPLE)) {
            return;
        }

        ItemStack tool = event.getPlayer().getInventory().getItemInMainHand();
        if (tool.getType() == Material.SHEARS || tool.containsEnchantment(Enchantment.SILK_TOUCH)) {
            return;
        }

        int fortuneLevel = Math.min(tool.getEnchantmentLevel(Enchantment.FORTUNE), 3);
        double vanillaChance = APPLE_DROP_CHANCES_BY_FORTUNE[fortuneLevel];
        double additionalChance = additionalAppleChance(vanillaChance, config.appleMultiplier());
        if (ThreadLocalRandom.current().nextDouble() < additionalChance) {
            World world = event.getBlockState().getWorld();
            world.dropItemNaturally(
                event.getBlockState().getLocation(),
                new ItemStack(Material.APPLE)
            );
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        if (config.extraLeather() == 0 || !LEATHER_MOBS.contains(event.getEntityType())) {
            return;
        }

        for (ItemStack drop : event.getDrops()) {
            if (drop.getType() == Material.LEATHER) {
                drop.setAmount(drop.getAmount() + config.extraLeather());
                return;
            }
        }
        event.getDrops().add(new ItemStack(Material.LEATHER, config.extraLeather()));
    }

    static double additionalAppleChance(double vanillaChance, int multiplier) {
        double targetChance = Math.min(1.0, vanillaChance * multiplier);
        return (targetChance - vanillaChance) / (1.0 - vanillaChance);
    }
}
