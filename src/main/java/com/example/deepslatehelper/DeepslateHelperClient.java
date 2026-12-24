package com.example.deepslatehelper;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;

public final class DeepslateHelperClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("deepslate_helper", "main")
    );
    private static KeyMapping toggleKey;
    private static KeyMapping stopKey;
    private static boolean enabled = false;
    private static boolean modHolding = false;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.deepslate_helper.toggle",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_F6,
                CATEGORY
        ));
        stopKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.deepslate_helper.stop",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_F7,
                CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> tick(client));
    }

    private static void tick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            enabled = !enabled;
            if (!enabled) {
                releaseIfHeld(client);
            }
        }
        while (stopKey.consumeClick()) {
            enabled = false;
            releaseIfHeld(client);
        }

        if (!enabled) {
            return;
        }

        if (client.player == null || client.level == null) {
            releaseIfHeld(client);
            return;
        }

        boolean lookingAtDeepslate = false;
        if (client.hitResult instanceof BlockHitResult hit
                && client.hitResult.getType() == HitResult.Type.BLOCK) {
            var state = client.level.getBlockState(hit.getBlockPos());
            lookingAtDeepslate = state.is(Blocks.COBBLED_DEEPSLATE) || state.is(Blocks.DEEPSLATE);
        }

        if (lookingAtDeepslate) {
            if (!modHolding) {
                client.options.keyAttack.setDown(true);
                client.options.keyUp.setDown(true);
                modHolding = true;
            }
        } else {
            BlockPos target = findNearestDeepslate(client);
            if (target != null) {
                lookAtBlockSmoothly(client, target);
                // 고개를 돌리는 동안에는 헛손질을 막기 위해 채굴은 잠시 멈추고 전진만 유지하거나 정지
                if (modHolding) {
                    client.options.keyAttack.setDown(false);
                    client.options.keyUp.setDown(false);
                    modHolding = false;
                }
            } else {
                releaseIfHeld(client);
            }
        }
    }

    private static BlockPos findNearestDeepslate(Minecraft client) {
        BlockPos playerPos = client.player.blockPosition();
        Vec3 eyePos = client.player.getEyePosition();
        BlockPos nearest = null;
        double bestDistSq = Double.MAX_VALUE;

        int rangeH = 4;
        int rangeDown = 1;
        int rangeUp = 2;

        for (int dx = -rangeH; dx <= rangeH; dx++) {
            for (int dy = -rangeDown; dy <= rangeUp; dy++) {
                for (int dz = -rangeH; dz <= rangeH; dz++) {
                    BlockPos pos = playerPos.offset(dx, dy, dz);
                    var state = client.level.getBlockState(pos);
                    if (state.is(Blocks.COBBLED_DEEPSLATE) || state.is(Blocks.DEEPSLATE)) {
                        double distSq = eyePos.distanceToSqr(Vec3.atCenterOf(pos));
                        if (distSq < bestDistSq) {
                            bestDistSq = distSq;
                            nearest = pos;
                        }
                    }
                }
            }
        }
        return nearest;
    }

    private static void lookAtBlockSmoothly(Minecraft client, BlockPos target) {
        Vec3 eyePos = client.player.getEyePosition();
        Vec3 targetCenter = Vec3.atCenterOf(target);

        double dx = targetCenter.x - eyePos.x;
        double dy = targetCenter.y - eyePos.y;
        double dz = targetCenter.z - eyePos.z;
        double horizontalDist = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = (float) (-Math.toDegrees(Math.atan2(dy, horizontalDist)));

        float currentYaw = client.player.getYRot();
        float currentPitch = client.player.getXRot();

        float maxStep = 10.0f; // 한 틱당 회전 속도 (낮을수록 더 부드럽게 회전)
        float nextYaw = currentYaw + Math.max(-maxStep, Math.min(maxStep, Mth.wrapDegrees(targetYaw - currentYaw)));
float nextPitch = currentPitch + Math.max(-maxStep, Math.min(maxStep, targetPitch - currentPitch));


        client.player.setYRot(nextYaw);
        client.player.setXRot(nextPitch);
    }

    private static void releaseIfHeld(Minecraft client) {
        if (modHolding) {
            if (client != null && client.options != null) {
                client.options.keyAttack.setDown(false);
                client.options.keyUp.setDown(false);
            }
            modHolding = false;
        }
    }
}
