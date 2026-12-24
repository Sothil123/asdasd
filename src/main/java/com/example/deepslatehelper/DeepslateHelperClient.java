package com.example.deepslatehelper;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.block.Blocks;

public final class DeepslateHelperClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("deepslate_helper", "main")
    );
    private static KeyMapping toggleKey;
    private static KeyMapping stopKey;
    private static boolean enabled = false;
    private static boolean wasHoldingAttack = false;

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
                releaseAttack(client);
            }
        }
        while (stopKey.consumeClick()) {
            enabled = false;
            releaseAttack(client);
        }

        if (!enabled) {
            return;
        }

        if (client.player == null || client.level == null) {
            releaseAttack(client);
            return;
        }

        boolean shouldMine = false;
        if (client.hitResult instanceof BlockHitResult hit
                && client.hitResult.getType() == HitResult.Type.BLOCK) {
            var state = client.level.getBlockState(hit.getBlockPos());
            shouldMine = state.is(Blocks.COBBLED_DEEPSLATE) || state.is(Blocks.DEEPSLATE);
        }

        if (shouldMine) {
            client.options.keyAttack.setDown(true);
            wasHoldingAttack = true;
        } else if (wasHoldingAttack) {
            releaseAttack(client);
        }
    }

    private static void releaseAttack(Minecraft client) {
        if (client != null && client.options != null && wasHoldingAttack) {
            client.options.keyAttack.setDown(false);
        }
        wasHoldingAttack = false;
    }
}
