package com.prtsnote.spanpreview.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.prtsnote.spanpreview.SpanPreviewMod;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class SpanClientEvents {
    private static final String KEY_CATEGORY = "key.categories." + SpanPreviewMod.MOD_ID;

    public static final KeyMapping KEY_TOGGLE_MODE = new KeyMapping(
            "key." + SpanPreviewMod.MOD_ID + ".toggle_mode",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F7,
            KEY_CATEGORY
    );

    public static final KeyMapping KEY_CYCLE_CHUNK = new KeyMapping(
            "key." + SpanPreviewMod.MOD_ID + ".cycle_chunk",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F9,
            KEY_CATEGORY
    );

    public static final KeyMapping KEY_TIER_DOWN = new KeyMapping(
            "key." + SpanPreviewMod.MOD_ID + ".tier_down",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_BRACKET,
            KEY_CATEGORY
    );

    public static final KeyMapping KEY_TIER_UP = new KeyMapping(
            "key." + SpanPreviewMod.MOD_ID + ".tier_up",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_BRACKET,
            KEY_CATEGORY
    );

    public static final KeyMapping KEY_OPEN_CONFIG = new KeyMapping(
            "key." + SpanPreviewMod.MOD_ID + ".open_config",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            KEY_CATEGORY
    );

    private static final RangeTargetTracker TRACKER = new RangeTargetTracker();

    private SpanClientEvents() {
    }

    public static void init() {
        KeyBindingHelper.registerKeyBinding(KEY_TOGGLE_MODE);
        KeyBindingHelper.registerKeyBinding(KEY_CYCLE_CHUNK);
        KeyBindingHelper.registerKeyBinding(KEY_TIER_DOWN);
        KeyBindingHelper.registerKeyBinding(KEY_TIER_UP);
        KeyBindingHelper.registerKeyBinding(KEY_OPEN_CONFIG);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            handleKeybinds(client);
            TRACKER.onClientTick(client);
        });

        WorldRenderEvents.AFTER_TRANSLUCENT.register(context ->
                SpanRenderer.render(
                        context.matrixStack().last().pose(),
                        context.camera(),
                        TRACKER,
                        context.tickCounter().getGameTimeDeltaPartialTick(false)
                ));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> TRACKER.resetWorld());
    }

    public static RangeTargetTracker getTracker() {
        return TRACKER;
    }

    private static void handleKeybinds(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null) {
            return;
        }

        while (KEY_OPEN_CONFIG.consumeClick()) {
            mc.setScreen(new SpanConfigScreen(null));
        }

        while (KEY_TOGGLE_MODE.consumeClick()) {
            SpanConfig.PreviewMode next = SpanConfig.cycleMode();
            String key = (next == SpanConfig.PreviewMode.OFF && SpanConfig.get().chunkMode != SpanConfig.ChunkMode.OFF)
                    ? "message.spanpreview.mode.off_chunk_active"
                    : next.translationKey();
            mc.player.displayClientMessage(Component.translatable(key), true);
        }

        while (KEY_CYCLE_CHUNK.consumeClick()) {
            SpanConfig.ChunkMode next = SpanConfig.cycleChunkMode();
            mc.player.displayClientMessage(Component.translatable(next.translationKey()), true);
        }

        while (KEY_TIER_DOWN.consumeClick()) {
            adjustHeldTier(mc, -1);
        }

        while (KEY_TIER_UP.consumeClick()) {
            adjustHeldTier(mc, 1);
        }
    }

    private static void adjustHeldTier(Minecraft mc, int delta) {
        if (mc.player == null) {
            return;
        }
        SpanConfig.Data cfg = SpanConfig.get();
        RangeTargetTracker.TargetType held = RangeTargetTracker.classifyItem(mc.player.getMainHandItem());
        if (held == null) {
            held = RangeTargetTracker.classifyItem(mc.player.getOffhandItem());
        }

        if (held == RangeTargetTracker.TargetType.CONDUIT) {
            int next = RangeMath.clampInt(cfg.heldConduitTier + delta, RangeMath.CONDUIT_MIN_TIER, RangeMath.CONDUIT_MAX_TIER);
            if (next != cfg.heldConduitTier) {
                cfg.heldConduitTier = next;
                SpanConfig.markModifiedAndSave();
            }
            mc.player.displayClientMessage(
                    Component.translatable("message.spanpreview.tier.conduit", RangeMath.conduitRangeFromTier(cfg.heldConduitTier)),
                    true
            );
            return;
        }

        if (held == RangeTargetTracker.TargetType.BEACON) {
            int next = RangeMath.clampInt(cfg.heldBeaconTier + delta, RangeMath.BEACON_MIN_TIER, RangeMath.BEACON_MAX_TIER);
            if (next != cfg.heldBeaconTier) {
                cfg.heldBeaconTier = next;
                SpanConfig.markModifiedAndSave();
            }
            mc.player.displayClientMessage(
                    Component.translatable("message.spanpreview.tier.beacon", cfg.heldBeaconTier, RangeMath.beaconRange(cfg.heldBeaconTier)),
                    true
            );
        }
    }
}
