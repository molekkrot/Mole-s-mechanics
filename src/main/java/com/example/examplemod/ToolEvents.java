package com.example.examplemod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = ExampleMod.MODID)
public class ToolEvents {
    private static long damageResetTicks = 180L * 20L;
    private static final long CRACK_REFRESH_TICKS = 100L;
    private static final long CHARGE_LATENCY_GRACE_TICKS = 1L;
    private static final long CHARGE_PARTICLE_INTERVAL_TICKS = 40L;
    private static final float STRONG_CHARGE_THRESHOLD = 0.72f;
    private static final Map<UUID, Long> CHARGE_STARTS = new HashMap<>();
    private static final Set<UUID> CHARGE_PARTICLES_SENT = new HashSet<>();
    private static final Map<UUID, Long> NEXT_CHARGE_PARTICLE_TICKS = new HashMap<>();
    private static final Map<BlockKey, BlockDamage> BLOCK_DAMAGE = new HashMap<>();
    private static final ThreadLocal<SweepAttack> ACTIVE_SWEEP_ATTACK = new ThreadLocal<>();
    private static int nextCrackBreakerId = -1;

    private record BlockKey(ServerLevel level, BlockPos pos) {}

    private record SweepAttack(ServerPlayer attacker, net.minecraft.world.entity.Entity primaryTarget) {}

    private record BlockDamage(
            ServerLevel level,
            int breakerId,
            BlockPos pos,
            BlockState state,
            float progress,
            long lastHitTick,
            long lastRefreshTick
    ) {}

    public static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof DiggerItem || stack.getItem() instanceof SwordItem;
    }

    public static boolean isInstantBreakBlock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && state.getDestroySpeed(level, pos) == 0.0f;
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (player.isCreative()) return;

        ItemStack heldItem = player.getMainHandItem();

        if (isTool(heldItem)) {
            boolean instantBreakBlock = event.getPosition().isPresent()
                    && isInstantBreakBlock(player.level(), event.getPosition().get());
            if (instantBreakBlock && !CHARGE_STARTS.containsKey(player.getUUID())) {
                return;
            }
            event.setNewSpeed(0.0f);
        }
    }

    @SubscribeEvent
    public static void onArrowImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow)
                || !(event.getRayTraceResult() instanceof BlockHitResult blockHit)
                || blockHit.getType() != HitResult.Type.BLOCK
                || !(event.getProjectile().level() instanceof ServerLevel level)) {
            return;
        }

        float speed = (float) arrow.getDeltaMovement().length();
        BlockPos pos = blockHit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        float destroySpeed = state.getDestroySpeed(level, pos);
        if (state.isAir() || destroySpeed < 0.0f || speed < ModConfig.arrowMinimumSpeed()) return;

        float speedFactor = Mth.clamp(speed / 3.0f, 0.0f, 1.5f);
        float damage = state.getSoundType() == SoundType.GLASS
                ? Mth.clamp(
                        speedFactor * (float) ModConfig.arrowGlassDamageMultiplier(),
                        0.0f,
                        1.0f
                )
                : Mth.clamp(
                        speedFactor * (float) ModConfig.arrowBlockDamageMultiplier()
                                / Mth.sqrt(Math.max(1.0f, destroySpeed)),
                        0.0f,
                        (float) ModConfig.arrowMaximumBlockDamage()
                );
        if (applyEnvironmentalBlockDamage(level, pos, damage, arrow, true)) {
            arrow.setDeltaMovement(
                    arrow.getDeltaMovement().scale(ModConfig.arrowPenetrationSpeedMultiplier())
            );
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTntExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getExplosion().getDirectSourceEntity() instanceof PrimedTnt
                        || event.getExplosion().getDirectSourceEntity() instanceof MinecartTNT)) {
            return;
        }

        Explosion explosion = event.getExplosion();
        if (!explosion.interactsWithBlocks() || explosion.radius() <= 0.0f) return;

        float crackRadius = explosion.radius() * (float) ModConfig.tntCrackRadiusMultiplier();
        if (crackRadius <= 0.0f) return;
        Vec3 center = explosion.center();
        Set<BlockPos> destroyedBlocks = new HashSet<>(event.getAffectedBlocks());
        BlockPos min = BlockPos.containing(
                center.x - crackRadius,
                center.y - crackRadius,
                center.z - crackRadius
        );
        BlockPos max = BlockPos.containing(
                center.x + crackRadius,
                center.y + crackRadius,
                center.z + crackRadius
        );

        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (destroyedBlocks.contains(pos) || !level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) continue;

            double distance = Vec3.atCenterOf(pos).distanceTo(center);
            if (distance > crackRadius) continue;

            BlockState state = level.getBlockState(pos);
            float destroySpeed = state.getDestroySpeed(level, pos);
            if (state.isAir() || destroySpeed < 0.0f
                    || state.getCollisionShape(level, pos).isEmpty()) continue;

            float falloff = 1.0f - (float) (distance / crackRadius);
            if (level.getRandom().nextFloat() < ModConfig.tntCrackNoDamageChance()) continue;

            float damageVariation = (float) ModConfig.tntCrackDamageVariation();
            float randomMultiplier = 1.0f - damageVariation
                    + level.getRandom().nextFloat() * damageVariation * 2.0f;
            float damage = 0.65f * falloff * randomMultiplier
                    / Mth.sqrt(Math.max(0.1f, destroySpeed));
            if (damage >= 0.1f) {
                applyEnvironmentalBlockDamage(level, pos, damage, explosion.getDirectSourceEntity(), false);
            }
        }
    }

    public static void handleCharge(ToolChargePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;

            UUID playerId = player.getUUID();
            if (!payload.charging()) {
                CHARGE_STARTS.remove(playerId);
                clearChargeParticleState(playerId);
                return;
            }
            if (player.isCreative()) {
                CHARGE_STARTS.remove(playerId);
                clearChargeParticleState(playerId);
                return;
            }

            ItemStack heldItem = player.getMainHandItem();
            if (isTool(heldItem) && !player.getCooldowns().isOnCooldown(heldItem.getItem())) {
                CHARGE_STARTS.put(playerId, player.level().getGameTime());
                clearChargeParticleState(playerId);
            } else {
                CHARGE_STARTS.remove(playerId);
                clearChargeParticleState(playerId);
            }
        });
    }

    public static void handleToolStrike(ToolStrikePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;

            UUID playerId = player.getUUID();
            Long chargeStartedAt = CHARGE_STARTS.remove(playerId);
            clearChargeParticleState(playerId);
            if (player.isCreative()) return;
            if (chargeStartedAt == null || !Float.isFinite(payload.charge())
                    || payload.charge() < 0.0f || payload.charge() > 1.0f
                    || payload.face() < 0 || payload.face() >= Direction.values().length) return;

            long elapsedTicks = Math.max(
                    1L,
                    player.level().getGameTime() - chargeStartedAt + CHARGE_LATENCY_GRACE_TICKS
            );

            ItemStack heldItem = player.getMainHandItem();
            if (!isTool(heldItem) || player.getCooldowns().isOnCooldown(heldItem.getItem())) return;
            if (player.getEyePosition().distanceToSqr(Vec3.atCenterOf(payload.pos())) > 36.0) return;

            BlockState state = player.level().getBlockState(payload.pos());
            float destroySpeed = state.getDestroySpeed(player.level(), payload.pos());
            if (state.isAir()) return;

            float serverCharge = Math.min(
                    payload.charge(),
                    Math.min(1.0f, (float) elapsedTicks
                            / ModConfig.chargeTimeTicks(heldItem, player.level().registryAccess()))
            );
            if (serverCharge <= 0.0f) return;
            ServerLevel level = player.serverLevel();
            if (destroySpeed == 0.0f) {
                BlockKey blockKey = new BlockKey(level, payload.pos().immutable());
                clearBlockDamage(BLOCK_DAMAGE.remove(blockKey));
                if (player.gameMode.destroyBlock(payload.pos())) {
                    level.levelEvent(2001, payload.pos(), Block.getId(state));
                    player.getCooldowns().addCooldown(
                            heldItem.getItem(),
                            ModConfig.cooldownTicks(heldItem, serverCharge, player.level().registryAccess())
                    );
                    damageTool(player, heldItem, durabilityWear(serverCharge));
                }
                return;
            }
            if (destroySpeed < 0.0f) return;

            long currentTick = level.getGameTime();
            BlockPos hitPos = payload.pos().immutable();
            BlockKey blockKey = new BlockKey(level, hitPos);
            BlockDamage previousDamage = BLOCK_DAMAGE.get(blockKey);
            if (previousDamage != null && (isCrackExpired(previousDamage, currentTick)
                    || !previousDamage.state().equals(state))) {
                clearBlockDamage(previousDamage);
                BLOCK_DAMAGE.remove(blockKey);
                previousDamage = null;
            }

            float damage = damagePerStrike(heldItem, state, player.level(), payload.pos(), serverCharge);
            if (damage <= 0.0f) return;
            damageTool(player, heldItem, durabilityWear(serverCharge));

            float progress = (previousDamage == null ? 0.0f : previousDamage.progress()) + damage;
            if (progress >= 1.0f) {
                if (player.gameMode.destroyBlock(payload.pos())) {
                    clearBlockDamage(previousDamage);
                    BLOCK_DAMAGE.remove(blockKey);
                    level.levelEvent(2001, payload.pos(), Block.getId(state));
                    player.getCooldowns().addCooldown(
                            heldItem.getItem(),
                            ModConfig.cooldownTicks(heldItem, serverCharge, player.level().registryAccess())
                    );
                } else {
                    int breakerId = previousDamage == null
                            ? allocateCrackBreakerId()
                            : previousDamage.breakerId();
                    float retainedProgress = 0.999f;
                    BLOCK_DAMAGE.put(
                            blockKey,
                            new BlockDamage(level, breakerId, hitPos, state, retainedProgress, currentTick, currentTick)
                    );
                    level.destroyBlockProgress(breakerId, hitPos, crackStage(retainedProgress));
                }
                return;
            }

            Direction face = Direction.from3DDataValue(payload.face());
            int breakerId = previousDamage == null ? allocateCrackBreakerId() : previousDamage.breakerId();
            BLOCK_DAMAGE.put(
                    blockKey,
                    new BlockDamage(level, breakerId, hitPos, state, progress, currentTick, currentTick)
            );
            level.destroyBlockProgress(breakerId, hitPos, crackStage(progress));
            level.playSound(
                    null,
                    hitPos,
                    state.getSoundType().getHitSound(),
                    SoundSource.BLOCKS,
                    0.8f,
                    0.8f + player.getRandom().nextFloat() * 0.4f
            );
            double particleX = hitPos.getX() + 0.5 + face.getStepX() * 0.51;
            double particleY = hitPos.getY() + 0.5 + face.getStepY() * 0.51;
            double particleZ = hitPos.getZ() + 0.5 + face.getStepZ() * 0.51;
            double spreadX = face.getAxis() == Direction.Axis.X ? 0.08 : 0.22;
            double spreadY = face.getAxis() == Direction.Axis.Y ? 0.08 : 0.22;
            double spreadZ = face.getAxis() == Direction.Axis.Z ? 0.08 : 0.22;
            level.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, state),
                    particleX,
                    particleY,
                    particleZ,
                    16,
                    spreadX,
                    spreadY,
                    spreadZ,
                    0.04
            );
            player.getCooldowns().addCooldown(
                    heldItem.getItem(),
                    ModConfig.cooldownTicks(heldItem, serverCharge, player.level().registryAccess())
            );
        });
    }

    public static void handleEntityStrike(ToolEntityStrikePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;

            UUID playerId = player.getUUID();
            Long chargeStartedAt = CHARGE_STARTS.remove(playerId);
            clearChargeParticleState(playerId);
            if (player.isCreative()) return;
            if (chargeStartedAt == null || !Float.isFinite(payload.charge())
                    || payload.charge() < 0.0f || payload.charge() > 1.0f) return;

            ItemStack heldItem = player.getMainHandItem();
            if (!isTool(heldItem) || player.getCooldowns().isOnCooldown(heldItem.getItem())) return;
            if (player.level().getGameTime() - chargeStartedAt <= 0) return;

            float serverCharge = Math.min(
                    payload.charge(),
                    Math.min(
                            1.0f,
                            (float) (player.level().getGameTime() - chargeStartedAt)
                                    / ModConfig.chargeTimeTicks(heldItem, player.level().registryAccess())
                    )
            );
            if (serverCharge <= 0.0f) return;
            net.minecraft.world.entity.Entity target = player.level().getEntity(payload.entityId());
            if (target == null || target == player || !target.isAttackable()
                    || player.distanceToSqr(target) > 36.0) return;

            var attackDamage = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            if (attackDamage == null) return;

            net.minecraft.resources.ResourceLocation modifierId =
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                            ExampleMod.MODID,
                            "charged_strike_damage"
                    );
            attackDamage.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    modifierId,
                    serverCharge * ModConfig.entityDamageMultiplier(
                            heldItem,
                            player.level().registryAccess()
                    ) - 1.0,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ));
            boolean swordStrike = heldItem.getItem() instanceof SwordItem;
            if (swordStrike) {
                ACTIVE_SWEEP_ATTACK.set(new SweepAttack(player, target));
            }
            try {
                player.attack(target);
            } finally {
                if (swordStrike) {
                    ACTIVE_SWEEP_ATTACK.remove();
                }
                attackDamage.removeModifier(modifierId);
            }
            if (!heldItem.isEmpty() && durabilityWear(serverCharge) > 1) {
                damageTool(player, heldItem, durabilityWear(serverCharge) - 1);
            }
            player.getCooldowns().addCooldown(
                    heldItem.getItem(),
                    ModConfig.cooldownTicks(heldItem, serverCharge, player.level().registryAccess())
            );
        });
    }

    @SubscribeEvent
    public static void onSweepDamage(LivingDamageEvent.Pre event) {
        SweepAttack sweepAttack = ACTIVE_SWEEP_ATTACK.get();
        if (sweepAttack == null
                || event.getEntity() == sweepAttack.primaryTarget()
                || event.getSource().getEntity() != sweepAttack.attacker()) {
            return;
        }

        event.setNewDamage(event.getNewDamage() * 0.5f);
    }

    public static void handleAirStrike(ToolAirStrikePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;

            UUID playerId = player.getUUID();
            Long chargeStartedAt = CHARGE_STARTS.remove(playerId);
            clearChargeParticleState(playerId);
            if (player.isCreative()) return;
            if (chargeStartedAt == null || !Float.isFinite(payload.charge())
                    || payload.charge() < 0.0f || payload.charge() > 1.0f) return;

            ItemStack heldItem = player.getMainHandItem();
            if (!isTool(heldItem) || player.getCooldowns().isOnCooldown(heldItem.getItem())) return;

            float serverCharge = Math.min(
                    payload.charge(),
                    Math.min(
                            1.0f,
                            (float) Math.max(0L, player.level().getGameTime() - chargeStartedAt)
                                    / ModConfig.chargeTimeTicks(heldItem, player.level().registryAccess())
                    )
            );
            player.getCooldowns().addCooldown(
                    heldItem.getItem(),
                    ModConfig.cooldownTicks(heldItem, serverCharge, player.level().registryAccess())
            );
        });
    }

    public static void handleInstantBreak(ToolInstantBreakPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                    || !isTool(player.getMainHandItem())
                    || player.isCreative()
                    || CHARGE_STARTS.containsKey(player.getUUID())) return;
            if (player.getEyePosition().distanceToSqr(Vec3.atCenterOf(payload.pos())) > 36.0) return;

            BlockState state = player.level().getBlockState(payload.pos());
            if (state.isAir() || state.getDestroySpeed(player.level(), payload.pos()) != 0.0f) return;

            if (player.gameMode.destroyBlock(payload.pos())) {
                player.serverLevel().levelEvent(2001, payload.pos(), Block.getId(state));
            }
        });
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        UUID playerId = player.getUUID();
        CHARGE_STARTS.remove(playerId);
        clearChargeParticleState(playerId);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        updateChargeParticles(event.getServer());

        Iterator<Map.Entry<BlockKey, BlockDamage>> iterator = BLOCK_DAMAGE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockKey, BlockDamage> entry = iterator.next();
            BlockDamage damage = entry.getValue();
            long currentTick = damage.level().getGameTime();

            if (isCrackExpired(damage, currentTick)
                    || !damage.level().getBlockState(damage.pos()).equals(damage.state())) {
                clearBlockDamage(damage);
                iterator.remove();
            } else if (currentTick - damage.lastRefreshTick() >= CRACK_REFRESH_TICKS) {
                damage.level().destroyBlockProgress(damage.breakerId(), damage.pos(), crackStage(damage.progress()));
                entry.setValue(new BlockDamage(
                        damage.level(),
                        damage.breakerId(),
                        damage.pos(),
                        damage.state(),
                        damage.progress(),
                        damage.lastHitTick(),
                        currentTick
                ));
            }
        }
    }

    private static void updateChargeParticles(net.minecraft.server.MinecraftServer server) {
        Iterator<Map.Entry<UUID, Long>> iterator = CHARGE_STARTS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Long> entry = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null
                    || player.isCreative()
                    || !isTool(player.getMainHandItem())
                    || player.getCooldowns().isOnCooldown(player.getMainHandItem().getItem())) {
                clearChargeParticleState(entry.getKey());
                iterator.remove();
                continue;
            }

            long elapsedTicks = Math.max(0L, player.level().getGameTime() - entry.getValue());
            int chargeTime = ModConfig.chargeTimeTicks(player.getMainHandItem(), player.level().registryAccess());
            float charge = Math.min(1.0f, (float) elapsedTicks / chargeTime);
            if (charge >= STRONG_CHARGE_THRESHOLD) {
                UUID playerId = entry.getKey();
                long currentTick = player.level().getGameTime();
                if (CHARGE_PARTICLES_SENT.add(playerId)) {
                    spawnChargeThresholdParticles(player);
                    NEXT_CHARGE_PARTICLE_TICKS.put(
                            playerId,
                            currentTick + CHARGE_PARTICLE_INTERVAL_TICKS
                    );
                } else if (currentTick >= NEXT_CHARGE_PARTICLE_TICKS.getOrDefault(playerId, currentTick)) {
                    spawnChargeAmbientParticles(player);
                    NEXT_CHARGE_PARTICLE_TICKS.put(
                            playerId,
                            currentTick + CHARGE_PARTICLE_INTERVAL_TICKS
                    );
                }
            }
        }
    }

    private static void spawnChargeThresholdParticles(ServerPlayer player) {
        player.serverLevel().sendParticles(
                ParticleTypes.CRIT,
                player.getX(),
                player.getY() + 0.9,
                player.getZ(),
                4,
                0.35,
                0.6,
                0.35,
                0.02
        );
    }

    private static void spawnChargeAmbientParticles(ServerPlayer player) {
        player.serverLevel().sendParticles(
                ParticleTypes.CRIT,
                player.getX(),
                player.getY() + 0.9,
                player.getZ(),
                1,
                0.35,
                0.6,
                0.35,
                0.02
        );
    }

    private static void clearChargeParticleState(UUID playerId) {
        CHARGE_PARTICLES_SENT.remove(playerId);
        NEXT_CHARGE_PARTICLE_TICKS.remove(playerId);
    }

    private static boolean applyEnvironmentalBlockDamage(
            ServerLevel level,
            BlockPos pos,
            float damage,
            Entity destroyer,
            boolean breakBlockAtFullProgress
    ) {
        if (!Float.isFinite(damage) || damage <= 0.0f) return false;

        BlockPos hitPos = pos.immutable();
        BlockState state = level.getBlockState(hitPos);
        float destroySpeed = state.getDestroySpeed(level, hitPos);
        if (state.isAir() || destroySpeed < 0.0f) return false;

        long currentTick = level.getGameTime();
        BlockKey blockKey = new BlockKey(level, hitPos);
        BlockDamage previousDamage = BLOCK_DAMAGE.get(blockKey);
        if (previousDamage != null && (isCrackExpired(previousDamage, currentTick)
                || !previousDamage.state().equals(state))) {
            clearBlockDamage(previousDamage);
            BLOCK_DAMAGE.remove(blockKey);
            previousDamage = null;
        }

        float progress = (previousDamage == null ? 0.0f : previousDamage.progress()) + damage;
        if (progress >= 1.0f && breakBlockAtFullProgress && level.destroyBlock(hitPos, true, destroyer)) {
            clearBlockDamage(previousDamage);
            BLOCK_DAMAGE.remove(blockKey);
            return true;
        }

        progress = Math.min(progress, 0.999f);
        int breakerId = previousDamage == null
                ? allocateCrackBreakerId()
                : previousDamage.breakerId();
        BLOCK_DAMAGE.put(
                blockKey,
                new BlockDamage(level, breakerId, hitPos, state, progress, currentTick, currentTick)
        );
        level.destroyBlockProgress(breakerId, hitPos, crackStage(progress));
        return false;
    }

    private static void clearBlockDamage(BlockDamage damage) {
        if (damage != null) {
            damage.level().destroyBlockProgress(damage.breakerId(), damage.pos(), -1);
        }
    }

    private static boolean isCrackExpired(BlockDamage damage, long currentTick) {
        return damageResetTicks != Long.MAX_VALUE
                && currentTick - damage.lastHitTick() >= damageResetTicks;
    }

    private static int allocateCrackBreakerId() {
        int breakerId = nextCrackBreakerId;
        nextCrackBreakerId = nextCrackBreakerId == Integer.MIN_VALUE ? -1 : nextCrackBreakerId - 1;
        return breakerId;
    }

    private static int crackStage(float progress) {
        return Math.min(9, (int) (progress * 10.0f));
    }

    public static void setBlockCrackLifetime(long ticks) {
        if (ticks != Long.MAX_VALUE && ticks < 1) {
            throw new IllegalArgumentException("Block crack lifetime must be positive or unlimited.");
        }

        damageResetTicks = ticks;
        for (Map.Entry<BlockKey, BlockDamage> entry : BLOCK_DAMAGE.entrySet()) {
            BlockDamage damage = entry.getValue();
            long currentTick = damage.level().getGameTime();
            entry.setValue(new BlockDamage(
                    damage.level(),
                    damage.breakerId(),
                    damage.pos(),
                    damage.state(),
                    damage.progress(),
                    currentTick,
                    currentTick
            ));
        }
    }

    private static int durabilityWear(float charge) {
        return Math.max(1, (int) Math.ceil(charge * 2.0f));
    }

    private static void damageTool(ServerPlayer player, ItemStack tool, int amount) {
        if (amount > 0 && !tool.isEmpty()) {
            tool.hurtAndBreak(amount, player, EquipmentSlot.MAINHAND);
        }
    }

    public static float damagePerStrike(ItemStack tool, BlockState state, Level level, BlockPos pos, float charge) {
        float destroySpeed = state.getDestroySpeed(level, pos);
        if (state.isAir() || destroySpeed <= 0.0f) return 0.0f;

        boolean correctTool = tool.isCorrectToolForDrops(state);
        float damage = charge * tool.getDestroySpeed(state) * 12.0f
                / (destroySpeed * (correctTool ? 30.0f : 100.0f));
        if (destroySpeed <= 0.5f) {
            damage = Math.max(Math.min(damage, 0.8f), charge);
        }
        return (float) (damage * ModConfig.blockDamageMultiplier(tool, level.registryAccess()));
    }
}