package com.prtsnote.spanpreview.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Shader-friendly, zero-Mixin two-pass billboarded dashed ribbon renderer.
 *
 * Pass 1 (GREATER_DEPTH_TEST): occluded dashed segments behind terrain/blocks at reduced alpha.
 * Pass 2 (LEQUAL_DEPTH_TEST): visible dashed lines at base alpha drawn cleanly on top.
 *
 * All world coordinates subtract camera position in DOUBLE precision BEFORE casting to float,
 * eliminating jitter/collapse even near world border coordinates.
 * Zero BlockPos allocations happen inside render().
 */
public final class SpanRenderer {
    private static final Matrix4f IDENTITY = new Matrix4f();
    private static RenderType visibleType;
    private static RenderType occludedType;

    private static DashGeometry.SegmentMesh cachedChunkMesh = DashGeometry.SegmentMesh.EMPTY;
    private static int cachedChunkSpan = -1;
    private static int cachedChunkDashBucket = -1;
    private static boolean cachedIncludeSections = false;

    private static RenderType getVisibleType() {
        if (visibleType == null) {
            visibleType = CustomRenderTypes.create("spanpreview_visible", false);
        }
        return visibleType;
    }

    private static RenderType getOccludedType() {
        if (occludedType == null) {
            occludedType = CustomRenderTypes.create("spanpreview_occluded", true);
        }
        return occludedType;
    }

    private static final class CustomRenderTypes extends RenderType {
        private static RenderType create(String name, boolean occluded) {
            return RenderType.create(
                    name,
                    DefaultVertexFormat.POSITION_COLOR,
                    VertexFormat.Mode.QUADS,
                    262144,
                    false,
                    true,
                    RenderType.CompositeState.builder()
                            .setShaderState(POSITION_COLOR_SHADER)
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setDepthTestState(occluded ? GREATER_DEPTH_TEST : LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(COLOR_WRITE)
                            .setCullState(NO_CULL)
                            .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                            .createCompositeState(false)
            );
        }

        private CustomRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode,
                                  int bufferSize, boolean affectsCrumbling, boolean sortOnUpload,
                                  Runnable setupState, Runnable clearState) {
            super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
        }
    }

    private SpanRenderer() {
    }

    public static void render(Matrix4f modelViewMatrix, Camera camera, RangeTargetTracker tracker, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        SpanConfig.Data cfg = SpanConfig.get();
        if (cfg.hideOnF1 && mc.options.hideGui) {
            return;
        }

        List<RangeTargetTracker.RenderEntry> entries = tracker.getEntries();
        boolean drawChunks = cfg.chunkMode != SpanConfig.ChunkMode.OFF;
        if (entries.isEmpty() && !drawChunks) {
            return;
        }

        Vec3 camPos = camera.getPosition();
        double camX = camPos.x;
        double camY = camPos.y;
        double camZ = camPos.z;
        float baseAlpha = cfg.opacity;
        float occludedMul = cfg.occludedAlphaFactor;
        float baseHalfWidth = cfg.lineHalfWidth;

        // Forge 1.21.1 already applies the camera view matrix to RenderSystem before
        // AFTER_TRANSLUCENT_BLOCKS fires, so passing modelViewMatrix here would double-rotate vertices.
        Matrix4f pose = IDENTITY;
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        // Compute chunk boundary anchor coordinates in pure integer math (no BlockPos!)
        double chunkOriginX = 0.0;
        double chunkOriginY = 0.0;
        double chunkOriginZ = 0.0;
        DashGeometry.SegmentMesh chunkMesh = DashGeometry.SegmentMesh.EMPTY;
        if (drawChunks) {
            int cx = Mth.floor(mc.player.getX()) >> 4;
            int cy = Mth.floor(mc.player.getY()) >> 4;
            int cz = Mth.floor(mc.player.getZ()) >> 4;
            chunkOriginX = cx * 16.0;
            chunkOriginY = cy * 16.0;
            chunkOriginZ = cz * 16.0;
            chunkMesh = getOrBuildChunkMesh(cfg);
        }

        // Pass 1: Occluded segments behind blocks (subtle architectural X-ray)
        if (occludedMul > 0.005f) {
            RenderType occ = getOccludedType();
            VertexConsumer vcOcc = bufferSource.getBuffer(occ);
            renderAllEntries(vcOcc, pose, camX, camY, camZ, entries, baseAlpha * occludedMul, baseHalfWidth);
            if (drawChunks) {
                renderChunkOverlay(vcOcc, pose, camX, camY, camZ, chunkOriginX, chunkOriginY, chunkOriginZ,
                        chunkMesh, cfg, baseAlpha * occludedMul * 0.72f, baseHalfWidth * 0.85f);
            }
            bufferSource.endBatch(occ);
        }

        // Pass 2: Visible segments
        RenderType vis = getVisibleType();
        VertexConsumer vcVis = bufferSource.getBuffer(vis);
        renderAllEntries(vcVis, pose, camX, camY, camZ, entries, baseAlpha, baseHalfWidth);
        if (drawChunks) {
            renderChunkOverlay(vcVis, pose, camX, camY, camZ, chunkOriginX, chunkOriginY, chunkOriginZ,
                    chunkMesh, cfg, baseAlpha * 0.80f, baseHalfWidth * 0.85f);
        }
        bufferSource.endBatch(vis);
    }

    private static void renderAllEntries(VertexConsumer vc, Matrix4f pose,
                                         double camX, double camY, double camZ,
                                         List<RangeTargetTracker.RenderEntry> entries,
                                         float globalAlpha, float baseHalfWidth) {
        for (int e = 0, size = entries.size(); e < size; e++) {
            RangeTargetTracker.RenderEntry entry = entries.get(e);
            if (entry.mesh.isEmpty()) {
                continue;
            }
            float r = SpanPalette.red(entry.rgb);
            float g = SpanPalette.green(entry.rgb);
            float b = SpanPalette.blue(entry.rgb);
            float entryAlpha = globalAlpha * entry.alphaMultiplier;
            emitMesh(vc, pose, camX, camY, camZ,
                    entry.anchorX, entry.anchorY, entry.anchorZ,
                    entry.mesh, r, g, b, entryAlpha, baseHalfWidth,
                    entry.fadeStart, entry.fadeEnd);
        }
    }

    private static void renderChunkOverlay(VertexConsumer vc, Matrix4f pose,
                                           double camX, double camY, double camZ,
                                           double ox, double oy, double oz,
                                           DashGeometry.SegmentMesh mesh,
                                           SpanConfig.Data cfg, float alpha, float halfWidth) {
        if (mesh.isEmpty()) {
            return;
        }
        int rgb = cfg.chunkMode == SpanConfig.ChunkMode.CHUNK_AND_SECTION
                ? SpanPalette.SUB_CHUNK
                : SpanPalette.CHUNK;
        float r = SpanPalette.red(rgb);
        float g = SpanPalette.green(rgb);
        float b = SpanPalette.blue(rgb);
        emitMesh(vc, pose, camX, camY, camZ, ox, oy, oz, mesh, r, g, b, alpha, halfWidth, 18.0, Math.max(44.0, cfg.chunkVerticalSpan * 1.9));
    }

    private static DashGeometry.SegmentMesh getOrBuildChunkMesh(SpanConfig.Data cfg) {
        int span = cfg.chunkVerticalSpan;
        int dashBucket = Math.round(cfg.dashScale * 20.0f);
        boolean includeSections = cfg.chunkMode == SpanConfig.ChunkMode.CHUNK_AND_SECTION;
        if (cachedChunkSpan == span && cachedChunkDashBucket == dashBucket && cachedIncludeSections == includeSections && !cachedChunkMesh.isEmpty()) {
            return cachedChunkMesh;
        }

        float dash = 0.65f * cfg.dashScale;
        float gap = 0.42f * cfg.dashScale;
        DashGeometry.Builder b = new DashGeometry.Builder(256);

        // Current 16x16x16 section box (subtle inner edges)
        if (includeSections) {
            b.addDashedBox(0.0f, 0.0f, 0.0f, 16.0f, 16.0f, 16.0f, dash, gap, 0.85f);
            // Delicate mid-grid guides along section floor/ceiling (4-block intervals)
            for (int i = 4; i <= 12; i += 4) {
                b.addDashedLine(i, 0.0f, 0.0f, i, 0.0f, 16.0f, dash * 0.8f, gap * 1.15f, 0.34f);
                b.addDashedLine(0.0f, 0.0f, i, 16.0f, 0.0f, i, dash * 0.8f, gap * 1.15f, 0.34f);
            }
        } else {
            // Clean horizontal rings at current section bottom and top
            b.addDashedHorizontalRect(0.0f, 0.0f, 16.0f, 16.0f, 0.0f, dash, gap, 0.72f);
            b.addDashedHorizontalRect(0.0f, 0.0f, 16.0f, 16.0f, 16.0f, dash, gap, 0.52f);
        }

        // Four vertical chunk corner pillars fading gently upward and downward
        float yTop = 16.0f + span;
        float yBot = -span;
        float[][] corners = {{0, 0}, {16, 0}, {16, 16}, {0, 16}};
        for (float[] c : corners) {
            b.addFadingVerticalLine(c[0], 0.0f, yTop, c[1], 0.88f, 0.0f, dash, gap);
            b.addFadingVerticalLine(c[0], 0.0f, yBot, c[1], 0.88f, 0.0f, dash, gap);
        }

        cachedChunkMesh = b.build();
        cachedChunkSpan = span;
        cachedChunkDashBucket = dashBucket;
        cachedIncludeSections = includeSections;
        return cachedChunkMesh;
    }

    private static void emitMesh(VertexConsumer vc, Matrix4f pose,
                                 double camX, double camY, double camZ,
                                 double originX, double originY, double originZ,
                                 DashGeometry.SegmentMesh mesh,
                                 float r, float g, float b, float baseAlpha,
                                 float baseHalfWidth, double fadeStart, double fadeEnd) {
        double offX = originX - camX;
        double offY = originY - camY;
        double offZ = originZ - camZ;

        float[] data = mesh.data;
        int len = data.length;
        for (int i = 0; i < len; i += DashGeometry.FLOATS_PER_SEGMENT) {
            float x0 = (float) (offX + data[i]);
            float y0 = (float) (offY + data[i + 1]);
            float z0 = (float) (offZ + data[i + 2]);
            float segA0 = data[i + 3];

            float x1 = (float) (offX + data[i + 4]);
            float y1 = (float) (offY + data[i + 5]);
            float z1 = (float) (offZ + data[i + 6]);
            float segA1 = data[i + 7];

            float mx = (x0 + x1) * 0.5f;
            float my = (y0 + y1) * 0.5f;
            float mz = (z0 + z1) * 0.5f;
            double dist = Math.sqrt(mx * mx + my * my + mz * mz);

            float fade = RangeMath.distanceFade(dist, fadeStart, fadeEnd);
            if (fade <= 0.005f) {
                continue;
            }
            float a0 = baseAlpha * segA0 * fade;
            float a1 = baseAlpha * segA1 * fade;
            if (a0 <= 0.005f && a1 <= 0.005f) {
                continue;
            }

            // Camera-facing ribbon vector: side = normalize(dir x (-mid))
            float dx = x1 - x0;
            float dy = y1 - y0;
            float dz = z1 - z0;
            float sx = dy * (-mz) - dz * (-my);
            float sy = dz * (-mx) - dx * (-mz);
            float sz = dx * (-my) - dy * (-mx);
            float sLenSq = sx * sx + sy * sy + sz * sz;
            if (sLenSq < 1e-8f) {
                // Segment points nearly straight at camera: pick stable perpendicular fallback
                sx = 0.0f;
                sy = 1.0f;
                sz = 0.0f;
                sLenSq = 1.0f;
            }
            float invSLen = (float) (1.0 / Math.sqrt(sLenSq));
            float halfWidth = RangeMath.ribbonHalfWidth(baseHalfWidth, dist);
            sx *= invSLen * halfWidth;
            sy *= invSLen * halfWidth;
            sz *= invSLen * halfWidth;

            vc.addVertex(pose, x0 - sx, y0 - sy, z0 - sz).setColor(r, g, b, a0);
            vc.addVertex(pose, x0 + sx, y0 + sy, z0 + sz).setColor(r, g, b, a0);
            vc.addVertex(pose, x1 + sx, y1 + sy, z1 + sz).setColor(r, g, b, a1);
            vc.addVertex(pose, x1 - sx, y1 - sy, z1 - sz).setColor(r, g, b, a1);
        }
    }
}
