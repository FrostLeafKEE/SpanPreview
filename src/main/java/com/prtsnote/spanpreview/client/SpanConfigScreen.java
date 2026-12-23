package com.prtsnote.spanpreview.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Zero-dependency native Forge/Vanilla configuration screen accessible from Mods -> SpanPreview -> Config.
 */
public final class SpanConfigScreen extends Screen {
    private static final int COL_WIDTH = 154;
    private static final int ROW_HEIGHT = 24;
    private static final int COL_GAP = 8;

    private final Screen parent;
    private boolean showAdvanced = false;

    public SpanConfigScreen(Screen parent) {
        super(Component.translatable("config.spanpreview.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearWidgets();
        SpanConfig.Data cfg = SpanConfig.get();

        int leftX = this.width / 2 - COL_WIDTH - COL_GAP / 2;
        int rightX = this.width / 2 + COL_GAP / 2;
        int topY = Math.max(28, this.height / 2 - 96);

        if (showAdvanced) {
            initAdvancedPage(cfg, leftX, rightX, topY);
            return;
        }

        // Row 1: Master Mode | Chunk Mode
        addRenderableWidget(CycleButton.<SpanConfig.PreviewMode>builder(m -> Component.translatable(modeKey(m)))
                .withValues(SpanConfig.PreviewMode.values())
                .withInitialValue(cfg.mode)
                .create(leftX, topY, COL_WIDTH, 20, Component.translatable("config.spanpreview.mode"), (btn, val) -> {
                    cfg.mode = val;
                    SpanConfig.notifyChanged();
                }));

        addRenderableWidget(CycleButton.<SpanConfig.ChunkMode>builder(m -> Component.translatable(chunkKey(m)))
                .withValues(SpanConfig.ChunkMode.values())
                .withInitialValue(cfg.chunkMode)
                .create(rightX, topY, COL_WIDTH, 20, Component.translatable("config.spanpreview.chunk_mode"), (btn, val) -> {
                    cfg.chunkMode = val;
                    SpanConfig.notifyChanged();
                }));

        // Row 2: Opacity | Occluded Alpha Factor
        int row2 = topY + ROW_HEIGHT;
        addRenderableWidget(new FloatSlider(leftX, row2, COL_WIDTH, 20, 0.10, 0.95, cfg.opacity,
                v -> Component.translatable("config.spanpreview.opacity", Math.round(v * 100) + "%"),
                v -> {
                    cfg.opacity = v.floatValue();
                    SpanConfig.notifyChanged();
                }));

        addRenderableWidget(new FloatSlider(rightX, row2, COL_WIDTH, 20, 0.0, 0.65, cfg.occludedAlphaFactor,
                v -> Component.translatable("config.spanpreview.occluded", Math.round(v * 100) + "%"),
                v -> {
                    cfg.occludedAlphaFactor = v.floatValue();
                    SpanConfig.notifyChanged();
                }));

        // Row 3: Dash Scale | Line Width
        int row3 = topY + ROW_HEIGHT * 2;
        addRenderableWidget(new FloatSlider(leftX, row3, COL_WIDTH, 20, 0.5, 2.0, cfg.dashScale,
                v -> Component.translatable("config.spanpreview.dash_scale", String.format("%.2fx", v)),
                v -> {
                    cfg.dashScale = v.floatValue();
                    SpanConfig.notifyChanged();
                }));

        addRenderableWidget(new FloatSlider(rightX, row3, COL_WIDTH, 20, 0.012, 0.08, cfg.lineHalfWidth,
                v -> Component.translatable("config.spanpreview.line_width", String.format("%.3f", v)),
                v -> {
                    cfg.lineHalfWidth = v.floatValue();
                    SpanConfig.notifyChanged();
                }));

        // Row 4: Beacon | Conduit toggles
        int row4 = topY + ROW_HEIGHT * 3;
        addRenderableWidget(CycleButton.onOffBuilder(cfg.showBeacon)
                .create(leftX, row4, COL_WIDTH, 20, Component.translatable("config.spanpreview.show_beacon"), (btn, val) -> {
                    cfg.showBeacon = val;
                    SpanConfig.notifyChanged();
                }));

        addRenderableWidget(CycleButton.onOffBuilder(cfg.showConduit)
                .create(rightX, row4, COL_WIDTH, 20, Component.translatable("config.spanpreview.show_conduit"), (btn, val) -> {
                    cfg.showConduit = val;
                    SpanConfig.notifyChanged();
                }));

        // Row 5: Lightning Rod | Spawner toggles
        int row5 = topY + ROW_HEIGHT * 4;
        addRenderableWidget(CycleButton.onOffBuilder(cfg.showLightningRod)
                .create(leftX, row5, COL_WIDTH, 20, Component.translatable("config.spanpreview.show_lightning_rod"), (btn, val) -> {
                    cfg.showLightningRod = val;
                    SpanConfig.notifyChanged();
                }));

        addRenderableWidget(CycleButton.onOffBuilder(cfg.showSpawner)
                .create(rightX, row5, COL_WIDTH, 20, Component.translatable("config.spanpreview.show_spawner"), (btn, val) -> {
                    cfg.showSpawner = val;
                    SpanConfig.notifyChanged();
                }));

        // Row 6: Conduit Slice Ring | Lightning Rod Mode
        int row6 = topY + ROW_HEIGHT * 5;
        addRenderableWidget(CycleButton.onOffBuilder(cfg.conduitSliceRing)
                .create(leftX, row6, COL_WIDTH, 20, Component.translatable("config.spanpreview.conduit_slice"), (btn, val) -> {
                    cfg.conduitSliceRing = val;
                    SpanConfig.notifyChanged();
                }));

        addRenderableWidget(CycleButton.<SpanConfig.LightningDisplayMode>builder(m ->
                        Component.translatable(m == SpanConfig.LightningDisplayMode.TRUE_128
                                ? "config.spanpreview.lightning.true_128"
                                : "config.spanpreview.lightning.local_guide"))
                .withValues(SpanConfig.LightningDisplayMode.values())
                .withInitialValue(cfg.lightningDisplayMode)
                .create(rightX, row6, COL_WIDTH, 20, Component.translatable("config.spanpreview.lightning_mode"), (btn, val) -> {
                    cfg.lightningDisplayMode = val;
                    SpanConfig.notifyChanged();
                }));

        // Row 7: Held Beacon Tier | Held Conduit Range
        int row7 = topY + ROW_HEIGHT * 6;
        addRenderableWidget(new IntSlider(leftX, row7, COL_WIDTH, 20,
                RangeMath.BEACON_MIN_TIER, RangeMath.BEACON_MAX_TIER, cfg.heldBeaconTier,
                v -> Component.translatable("config.spanpreview.beacon_tier", v, RangeMath.beaconRange(v)),
                v -> {
                    cfg.heldBeaconTier = v;
                    SpanConfig.notifyChanged();
                }));

        addRenderableWidget(new IntSlider(rightX, row7, COL_WIDTH, 20,
                RangeMath.CONDUIT_MIN_TIER, RangeMath.CONDUIT_MAX_TIER, cfg.heldConduitTier,
                v -> Component.translatable("config.spanpreview.conduit_tier", RangeMath.conduitRangeFromTier(v)),
                v -> {
                    cfg.heldConduitTier = v;
                    SpanConfig.notifyChanged();
                }));

        // Footer: Advanced | Reset | Done
        int footerY = row7 + ROW_HEIGHT + 8;
        int thirdW = (COL_WIDTH * 2 + COL_GAP - 16) / 3;
        addRenderableWidget(Button.builder(Component.translatable("config.spanpreview.advanced"), btn -> {
            showAdvanced = true;
            init();
        }).bounds(leftX, footerY, thirdW, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("config.spanpreview.reset"), btn -> {
            resetDefaults(cfg);
            SpanConfig.notifyChanged();
            init();
        }).bounds(leftX + thirdW + 8, footerY, thirdW, 20).build());

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, btn -> onClose())
                .bounds(leftX + (thirdW + 8) * 2, footerY, thirdW, 20).build());
    }

    private void initAdvancedPage(SpanConfig.Data cfg, int leftX, int rightX, int topY) {
        // Row 1: Fade Start | Fade End (kept in sync without triggering recursive callbacks)
        final FloatSlider[] fadeEndRef = new FloatSlider[1];
        FloatSlider fadeStartSlider = new FloatSlider(leftX, topY, COL_WIDTH, 20, 8.0, 128.0, cfg.fadeStart,
                v -> Component.translatable("config.spanpreview.fade_start", Math.round(v)),
                v -> {
                    cfg.fadeStart = v.floatValue();
                    if (cfg.fadeEnd < cfg.fadeStart + 8.0f) {
                        cfg.fadeEnd = Math.min(196.0f, cfg.fadeStart + 8.0f);
                        if (fadeEndRef[0] != null) {
                            fadeEndRef[0].syncFromModel(cfg.fadeEnd);
                        }
                    }
                    SpanConfig.notifyChanged();
                });

        FloatSlider fadeEndSlider = new FloatSlider(rightX, topY, COL_WIDTH, 20, 16.0, 196.0, cfg.fadeEnd,
                v -> Component.translatable("config.spanpreview.fade_end", Math.round(v)),
                v -> {
                    float minEnd = Math.min(196.0f, cfg.fadeStart + 8.0f);
                    float clamped = Math.max(minEnd, v.floatValue());
                    cfg.fadeEnd = clamped;
                    if (Math.abs(clamped - v.floatValue()) > 1e-3f && fadeEndRef[0] != null) {
                        fadeEndRef[0].syncFromModel(clamped);
                    }
                    SpanConfig.notifyChanged();
                });
        fadeEndRef[0] = fadeEndSlider;

        addRenderableWidget(fadeStartSlider);
        addRenderableWidget(fadeEndSlider);

        // Row 2: Beacon Vertical Extend | Chunk Vertical Span
        int row2 = topY + ROW_HEIGHT;
        addRenderableWidget(new IntSlider(leftX, row2, COL_WIDTH, 20, 0, 64, cfg.beaconVerticalExtend,
                v -> Component.translatable("config.spanpreview.beacon_vertical", v),
                v -> {
                    cfg.beaconVerticalExtend = v;
                    SpanConfig.notifyChanged();
                }));

        addRenderableWidget(new IntSlider(rightX, row2, COL_WIDTH, 20, 8, 64, cfg.chunkVerticalSpan,
                v -> Component.translatable("config.spanpreview.chunk_vertical", v),
                v -> {
                    cfg.chunkVerticalSpan = v;
                    SpanConfig.notifyChanged();
                }));

        // Row 3: Conduit Attack Ring | Hide on F1
        int row3 = topY + ROW_HEIGHT * 2;
        addRenderableWidget(CycleButton.onOffBuilder(cfg.conduitAttackRing)
                .create(leftX, row3, COL_WIDTH, 20, Component.translatable("config.spanpreview.conduit_attack"), (btn, val) -> {
                    cfg.conduitAttackRing = val;
                    SpanConfig.notifyChanged();
                }));

        addRenderableWidget(CycleButton.onOffBuilder(cfg.hideOnF1)
                .create(rightX, row3, COL_WIDTH, 20, Component.translatable("config.spanpreview.hide_f1"), (btn, val) -> {
                    cfg.hideOnF1 = val;
                    SpanConfig.notifyChanged();
                }));

        // Footer: Back | Reset | Done
        int footerY = topY + ROW_HEIGHT * 7 + 8;
        int thirdW = (COL_WIDTH * 2 + COL_GAP - 16) / 3;
        addRenderableWidget(Button.builder(Component.translatable("config.spanpreview.back"), btn -> {
            showAdvanced = false;
            init();
        }).bounds(leftX, footerY, thirdW, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("config.spanpreview.reset"), btn -> {
            resetDefaults(cfg);
            SpanConfig.notifyChanged();
            init();
        }).bounds(leftX + thirdW + 8, footerY, thirdW, 20).build());

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, btn -> onClose())
                .bounds(leftX + (thirdW + 8) * 2, footerY, thirdW, 20).build());
    }

    private static void resetDefaults(SpanConfig.Data cfg) {
        SpanConfig.Data d = new SpanConfig.Data();
        cfg.mode = d.mode;
        cfg.chunkMode = d.chunkMode;
        cfg.opacity = d.opacity;
        cfg.occludedAlphaFactor = d.occludedAlphaFactor;
        cfg.fadeStart = d.fadeStart;
        cfg.fadeEnd = d.fadeEnd;
        cfg.dashScale = d.dashScale;
        cfg.lineHalfWidth = d.lineHalfWidth;
        cfg.showBeacon = d.showBeacon;
        cfg.showConduit = d.showConduit;
        cfg.showLightningRod = d.showLightningRod;
        cfg.showSpawner = d.showSpawner;
        cfg.beaconVerticalExtend = d.beaconVerticalExtend;
        cfg.conduitSliceRing = d.conduitSliceRing;
        cfg.conduitAttackRing = d.conduitAttackRing;
        cfg.lightningDisplayMode = d.lightningDisplayMode;
        cfg.heldBeaconTier = d.heldBeaconTier;
        cfg.heldConduitTier = d.heldConduitTier;
        cfg.chunkVerticalSpan = d.chunkVerticalSpan;
        cfg.hideOnF1 = d.hideOnF1;
    }

    @Override
    public void onClose() {
        SpanConfig.markModifiedAndSave();
        if (this.minecraft != null) {
            this.minecraft.setScreen(parent);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFF);
    }

    private static String modeKey(SpanConfig.PreviewMode mode) {
        return switch (mode) {
            case AUTO -> "config.spanpreview.mode.auto";
            case ALWAYS_ON -> "config.spanpreview.mode.always_on";
            case OFF -> "config.spanpreview.mode.off";
        };
    }

    private static String chunkKey(SpanConfig.ChunkMode mode) {
        return switch (mode) {
            case OFF -> "config.spanpreview.chunk.off";
            case CHUNK -> "config.spanpreview.chunk.only";
            case CHUNK_AND_SECTION -> "config.spanpreview.chunk.section";
        };
    }

    private static final class FloatSlider extends AbstractSliderButton {
        private final double min;
        private final double max;
        private final Function<Double, Component> labelFactory;
        private final Consumer<Double> onChange;

        FloatSlider(int x, int y, int width, int height, double min, double max, double initial,
                    Function<Double, Component> labelFactory, Consumer<Double> onChange) {
            super(x, y, width, height, Component.empty(), (initial - min) / (max - min));
            this.min = min;
            this.max = max;
            this.labelFactory = labelFactory;
            this.onChange = onChange;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(labelFactory.apply(min + value * (max - min)));
        }

        @Override
        protected void applyValue() {
            onChange.accept(min + value * (max - min));
        }

        /** Updates normalized knob position and label from clamped model value without re-firing onChange. */
        void syncFromModel(double modelValue) {
            double clamped = Math.max(min, Math.min(max, modelValue));
            this.value = (clamped - min) / (max - min);
            updateMessage();
        }
    }

    private static final class IntSlider extends AbstractSliderButton {
        private final int min;
        private final int max;
        private final Function<Integer, Component> labelFactory;
        private final Consumer<Integer> onChange;

        IntSlider(int x, int y, int width, int height, int min, int max, int initial,
                  Function<Integer, Component> labelFactory, Consumer<Integer> onChange) {
            super(x, y, width, height, Component.empty(), (initial - min) / (double) Math.max(1, max - min));
            this.min = min;
            this.max = max;
            this.labelFactory = labelFactory;
            this.onChange = onChange;
            updateMessage();
        }

        private int currentInt() {
            return Math.max(min, Math.min(max, (int) Math.round(min + value * (max - min))));
        }

        @Override
        protected void updateMessage() {
            setMessage(labelFactory.apply(currentInt()));
        }

        @Override
        protected void applyValue() {
            onChange.accept(currentInt());
        }
    }
}
