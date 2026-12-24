package com.example.deepslatehelper;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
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
            sendStatus(client, enabled ? "채굴 보조 ON" : "채굴 보조 OFF");
        }
        while (stopKey.consumeClick()) {
            enabled = false;
            sendStatus(client, "채굴 보조 정지");
        }

        if (client.player == null || client.level == null || client.screen != null) {
            releaseAttack(client);
            return;
        }

        boolean shouldMine = false;
        if (enabled && client.hitResult instanceof BlockHitResult hit
                && client.hitResult.getType() == HitResult.Type.BLOCK) {
            shouldMine = client.level.getBlockState(hit.getBlockPos()).is(Blocks.COBBLED_DEEPSLATE);
        }

        // Uses Minecraft's ordinary attack input; it does not send custom packets or bypass server checks.
        client.options.keyAttack.setDown(shouldMine);
        wasHoldingAttack = shouldMine;
    }

    private static void releaseAttack(Minecraft client) {
        if (client != null && client.options != null && wasHoldingAttack) {
            client.options.keyAttack.setDown(false);
        }
        wasHoldingAttack = false;
    }

    private static void sendStatus(Minecraft client, String message) {
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal("[Deepslate Helper] " + message), true);
        }
    }
}
