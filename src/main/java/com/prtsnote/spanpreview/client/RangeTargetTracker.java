package com.prtsnote.spanpreview.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Resolves active range preview targets on the client tick and caches primitive anchor records.
 * The render loop iterates these flat entries without allocating BlockPos or touching Level/NBT.
 */
public final class RangeTargetTracker {
    public enum TargetType {
        BEACON,
        CONDUIT,
        LIGHTNING_ROD,
        SPAWNER
    }

    public static final class RenderEntry {
        public final double anchorX;
        public final double anchorY;
        public final double anchorZ;
        public final int rgb;
        public final float alphaMultiplier;
        public final double fadeStart;
        public final double fadeEnd;
        public final DashGeometry.SegmentMesh mesh;

        public RenderEntry(double anchorX, double anchorY, double anchorZ,
                           int rgb, float alphaMultiplier,
                           double fadeStart, double fadeEnd,
                           DashGeometry.SegmentMesh mesh) {
            this.anchorX = anchorX;
            this.anchorY = anchorY;
            this.anchorZ = anchorZ;
            this.rgb = rgb;
            this.alphaMultiplier = alphaMultiplier;
            this.fadeStart = fadeStart;
            this.fadeEnd = fadeEnd;
            this.mesh = mesh;
        }
    }

    private static final int NEARBY_SCAN_CHUNK_RADIUS = 3; // 48 blocks
    private static final int NEARBY_REFRESH_INTERVAL_TICKS = 10;

    private final GeometryCache geometryCache = new GeometryCache();
    private final List<RenderEntry> entries = new ArrayList<>();
    private final Set<Long> seenPositions = new HashSet<>();
    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();
    private final CompoundTag scratchTag = new CompoundTag();

    private int tickCounter = 0;
    private int lastConfigVersion = -1;
    private int lastPlayerFloorY = Integer.MIN_VALUE;
    private List<RenderEntry> nearbyCache = new ArrayList<>();

    public List<RenderEntry> getEntries() {
        return entries;
    }

    public GeometryCache getGeometryCache() {
        return geometryCache;
    }

    public void resetWorld() {
        entries.clear();
        nearbyCache.clear();
        seenPositions.clear();
        geometryCache.clear();
        tickCounter = 0;
        lastConfigVersion = -1;
    }

    public void onClientTick(Minecraft mc) {
        SpanConfig.Data cfg = SpanConfig.get();
        int cfgVersion = SpanConfig.getVersion();
        geometryCache.syncConfigVersion(cfgVersion);

        entries.clear();
        seenPositions.clear();

        if (mc.level == null || mc.player == null || cfg.mode == SpanConfig.PreviewMode.OFF) {
            nearbyCache.clear();
            return;
        }

        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;

        // 1. Crosshair target (placed block)
        resolveCrosshairTarget(mc, level, player, cfg);

        // 2. Held item preview (placement anchor)
        resolveHeldTarget(mc, level, player, cfg);

        // 3. In ALWAYS_ON mode, also scan nearby loaded BlockEntities (Beacon/Conduit/Spawner)
        int playerFloorY = (int) Math.floor(player.getY());
        if (cfg.mode == SpanConfig.PreviewMode.ALWAYS_ON) {
            if (tickCounter % NEARBY_REFRESH_INTERVAL_TICKS == 0 || lastConfigVersion != cfgVersion || lastPlayerFloorY != playerFloorY) {
                rebuildNearbyBlockEntities(level, player, cfg);
                lastPlayerFloorY = playerFloorY;
            }
            for (RenderEntry entry : nearbyCache) {
                long packed = BlockPos.asLong((int) entry.anchorX, (int) entry.anchorY, (int) entry.anchorZ);
                // Avoid double-drawing entries already added by crosshair/held target
                if (!seenPositions.contains(packed)) {
                    entries.add(entry);
                }
            }
        } else if (!nearbyCache.isEmpty()) {
            nearbyCache.clear();
        }

        lastConfigVersion = cfgVersion;
        tickCounter++;
    }

    private void resolveCrosshairTarget(Minecraft mc, ClientLevel level, LocalPlayer player, SpanConfig.Data cfg) {
        HitResult hit = mc.hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = blockHit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        TargetType type = classifyBlock(state.getBlock());
        if (type == null || !isEnabled(type, cfg)) {
            return;
        }
        long packed = pos.asLong();
        if (!seenPositions.add(packed)) {
            return;
        }
        emitPlacedEntry(level, player, pos, type, cfg, entries);
    }

    private void resolveHeldTarget(Minecraft mc, ClientLevel level, LocalPlayer player, SpanConfig.Data cfg) {
        TargetType heldType = classifyItem(player.getMainHandItem());
        if (heldType == null) {
            heldType = classifyItem(player.getOffhandItem());
        }
        if (heldType == null || !isEnabled(heldType, cfg)) {
            return;
        }

        HitResult hit = mc.hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos hitPos = blockHit.getBlockPos();
        // If already looking directly at a placed block of the same type, prioritize the real placed block
        if (classifyBlock(level.getBlockState(hitPos).getBlock()) == heldType) {
            return;
        }
        BlockState hitState = level.getBlockState(hitPos);
        BlockPos placePos = hitState.canBeReplaced() ? hitPos : hitPos.relative(blockHit.getDirection());
        long packed = placePos.asLong();
        if (!seenPositions.add(packed)) {
            return;
        }
        emitHeldEntry(player, placePos, heldType, cfg, entries);
    }

    private void rebuildNearbyBlockEntities(ClientLevel level, LocalPlayer player, SpanConfig.Data cfg) {
        List<RenderEntry> rebuilt = new ArrayList<>();
        ChunkPos playerChunk = player.chunkPosition();
        for (int dx = -NEARBY_SCAN_CHUNK_RADIUS; dx <= NEARBY_SCAN_CHUNK_RADIUS; dx++) {
            for (int dz = -NEARBY_SCAN_CHUNK_RADIUS; dz <= NEARBY_SCAN_CHUNK_RADIUS; dz++) {
                if (!level.hasChunk(playerChunk.x + dx, playerChunk.z + dz)) {
                    continue;
                }
                LevelChunk chunk = level.getChunk(playerChunk.x + dx, playerChunk.z + dz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos pos = be.getBlockPos();
                    if (be instanceof BeaconBlockEntity && cfg.showBeacon) {
                        emitPlacedEntry(level, player, pos, TargetType.BEACON, cfg, rebuilt);
                    } else if (be instanceof ConduitBlockEntity && cfg.showConduit) {
                        emitPlacedEntry(level, player, pos, TargetType.CONDUIT, cfg, rebuilt);
                    } else if (be instanceof SpawnerBlockEntity && cfg.showSpawner) {
                        emitPlacedEntry(level, player, pos, TargetType.SPAWNER, cfg, rebuilt);
                    }
                }
            }
        }
        nearbyCache = rebuilt;
    }

    private void emitPlacedEntry(ClientLevel level, LocalPlayer player, BlockPos pos,
                                 TargetType type, SpanConfig.Data cfg, List<RenderEntry> out) {
        double x = pos.getX();
        double y = pos.getY();
        double z = pos.getZ();
        switch (type) {
            case BEACON -> {
                int levels = measureBeaconLevel(level, pos);
                boolean beamClear = levels > 0 && isBeaconBeamClear(level, pos);
                boolean active = levels > 0 && beamClear;
                int range = RangeMath.beaconRange(levels > 0 ? levels : 1);
                DashGeometry.SegmentMesh mesh = geometryCache.getBeacon(range, cfg.beaconVerticalExtend, cfg.dashScale);
                out.add(new RenderEntry(
                        x, y, z,
                        active ? SpanPalette.BEACON : SpanPalette.BEACON_INACTIVE,
                        active ? 1.0f : (levels > 0 ? 0.58f : 0.62f),
                        cfg.fadeStart, cfg.fadeEnd,
                        mesh
                ));
            }
            case CONDUIT -> {
                int frames = countConduitFrames(level, pos);
                boolean waterOk = isConduitSurroundedByWater(level, pos);
                int range = RangeMath.conduitRangeFromFrames(frames);
                boolean active = waterOk && range > 0;
                int displayRange = range > 0 ? range : RangeMath.conduitRangeFromTier(RangeMath.CONDUIT_MIN_TIER);
                double fadeStart = Math.max(cfg.fadeStart, displayRange * 0.75);
                double fadeEnd = Math.max(cfg.fadeEnd, displayRange * 1.45);
                out.add(new RenderEntry(
                        x, y, z,
                        SpanPalette.CONDUIT,
                        active ? 1.0f : 0.58f,
                        fadeStart, fadeEnd,
                        geometryCache.getSphere(GeometryCache.KIND_CONDUIT, displayRange, cfg.dashScale, 0.92f)
                ));
                if (cfg.conduitSliceRing && active) {
                    emitConduitSliceRing(player, x, y, z, displayRange, fadeStart, fadeEnd, cfg, out);
                }
                if (cfg.conduitAttackRing && active && frames >= RangeMath.CONDUIT_MAX_FRAMES) {
                    out.add(new RenderEntry(
                            x, y, z,
                            SpanPalette.CONDUIT_ATTACK,
                            0.68f,
                            cfg.fadeStart, cfg.fadeEnd,
                            geometryCache.getHorizontalCircle(RangeMath.CONDUIT_ATTACK_RANGE, 0.5f, cfg.dashScale)
                    ));
                }
            }
            case LIGHTNING_ROD -> emitLightningRod(x, y, z, cfg, 1.0f, out);
            case SPAWNER -> {
                int activation = RangeMath.DEFAULT_SPAWNER_ACTIVATION_RANGE;
                int spawnRange = RangeMath.DEFAULT_SPAWNER_SPAWN_RANGE;
                if (level.getBlockEntity(pos) instanceof SpawnerBlockEntity spawnerBe) {
                    scratchTag.getAllKeys().clear();
                    spawnerBe.getSpawner().save(scratchTag);
                    if (scratchTag.contains("RequiredPlayerRange", Tag.TAG_ANY_NUMERIC)) {
                        int val = scratchTag.getShort("RequiredPlayerRange");
                        if (val > 0 && val <= 128) {
                            activation = val;
                        }
                    }
                    if (scratchTag.contains("SpawnRange", Tag.TAG_ANY_NUMERIC)) {
                        int val = scratchTag.getShort("SpawnRange");
                        if (val > 0 && val <= 32) {
                            spawnRange = val;
                        }
                    }
                }
                double fadeEnd = Math.max(cfg.fadeEnd, activation * 2.5);
                out.add(new RenderEntry(
                        x, y, z,
                        SpanPalette.SPAWNER_ACTIVATION,
                        0.92f,
                        cfg.fadeStart, fadeEnd,
                        geometryCache.getSphere(GeometryCache.KIND_SPAWNER_ACTIVATION, activation, cfg.dashScale, 0.88f)
                ));
                out.add(new RenderEntry(
                        x, y, z,
                        SpanPalette.SPAWNER_SPAWN,
                        0.96f,
                        cfg.fadeStart, fadeEnd,
                        geometryCache.getSpawnerSpawnBox(spawnRange, cfg.dashScale)
                ));
            }
        }
    }

    private void emitHeldEntry(LocalPlayer player, BlockPos pos, TargetType type,
                               SpanConfig.Data cfg, List<RenderEntry> out) {
        double x = pos.getX();
        double y = pos.getY();
        double z = pos.getZ();
        switch (type) {
            case BEACON -> {
                int range = RangeMath.beaconRange(cfg.heldBeaconTier);
                out.add(new RenderEntry(
                        x, y, z,
                        SpanPalette.BEACON,
                        0.85f,
                        cfg.fadeStart, cfg.fadeEnd,
                        geometryCache.getBeacon(range, cfg.beaconVerticalExtend, cfg.dashScale)
                ));
            }
            case CONDUIT -> {
                int range = RangeMath.conduitRangeFromTier(cfg.heldConduitTier);
                double fadeStart = Math.max(cfg.fadeStart, range * 0.75);
                double fadeEnd = Math.max(cfg.fadeEnd, range * 1.45);
                out.add(new RenderEntry(
                        x, y, z,
                        SpanPalette.CONDUIT,
                        0.82f,
                        fadeStart, fadeEnd,
                        geometryCache.getSphere(GeometryCache.KIND_CONDUIT, range, cfg.dashScale, 0.90f)
                ));
                if (cfg.conduitSliceRing) {
                    emitConduitSliceRing(player, x, y, z, range, fadeStart, fadeEnd, cfg, out);
                }
            }
            case LIGHTNING_ROD -> emitLightningRod(x, y, z, cfg, 0.86f, out);
            case SPAWNER -> {
                int act = RangeMath.DEFAULT_SPAWNER_ACTIVATION_RANGE;
                int spawn = RangeMath.DEFAULT_SPAWNER_SPAWN_RANGE;
                out.add(new RenderEntry(
                        x, y, z,
                        SpanPalette.SPAWNER_ACTIVATION,
                        0.82f,
                        cfg.fadeStart, cfg.fadeEnd,
                        geometryCache.getSphere(GeometryCache.KIND_SPAWNER_ACTIVATION, act, cfg.dashScale, 0.88f)
                ));
                out.add(new RenderEntry(
                        x, y, z,
                        SpanPalette.SPAWNER_SPAWN,
                        0.86f,
                        cfg.fadeStart, cfg.fadeEnd,
                        geometryCache.getSpawnerSpawnBox(spawn, cfg.dashScale)
                ));
            }
        }
    }

    private void emitConduitSliceRing(LocalPlayer player, double x, double y, double z,
                                      int radius, double fadeStart, double fadeEnd,
                                      SpanConfig.Data cfg, List<RenderEntry> out) {
        double sliceY = Math.floor(player.getY()) + 0.08;
        double dy = sliceY - (y + 0.5);
        double sliceRadius = RangeMath.sphereSliceRadius(radius, dy);
        if (sliceRadius < 2.0) {
            return;
        }
        // Round slice radius to quarter-blocks inside GeometryCache for stable sharing
        float yOffset = (float) (sliceY - y);
        out.add(new RenderEntry(
                x, y, z,
                SpanPalette.CONDUIT,
                0.62f,
                fadeStart, fadeEnd,
                geometryCache.getHorizontalCircle((float) sliceRadius, yOffset, cfg.dashScale)
        ));
    }

    private void emitLightningRod(double x, double y, double z, SpanConfig.Data cfg,
                                  float alphaMul, List<RenderEntry> out) {
        boolean true128 = cfg.lightningDisplayMode == SpanConfig.LightningDisplayMode.TRUE_128;
        int radius = true128 ? RangeMath.LIGHTNING_ROD_RADIUS : 48;
        double fadeStart = true128 ? Math.max(cfg.fadeStart, 92.0) : cfg.fadeStart;
        double fadeEnd = true128 ? Math.max(cfg.fadeEnd, 180.0) : cfg.fadeEnd;
        out.add(new RenderEntry(
                x, y, z,
                SpanPalette.LIGHTNING_ROD,
                alphaMul,
                fadeStart, fadeEnd,
                geometryCache.getLightningRod(radius, true, cfg.dashScale)
        ));
    }

    /** Matches vanilla BeaconBlockEntity.tick sky clearance check (lightBlock < 15 or bedrock passes). */
    private boolean isBeaconBeamClear(Level level, BlockPos pos) {
        int bx = pos.getX();
        int bz = pos.getZ();
        int maxY = level.getMaxBuildHeight();
        for (int y = pos.getY() + 1; y < maxY; y++) {
            scratchPos.set(bx, y, bz);
            BlockState state = level.getBlockState(scratchPos);
            if (state.getLightBlock(level, scratchPos) >= 15 && !state.is(Blocks.BEDROCK)) {
                return false;
            }
        }
        return true;
    }

    /** Exact vanilla pyramid check (BeaconBlockEntity.updateBase): 1..4 layers of BEACON_BASE_BLOCKS. */
    private int measureBeaconLevel(Level level, BlockPos pos) {
        int levels = 0;
        int bx = pos.getX();
        int by = pos.getY();
        int bz = pos.getZ();
        for (int layer = 1; layer <= RangeMath.BEACON_MAX_TIER; layer++) {
            int y = by - layer;
            if (y < level.getMinBuildHeight()) {
                break;
            }
            boolean valid = true;
            for (int dx = -layer; dx <= layer && valid; dx++) {
                for (int dz = -layer; dz <= layer; dz++) {
                    scratchPos.set(bx + dx, y, bz + dz);
                    if (!level.getBlockState(scratchPos).is(BlockTags.BEACON_BASE_BLOCKS)) {
                        valid = false;
                        break;
                    }
                }
            }
            if (!valid) {
                break;
            }
            levels++;
        }
        return levels;
    }

    /** Exact vanilla 3-orthogonal-ring Conduit frame count (max 42 blocks). */
    private int countConduitFrames(Level level, BlockPos pos) {
        int bx = pos.getX();
        int by = pos.getY();
        int bz = pos.getZ();
        int count = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int ax = Math.abs(dx);
                    int ay = Math.abs(dy);
                    int az = Math.abs(dz);
                    boolean onAxisPlane = (dx == 0 || dy == 0 || dz == 0);
                    boolean onRingEdge = (ax == 2 || ay == 2 || az == 2);
                    if (!onAxisPlane || !onRingEdge) {
                        continue;
                    }
                    scratchPos.set(bx + dx, by + dy, bz + dz);
                    Block block = level.getBlockState(scratchPos).getBlock();
                    if (block == Blocks.PRISMARINE
                            || block == Blocks.PRISMARINE_BRICKS
                            || block == Blocks.SEA_LANTERN
                            || block == Blocks.DARK_PRISMARINE) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private boolean isConduitSurroundedByWater(Level level, BlockPos pos) {
        int bx = pos.getX();
        int by = pos.getY();
        int bz = pos.getZ();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    scratchPos.set(bx + dx, by + dy, bz + dz);
                    if (!level.getFluidState(scratchPos).is(FluidTags.WATER)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public static TargetType classifyItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        Item item = stack.getItem();
        if (item instanceof BlockItem blockItem) {
            return classifyBlock(blockItem.getBlock());
        }
        return null;
    }

    public static TargetType classifyBlock(Block block) {
        if (block == Blocks.BEACON) {
            return TargetType.BEACON;
        }
        if (block == Blocks.CONDUIT) {
            return TargetType.CONDUIT;
        }
        if (block == Blocks.LIGHTNING_ROD) {
            return TargetType.LIGHTNING_ROD;
        }
        if (block == Blocks.SPAWNER) {
            return TargetType.SPAWNER;
        }
        return null;
    }

    private static boolean isEnabled(TargetType type, SpanConfig.Data cfg) {
        return switch (type) {
            case BEACON -> cfg.showBeacon;
            case CONDUIT -> cfg.showConduit;
            case LIGHTNING_ROD -> cfg.showLightningRod;
            case SPAWNER -> cfg.showSpawner;
        };
    }
}
