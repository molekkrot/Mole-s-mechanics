package com.example.examplemod;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class ModConfig {
    private static final ModConfigSpec.IntValue PICKAXE_CHARGE_TICKS;
    private static final ModConfigSpec.IntValue AXE_CHARGE_TICKS;
    private static final ModConfigSpec.IntValue SHOVEL_CHARGE_TICKS;
    private static final ModConfigSpec.IntValue SWORD_CHARGE_TICKS;
    private static final ModConfigSpec.IntValue HOE_CHARGE_TICKS;
    private static final ModConfigSpec.DoubleValue PICKAXE_COOLDOWN_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue AXE_COOLDOWN_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue SHOVEL_COOLDOWN_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue SWORD_COOLDOWN_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue HOE_COOLDOWN_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue PICKAXE_BLOCK_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue AXE_BLOCK_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue SHOVEL_BLOCK_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue SWORD_BLOCK_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue HOE_BLOCK_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue PICKAXE_ENTITY_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue AXE_ENTITY_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue SHOVEL_ENTITY_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue SWORD_ENTITY_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue HOE_ENTITY_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue EFFICIENCY_CHARGE_TIME_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue EFFICIENCY_COOLDOWN_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue EFFICIENCY_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue ARROW_MINIMUM_SPEED;
    private static final ModConfigSpec.DoubleValue ARROW_BLOCK_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue ARROW_MAX_BLOCK_DAMAGE;
    private static final ModConfigSpec.DoubleValue ARROW_GLASS_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue ARROW_PENETRATION_SPEED_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue TNT_CRACK_NO_DAMAGE_CHANCE;
    private static final ModConfigSpec.DoubleValue TNT_CRACK_DAMAGE_VARIATION;
    private static final ModConfigSpec.DoubleValue TNT_CRACK_RADIUS_MULTIPLIER;
    public static final ModConfigSpec SERVER_SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("Charge time for each tool type, in ticks (20 ticks = 1 second).").push("chargeTimeTicks");
        PICKAXE_CHARGE_TICKS = builder.defineInRange("pickaxe", 28, 1, 1200);
        AXE_CHARGE_TICKS = builder.defineInRange("axe", 28, 1, 1200);
        SHOVEL_CHARGE_TICKS = builder.defineInRange("shovel", 16, 1, 1200);
        SWORD_CHARGE_TICKS = builder.defineInRange("sword", 15, 1, 1200);
        HOE_CHARGE_TICKS = builder.defineInRange("hoe", 20, 1, 1200);
        builder.pop();

        builder.comment("Multiplier for the charge-scaled cooldown after a strike.")
                .push("cooldownMultiplier");
        PICKAXE_COOLDOWN_MULTIPLIER = builder.defineInRange("pickaxe", 0.6, 0.0, 100.0);
        AXE_COOLDOWN_MULTIPLIER = builder.defineInRange("axe", 0.6, 0.0, 100.0);
        SHOVEL_COOLDOWN_MULTIPLIER = builder.defineInRange("shovel", 0.6, 0.0, 100.0);
        SWORD_COOLDOWN_MULTIPLIER = builder.defineInRange("sword", 0.4, 0.0, 100.0);
        HOE_COOLDOWN_MULTIPLIER = builder.defineInRange("hoe", 0.6, 0.0, 100.0);
        builder.pop();

        builder.comment("Damage multiplier against blocks for each tool type.")
                .push("blockDamageMultiplier");
        PICKAXE_BLOCK_DAMAGE_MULTIPLIER = builder.defineInRange("pickaxe", 0.8, 0.0, 100.0);
        AXE_BLOCK_DAMAGE_MULTIPLIER = builder.defineInRange("axe", 0.8, 0.0, 100.0);
        SHOVEL_BLOCK_DAMAGE_MULTIPLIER = builder.defineInRange("shovel", 0.8, 0.0, 100.0);
        SWORD_BLOCK_DAMAGE_MULTIPLIER = builder.defineInRange("sword", 0.8, 0.0, 100.0);
        HOE_BLOCK_DAMAGE_MULTIPLIER = builder.defineInRange("hoe", 0.8, 0.0, 100.0);
        builder.pop();

        builder.comment("Damage multiplier against entities for each tool type.")
                .push("entityDamageMultiplier");
        PICKAXE_ENTITY_DAMAGE_MULTIPLIER = builder.defineInRange("pickaxe", 1, 0.0, 100.0);
        AXE_ENTITY_DAMAGE_MULTIPLIER = builder.defineInRange("axe", 1.1, 0.0, 100.0);
        SHOVEL_ENTITY_DAMAGE_MULTIPLIER = builder.defineInRange("shovel", 0.8, 0.0, 100.0);
        SWORD_ENTITY_DAMAGE_MULTIPLIER = builder.defineInRange("sword", 1.2, 0.0, 100.0);
        HOE_ENTITY_DAMAGE_MULTIPLIER = builder.defineInRange("hoe", 0.8, 0.0, 100.0);
        builder.pop();

        builder.comment("Per-level multipliers for Efficiency. Each enchantment level applies the multiplier once.")
                .push("efficiencyMultipliers");
        EFFICIENCY_CHARGE_TIME_MULTIPLIER =
                builder.defineInRange("chargeTime", 0.9, 0.1, 1.0);
        EFFICIENCY_COOLDOWN_MULTIPLIER =
                builder.defineInRange("cooldown", 0.9, 0.1, 1.0);
        EFFICIENCY_DAMAGE_MULTIPLIER =
                builder.defineInRange("damage", 1.1, 1.0, 2.0);
        builder.pop();

        builder.comment("Arrow block damage and penetration settings.")
                .push("arrowBlockDamage");
        ARROW_MINIMUM_SPEED = builder.defineInRange("minimumSpeed", 1.5, 0.0, 10.0);
        ARROW_BLOCK_DAMAGE_MULTIPLIER = builder.defineInRange("damageMultiplier", 0.12, 0.0, 10.0);
        ARROW_MAX_BLOCK_DAMAGE = builder.defineInRange("maximumDamage", 0.25, 0.0, 1.0);
        ARROW_GLASS_DAMAGE_MULTIPLIER = builder.defineInRange("glassDamageMultiplier", 1.1, 0.0, 10.0);
        ARROW_PENETRATION_SPEED_MULTIPLIER =
                builder.defineInRange("penetrationSpeedMultiplier", 0.65, 0.0, 1.0);
        builder.pop();

        builder.comment("Randomness and radius of block cracks caused by TNT.")
                .push("tntCracks");
        TNT_CRACK_NO_DAMAGE_CHANCE = builder.defineInRange("noCrackChance", 0.4, 0.0, 1.0);
        TNT_CRACK_DAMAGE_VARIATION = builder.defineInRange("damageVariation", 0.65, 0.0, 1.0);
        TNT_CRACK_RADIUS_MULTIPLIER = builder.defineInRange("radiusMultiplier", 1.5, 0.0, 5.0);
        builder.pop();

        SERVER_SPEC = builder.build();
    }

    private ModConfig() {}

    public static int chargeTimeTicks(ItemStack stack, RegistryAccess registryAccess) {
        int baseTicks = forTool(stack, PICKAXE_CHARGE_TICKS.get(), AXE_CHARGE_TICKS.get(), SHOVEL_CHARGE_TICKS.get(),
                SWORD_CHARGE_TICKS.get(), HOE_CHARGE_TICKS.get());
        int efficiencyLevel = efficiencyLevel(stack, registryAccess);
        double multiplier = Math.pow(EFFICIENCY_CHARGE_TIME_MULTIPLIER.get(), efficiencyLevel);
        return Math.max(1, (int) Math.round(baseTicks * multiplier));
    }

    public static int cooldownTicks(ItemStack stack, float charge, RegistryAccess registryAccess) {
        double multiplier = cooldownMultiplier(stack);
        multiplier *= Math.pow(EFFICIENCY_COOLDOWN_MULTIPLIER.get(), efficiencyLevel(stack, registryAccess));
        int baseCooldown = 6 + Math.round(34.0f * Math.max(0.0f, Math.min(1.0f, charge)));
        return (int) Math.round(baseCooldown * multiplier);
    }

    private static int efficiencyLevel(ItemStack stack, RegistryAccess registryAccess) {
        return EnchantmentHelper.getItemEnchantmentLevel(
                registryAccess.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY),
                stack
        );
    }

    public static double blockDamageMultiplier(ItemStack stack, RegistryAccess registryAccess) {
        double toolMultiplier = forTool(stack, PICKAXE_BLOCK_DAMAGE_MULTIPLIER.get(), AXE_BLOCK_DAMAGE_MULTIPLIER.get(),
                SHOVEL_BLOCK_DAMAGE_MULTIPLIER.get(), SWORD_BLOCK_DAMAGE_MULTIPLIER.get(),
                HOE_BLOCK_DAMAGE_MULTIPLIER.get());
        return toolMultiplier * Math.pow(EFFICIENCY_DAMAGE_MULTIPLIER.get(), efficiencyLevel(stack, registryAccess));
    }

    public static double entityDamageMultiplier(ItemStack stack, RegistryAccess registryAccess) {
        double toolMultiplier = forTool(stack, PICKAXE_ENTITY_DAMAGE_MULTIPLIER.get(),
                AXE_ENTITY_DAMAGE_MULTIPLIER.get(), SHOVEL_ENTITY_DAMAGE_MULTIPLIER.get(),
                SWORD_ENTITY_DAMAGE_MULTIPLIER.get(), HOE_ENTITY_DAMAGE_MULTIPLIER.get());
        return toolMultiplier * Math.pow(EFFICIENCY_DAMAGE_MULTIPLIER.get(), efficiencyLevel(stack, registryAccess));
    }

    public static double arrowMinimumSpeed() {
        return ARROW_MINIMUM_SPEED.get();
    }

    public static double arrowBlockDamageMultiplier() {
        return ARROW_BLOCK_DAMAGE_MULTIPLIER.get();
    }

    public static double arrowMaximumBlockDamage() {
        return ARROW_MAX_BLOCK_DAMAGE.get();
    }

    public static double arrowGlassDamageMultiplier() {
        return ARROW_GLASS_DAMAGE_MULTIPLIER.get();
    }

    public static double arrowPenetrationSpeedMultiplier() {
        return ARROW_PENETRATION_SPEED_MULTIPLIER.get();
    }

    public static double tntCrackNoDamageChance() {
        return TNT_CRACK_NO_DAMAGE_CHANCE.get();
    }

    public static double tntCrackDamageVariation() {
        return TNT_CRACK_DAMAGE_VARIATION.get();
    }

    public static double tntCrackRadiusMultiplier() {
        return TNT_CRACK_RADIUS_MULTIPLIER.get();
    }

    private static double cooldownMultiplier(ItemStack stack) {
        return forTool(stack, PICKAXE_COOLDOWN_MULTIPLIER.get(), AXE_COOLDOWN_MULTIPLIER.get(),
                SHOVEL_COOLDOWN_MULTIPLIER.get(), SWORD_COOLDOWN_MULTIPLIER.get(), HOE_COOLDOWN_MULTIPLIER.get());
    }

    private static int forTool(
            ItemStack stack,
            int pickaxe,
            int axe,
            int shovel,
            int sword,
            int hoe
    ) {
        if (stack.getItem() instanceof PickaxeItem) return pickaxe;
        if (stack.getItem() instanceof AxeItem) return axe;
        if (stack.getItem() instanceof ShovelItem) return shovel;
        if (stack.getItem() instanceof SwordItem) return sword;
        if (stack.getItem() instanceof HoeItem) return hoe;
        return pickaxe;
    }

    private static double forTool(
            ItemStack stack,
            double pickaxe,
            double axe,
            double shovel,
            double sword,
            double hoe
    ) {
        if (stack.getItem() instanceof PickaxeItem) return pickaxe;
        if (stack.getItem() instanceof AxeItem) return axe;
        if (stack.getItem() instanceof ShovelItem) return shovel;
        if (stack.getItem() instanceof SwordItem) return sword;
        if (stack.getItem() instanceof HoeItem) return hoe;
        return pickaxe;
    }
}
