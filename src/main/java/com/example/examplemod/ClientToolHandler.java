package com.example.examplemod;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = ExampleMod.MODID, value = Dist.CLIENT)
public class ClientToolHandler {
    private static final int BAR_WIDTH = 182;
    private static final int BAR_HEIGHT = 5;
    private static final int STRIKE_POSE_TICKS = 7;
    private static final int FULL_CHARGE_HOLD_TICKS = 3 * 20;
    private static final int CHARGE_DECAY_TICKS = 6 * 20;
    private static final ResourceLocation BAR_BACKGROUND =
            ResourceLocation.withDefaultNamespace("hud/experience_bar_background");
    private static final ResourceLocation BAR_PROGRESS =
            ResourceLocation.withDefaultNamespace("hud/experience_bar_progress");
    private static boolean charging;
    private static boolean attackHeld;
    private static boolean ignoreChargeUntilRelease;
    private static boolean attackPressedWithoutTool;
    private static float chargeProgress;
    private static int fullChargeTicks;
    private static int strikePoseTicks;
    private static float strikePoseCharge;
    private static boolean reachedFullCharge;
    private static int lastSelectedSlot = -1;

    @SubscribeEvent
    public static void onAttackInput(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getKeyMapping() != mc.options.keyAttack && !event.isAttack()) return;

        Player player = mc.player;
        if (player == null || mc.level == null) return;
        if (player.isCreative()) {
            stopCharging(mc);
            return;
        }

        ItemStack heldItem = player.getMainHandItem();
        if (!ToolEvents.isTool(heldItem)) return;

        if (mc.hitResult instanceof BlockHitResult blockHit
                && blockHit.getType() == HitResult.Type.BLOCK
                && ToolEvents.isInstantBreakBlock(mc.level, blockHit.getBlockPos())) {
            if (charging) {
                event.setSwingHand(false);
                event.setCanceled(true);
            } else {
                ignoreChargeUntilRelease = true;
            }
            return;
        }

        ignoreChargeUntilRelease = false;
        if (!player.getCooldowns().isOnCooldown(heldItem.getItem())) {
            startCharging();
        }
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent
        public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.keyAttack.matchesMouse(event.getButton())) return;

        updateAttackHeld(event.getAction());
        if (mc.player != null && mc.player.isCreative()) {
            stopCharging(mc);
            return;
        }
        if (event.getAction() == GLFW.GLFW_PRESS
                && (mc.player == null || !ToolEvents.isTool(mc.player.getMainHandItem()))) {
            attackPressedWithoutTool = true;
        }
        if (event.getAction() != GLFW.GLFW_PRESS || mc.player == null || mc.level == null || mc.screen != null) return;

        ItemStack heldItem = mc.player.getMainHandItem();
        if (!ToolEvents.isTool(heldItem)) return;

        if (mc.hitResult instanceof BlockHitResult blockHit
                && blockHit.getType() == HitResult.Type.BLOCK
                && ToolEvents.isInstantBreakBlock(mc.level, blockHit.getBlockPos())) {
            if (!charging) ignoreChargeUntilRelease = true;
            return;
        }

        ignoreChargeUntilRelease = false;
        if (!mc.player.getCooldowns().isOnCooldown(heldItem.getItem())) {
            startCharging();
        }
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.keyAttack.matches(event.getKey(), event.getScanCode())) return;

        updateAttackHeld(event.getAction());
        if (mc.player != null && mc.player.isCreative()) {
            stopCharging(mc);
            return;
        }
        if (event.getAction() == GLFW.GLFW_PRESS
                && (mc.player == null || !ToolEvents.isTool(mc.player.getMainHandItem()))) {
            attackPressedWithoutTool = true;
        }
        if (event.getAction() != GLFW.GLFW_PRESS || mc.player == null || mc.level == null || mc.screen != null) return;

        ItemStack heldItem = mc.player.getMainHandItem();
        if (!ToolEvents.isTool(heldItem)) return;

        if (mc.hitResult instanceof BlockHitResult blockHit
                && blockHit.getType() == HitResult.Type.BLOCK
                && ToolEvents.isInstantBreakBlock(mc.level, blockHit.getBlockPos())) {
            if (!charging) ignoreChargeUntilRelease = true;
            return;
        }

        ignoreChargeUntilRelease = false;
        if (!mc.player.getCooldowns().isOnCooldown(heldItem.getItem())) {
            startCharging();
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null || mc.screen != null) {
            stopCharging(mc);
            clearStrikePose();
            attackHeld = false;
            ignoreChargeUntilRelease = false;
            lastSelectedSlot = -1;
            return;
        }

        if (strikePoseTicks > 0 && --strikePoseTicks == 0) {
            strikePoseCharge = 0.0f;
        }

        boolean attackDown = attackHeld || mc.options.keyAttack.isDown() || isAttackDown(mc);
        if (!attackDown) {
            attackPressedWithoutTool = false;
        }

        int selectedSlot = player.getInventory().selected;
        boolean slotChanged = lastSelectedSlot != -1 && lastSelectedSlot != selectedSlot;
        lastSelectedSlot = selectedSlot;
        if (slotChanged) {
            stopCharging(mc);
            clearStrikePose();
        }

        if (player.isCreative()) {
            stopCharging(mc);
            clearStrikePose();
            attackPressedWithoutTool = attackDown;
            ignoreChargeUntilRelease = false;
            return;
        }

        ItemStack heldItem = player.getMainHandItem();
        if (!ToolEvents.isTool(heldItem)) {
            if (attackDown) {
                attackPressedWithoutTool = true;
            }
            stopCharging(mc);
            return;
        }

        if (player.getCooldowns().isOnCooldown(heldItem.getItem())) {
            stopCharging(mc);
            if (attackDown) {
                ignoreChargeUntilRelease = false;
            }
            return;
        }

        if (!attackDown) {
            ignoreChargeUntilRelease = false;
        }

        if (attackDown) {
            if (!slotChanged && !charging && !ignoreChargeUntilRelease && !attackPressedWithoutTool) {
                if (mc.hitResult instanceof BlockHitResult blockHit
                        && blockHit.getType() == HitResult.Type.BLOCK
                        && ToolEvents.isInstantBreakBlock(mc.level, blockHit.getBlockPos())) {
                    ignoreChargeUntilRelease = true;
                } else {
                    startCharging();
                }
            }

            if (charging) {
                updateCharge(heldItem);
            }
        } else if (charging) {
            if (chargeProgress <= 0.0f) {
                PacketDistributor.sendToServer(new ToolChargePayload(false));
                charging = false;
                resetChargeProgress();
                clearStrikePose();
                return;
            }

            float charge = chargeProgress;
            boolean strikePerformed = false;
            if (mc.hitResult instanceof BlockHitResult blockHit
                    && blockHit.getType() == HitResult.Type.BLOCK) {
                if (ToolEvents.isInstantBreakBlock(mc.level, blockHit.getBlockPos())) {
                    PacketDistributor.sendToServer(new ToolStrikePayload(
                            blockHit.getBlockPos(),
                            blockHit.getDirection().get3DDataValue(),
                            charge
                    ));
                    player.getCooldowns().addCooldown(
                            heldItem.getItem(),
                            ModConfig.cooldownTicks(heldItem, charge, mc.level.registryAccess())
                    );
                    strikePerformed = true;
                } else {
                    PacketDistributor.sendToServer(new ToolStrikePayload(
                            blockHit.getBlockPos(),
                            blockHit.getDirection().get3DDataValue(),
                            charge
                    ));
                    player.getCooldowns().addCooldown(
                            heldItem.getItem(),
                            ModConfig.cooldownTicks(heldItem, charge, mc.level.registryAccess())
                    );
                    strikePerformed = true;
                }
            } else if (mc.hitResult instanceof EntityHitResult entityHit) {
                PacketDistributor.sendToServer(new ToolEntityStrikePayload(entityHit.getEntity().getId(), charge));
                player.getCooldowns().addCooldown(
                        heldItem.getItem(),
                        ModConfig.cooldownTicks(heldItem, charge, mc.level.registryAccess())
                );
                strikePerformed = true;
            } else {
                PacketDistributor.sendToServer(new ToolAirStrikePayload(charge));
                player.getCooldowns().addCooldown(
                        heldItem.getItem(),
                        ModConfig.cooldownTicks(heldItem, charge, mc.level.registryAccess())
                );
                strikePerformed = true;
            }
            charging = false;
            resetChargeProgress();
            if (strikePerformed) {
                strikePoseCharge = charge;
                strikePoseTicks = STRIKE_POSE_TICKS;
                player.swing(InteractionHand.MAIN_HAND);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getHand() != InteractionHand.MAIN_HAND
                || mc.player == null
                || mc.level == null
                || mc.player.isCreative()
                || !ToolEvents.isTool(event.getItemStack())) {
            return;
        }

        float poseStrength = charging
                ? chargeProgress
                : strikePoseCharge * (1.0f - smoothStep(event.getSwingProgress() / 0.3f));
        if (poseStrength <= 0.0f) return;

        event.setCanceled(true);
        renderChargedHand(event, mc, poseStrength);
    }

    private static void renderChargedHand(RenderHandEvent event, Minecraft mc, float poseStrength) {
        var player = mc.player;
        ItemStack stack = event.getItemStack();
        HumanoidArm arm = player.getMainArm();
        boolean rightArm = arm == HumanoidArm.RIGHT;
        float side = rightArm ? 1.0f : -1.0f;
        float swing = event.getSwingProgress();
        float equip = event.getEquipProgress();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();

        boolean customItemTransform = IClientItemExtensions.of(stack).applyForgeHandTransform(
                poseStack, player, arm, stack, event.getPartialTick(), equip, swing
        );
        if (!customItemTransform) {
            float swingRoot = Mth.sqrt(swing);
            float swingSin = Mth.sin(swingRoot * (float) Math.PI);
            float translateX = -0.4f * Mth.sin(swingRoot * (float) Math.PI);
            float translateY = 0.2f * Mth.sin(swingRoot * (float) (Math.PI * 2.0));
            float translateZ = -0.2f * Mth.sin(swing * (float) Math.PI);
            poseStack.translate(side * translateX, translateY, translateZ);
            poseStack.translate(side * 0.56f, -0.52f + equip * -0.6f, -0.72f);
            poseStack.mulPose(Axis.YP.rotationDegrees(side * (45.0f + swingSin * -20.0f)));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * swingSin * -20.0f));
            poseStack.mulPose(Axis.XP.rotationDegrees(swingSin * -80.0f));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * -45.0f));
        }

        poseStack.translate(-side * 0.04f * poseStrength, 0.06f * poseStrength, 0.06f * poseStrength);
        poseStack.mulPose(Axis.XP.rotationDegrees(6.0f * poseStrength));
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * -8.0f * poseStrength));

        ItemDisplayContext displayContext = rightArm
                ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        mc.getItemRenderer().renderStatic(
                player,
                stack,
                displayContext,
                !rightArm,
                poseStack,
                event.getMultiBufferSource(),
                mc.level,
                event.getPackedLight(),
                OverlayTexture.NO_OVERLAY,
                player.getId()
        );
        poseStack.popPose();
    }

    private static float smoothStep(float value) {
        float clamped = Mth.clamp(value, 0.0f, 1.0f);
        return clamped * clamped * (3.0f - 2.0f * clamped);
    }

    private static void clearStrikePose() {
        strikePoseCharge = 0.0f;
        strikePoseTicks = 0;
    }

    public static void renderChargeBar(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || player.isCreative() || mc.options.hideGui
                || !ToolEvents.isTool(player.getMainHandItem())) return;

        int left = (guiGraphics.guiWidth() - BAR_WIDTH) / 2;
        double maxHealth = Math.max(player.getAttributeValue(Attributes.MAX_HEALTH), player.getHealth());
        int baseHealthRows = (int) Math.ceil(maxHealth / 20.0);
        int healthRows = (int) Math.ceil(
                (maxHealth + Math.ceil(player.getAbsorptionAmount())) / 20.0
        );
        int extraHeartRows = Math.max(0, healthRows - baseHealthRows);
        int top = guiGraphics.guiHeight() - 48 - extraHeartRows * 10;
        int fillWidth = Math.round(BAR_WIDTH * (charging ? chargeProgress : 0.0f));
        int strongStart = Math.round(BAR_WIDTH * 0.722f);
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        guiGraphics.blitSprite(BAR_BACKGROUND, left, top, BAR_WIDTH, BAR_HEIGHT);
        guiGraphics.fill(left + strongStart, top + 1, left + BAR_WIDTH - 1, top + BAR_HEIGHT - 1, 0x804B230F);
        if (fillWidth > 0) {
            int normalFillWidth = Math.min(fillWidth, strongStart);
            guiGraphics.setColor(0.35f, 0.82f, 0.92f, 1.0f);
            guiGraphics.blitSprite(
                    BAR_PROGRESS,
                    BAR_WIDTH,
                    BAR_HEIGHT,
                    0,
                    0,
                    left,
                    top,
                    normalFillWidth,
                    BAR_HEIGHT
            );
            if (fillWidth > strongStart) {
                guiGraphics.setColor(1.0f, 0.47f, 0.2f, 1.0f);
                guiGraphics.blitSprite(
                        BAR_PROGRESS,
                        BAR_WIDTH,
                        BAR_HEIGHT,
                        strongStart,
                        0,
                        left + strongStart,
                        top,
                        fillWidth - strongStart,
                        BAR_HEIGHT
                );
            }
        }
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static void stopCharging(Minecraft mc) {
        if (charging && mc.player != null) {
            PacketDistributor.sendToServer(new ToolChargePayload(false));
        }
        charging = false;
        resetChargeProgress();
    }

    private static void startCharging() {
        if (charging) return;
        charging = true;
        resetChargeProgress();
        PacketDistributor.sendToServer(new ToolChargePayload(true));
    }

    private static void updateCharge(ItemStack heldItem) {
        Minecraft mc = Minecraft.getInstance();
        int chargeTime = ModConfig.chargeTimeTicks(heldItem, mc.level.registryAccess());
        if (!reachedFullCharge) {
            chargeProgress = Math.min(1.0f, chargeProgress + 1.0f / chargeTime);
            if (chargeProgress >= 1.0f) {
                reachedFullCharge = true;
                fullChargeTicks = 0;
            }
            return;
        }

        fullChargeTicks = Math.min(fullChargeTicks + 1, FULL_CHARGE_HOLD_TICKS + CHARGE_DECAY_TICKS);
        if (fullChargeTicks > FULL_CHARGE_HOLD_TICKS) {
            float decayProgress = (float) (fullChargeTicks - FULL_CHARGE_HOLD_TICKS) / CHARGE_DECAY_TICKS;
            chargeProgress = 1.0f - 0.278f * Math.min(1.0f, decayProgress);
        }
    }

    private static void resetChargeProgress() {
        chargeProgress = 0.0f;
        fullChargeTicks = 0;
        reachedFullCharge = false;
    }

    private static void updateAttackHeld(int action) {
        if (action == GLFW.GLFW_PRESS || action == GLFW.GLFW_REPEAT) {
            attackHeld = true;
        } else if (action == GLFW.GLFW_RELEASE) {
            attackHeld = false;
        }
    }

    private static boolean isAttackDown(Minecraft mc) {
        InputConstants.Key key = mc.options.keyAttack.getKey();
        long window = mc.getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return GLFW.glfwGetKey(window, key.getValue()) == GLFW.GLFW_PRESS;
    }
}