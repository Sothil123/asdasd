package com.example.deepslatehelper;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;

import java.util.Random;

public final class DeepslateHelperClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("deepslate_helper", "main")
    );
    private static final Random RANDOM = new Random();

    private static KeyMapping toggleKey;
    private static KeyMapping stopKey;
    private static boolean enabled = false;
    private static boolean holdingAttack = false;
    private static boolean holdingForward = false;

    private static BlockPos currentTarget = null;
    private static Vec3 currentAimOffset = Vec3.ZERO;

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
                releaseAll(client);
            }
        }
        while (stopKey.consumeClick()) {
            enabled = false;
            releaseAll(client);
        }

        if (!enabled) {
            return;
        }

        if (client.player == null || client.level == null) {
            releaseAll(client);
            return;
        }

        Direction facing = client.player.getDirection();
        BlockPos feetPos = client.player.blockPosition();
        BlockPos frontLower = feetPos.relative(facing);
        BlockPos frontUpper = frontLower.above();

        boolean upperIsDeepslate = isDeepslate(client, frontUpper);
        boolean lowerIsDeepslate = isDeepslate(client, frontLower);

        // 1순위: 바로 앞 2칸(위 -> 아래 순서) 중 심층암이 있으면 제자리에 서서 먼저 캔다.
        BlockPos target = null;
        boolean walkingForward = false;

        if (upperIsDeepslate) {
            target = frontUpper;
        } else if (lowerIsDeepslate) {
            target = frontLower;
        } else {
            // 앞 2칸이 모두 뚫렸다면 주변 심층암 탐색
            BlockPos nearby = findNearestDeepslate(client);
            if (nearby != null) {
                target = nearby;
                // 앞 2칸이 비어있을 때만 자연스럽게 전진
                if (client.level.getBlockState(frontLower).isAir()
                        && client.level.getBlockState(frontUpper).isAir()) {
                    walkingForward = true;
                }
            }
        }

        if (target != null) {
            if (!target.equals(currentTarget)) {
                currentTarget = target;
                // 블록 정중앙만 찍지 않고 사람처럼 약간의 랜덤 오프셋(-0.18 ~ +0.18)을 줌
                currentAimOffset = new Vec3(
                        (RANDOM.nextDouble() - 0.5) * 0.36,
                        (RANDOM.nextDouble() - 0.5) * 0.36,
                        (RANDOM.nextDouble() - 0.5) * 0.36
                );
            }

            lookAtBlockNaturally(client, currentTarget, currentAimOffset);

            // 현재 실제로 심층암을 조준하고 있을 때만 채굴
            boolean aimingAtDeepslate = false;
            if (client.hitResult instanceof BlockHitResult hit
                    && client.hitResult.getType() == HitResult.Type.BLOCK) {
                aimingAtDeepslate = isDeepslate(client, hit.getBlockPos());
            }

            setAttack(client, aimingAtDeepslate);
            setForward(client, walkingForward);
        } else {
            currentTarget = null;
            releaseAll(client);
        }
    }

    private static boolean isDeepslate(Minecraft client, BlockPos pos) {
        var state = client.level.getBlockState(pos);
        return state.is(Blocks.COBBLED_DEEPSLATE) || state.is(Blocks.DEEPSLATE);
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
                    if (isDeepslate(client, pos)) {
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

    private static void lookAtBlockNaturally(Minecraft client, BlockPos target, Vec3 offset) {
        Vec3 eyePos = client.player.getEyePosition();
        Vec3 targetPoint = Vec3.atCenterOf(target).add(offset);

        double dx = targetPoint.x - eyePos.x;
        double dy = targetPoint.y - eyePos.y;
        double dz = targetPoint.z - eyePos.z;
        double horizontalDist = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = (float) (-Math.toDegrees(Math.atan2(dy, horizontalDist)));

        float currentYaw = client.player.getYRot();
        float currentPitch = client.player.getXRot();

        float yawDiff = Mth.wrapDegrees(targetYaw - currentYaw);
        float pitchDiff = targetPitch - currentPitch;

        // 감속(Easing) 회전: 멀면 조금 빠르게, 가까워지면 부드럽게 천천히
        float smoothFactor = 0.25f;
        float maxStep = 8.5f;

        float yawStep = yawDiff * smoothFactor;
        float pitchStep = pitchDiff * smoothFactor;

        yawStep = Math.max(-maxStep, Math.min(maxStep, yawStep));
        pitchStep = Math.max(-maxStep, Math.min(maxStep, pitchStep));

        // 아주 미세한 사람 손떨림 느낌 추가
        if (Math.abs(yawDiff) > 0.8f || Math.abs(pitchDiff) > 0.8f) {
            yawStep += (RANDOM.nextFloat() - 0.5f) * 0.35f;
            pitchStep += (RANDOM.nextFloat() - 0.5f) * 0.25f;
        }

        client.player.setYRot(currentYaw + yawStep);
        client.player.setXRot(Math.max(-90.0f, Math.min(90.0f, currentPitch + pitchStep)));
    }

    private static void setAttack(Minecraft client, boolean down) {
        if (down && !holdingAttack) {
            client.options.keyAttack.setDown(true);
            holdingAttack = true;
        } else if (!down && holdingAttack) {
            client.options.keyAttack.setDown(false);
            holdingAttack = false;
        }
    }

    private static void setForward(Minecraft client, boolean down) {
        if (down && !holdingForward) {
            client.options.keyUp.setDown(true);
            holdingForward = true;
        } else if (!down && holdingForward) {
            client.options.keyUp.setDown(false);
            holdingForward = false;
        }
    }

    private static void releaseAll(Minecraft client) {
        if (client != null && client.options != null) {
            setAttack(client, false);
            setForward(client, false);
        }
        currentTarget = null;
    }
}
