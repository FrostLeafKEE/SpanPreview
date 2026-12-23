package com.prtsnote.spanpreview.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.prtsnote.spanpreview.SpanPreviewMod;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.lwjgl.glfw.GLFW;

public final class SpanClientEvents {
    private static final String KEY_CATEGORY = "key.categories." + SpanPreviewMod.MOD_ID;

    public static final KeyMapping KEY_TOGGLE_MODE = new KeyMapping(
            "key." + SpanPreviewMod.MOD_ID + ".toggle_mode",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F7,
            KEY_CATEGORY
    );

    public static final KeyMapping KEY_CYCLE_CHUNK = new KeyMapping(
            "key." + SpanPreviewMod.MOD_ID + ".cycle_chunk",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F9,
            KEY_CATEGORY
    );

    public static final KeyMapping KEY_TIER_DOWN = new KeyMapping(
            "key." + SpanPreviewMod.MOD_ID + ".tier_down",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_BRACKET,
            KEY_CATEGORY
    );

    public static final KeyMapping KEY_TIER_UP = new KeyMapping(
            "key." + SpanPreviewMod.MOD_ID + ".tier_up",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_BRACKET,
            KEY_CATEGORY
    );

    public static final KeyMapping KEY_OPEN_CONFIG = new KeyMapping(
            "key." + SpanPreviewMod.MOD_ID + ".open_config",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            KEY_CATEGORY
    );

    private static final RangeTargetTracker TRACKER = new RangeTargetTracker();

    private SpanClientEvents() {
    }

    public static void init() {
        ModLoadingContext.get().registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new SpanConfigScreen(parent))
        );

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(SpanClientEvents::onRegisterKeyMappings);

        IEventBus forgeBus = MinecraftForge.EVENT_BUS;
        forgeBus.addListener(SpanClientEvents::onClientTick);
        forgeBus.addListener(SpanClientEvents::onRenderLevelStage);
        forgeBus.addListener(SpanClientEvents::onClientLogout);
        forgeBus.addListener(SpanClientEvents::onLevelUnload);
    }

    public static RangeTargetTracker getTracker() {
        return TRACKER;
    }

    private static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(KEY_TOGGLE_MODE);
        event.register(KEY_CYCLE_CHUNK);
        event.register(KEY_TIER_DOWN);
        event.register(KEY_TIER_UP);
        event.register(KEY_OPEN_CONFIG);
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        handleKeybinds(mc);
        TRACKER.onClientTick(mc);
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

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        SpanRenderer.render(event.getPoseStack().last().pose(), event.getCamera(), TRACKER, event.getPartialTick());
    }

    private static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        TRACKER.resetWorld();
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            TRACKER.resetWorld();
        }
    }
}
