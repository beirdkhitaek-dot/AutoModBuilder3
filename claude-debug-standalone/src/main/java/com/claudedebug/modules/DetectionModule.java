package com.claudedebug.modules;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.text.Text;
import org.joml.Matrix4f;

import java.util.*;
import java.util.concurrent.*;

/**
 * Core detection logic – independent of any client framework.
 */
public class DetectionModule {

    // Settings (toggled from GUI)
    public volatile boolean detectGlass = true;
    public volatile boolean detectPlayers = true;
    public volatile boolean detectActivity = true;
    public volatile boolean detectAmethyst = true;
    public volatile boolean detectGrass = true;
    public volatile boolean detectUndergroundBases = true;
    public volatile boolean alertsEnabled = true;
    public volatile boolean singleLayer = true;
    public volatile String worldSeed = "";

    public int renderY = -20;
    public int scanRadius = 4;
    public int scanInterval = 40;
    public int minY = -64;
    public int maxY = 96;
    public int playerMaxY = 0;

    // Internal
    private final Map<ChunkPos, Region> regions = new ConcurrentHashMap<>();
    private final Map<ChunkPos, Long> regionAnimations = new ConcurrentHashMap<>();
    private final Queue<Text> pendingAlerts = new ConcurrentLinkedQueue<>();
    private final ExecutorService scanner = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ClaudeDebug-Scanner");
        t.setDaemon(true);
        return t;
    });
    private int tickCounter = 0;
    private volatile boolean scanning = false;
    private volatile boolean renderingDisabled = false;

    public void onTick(MinecraftClient client) {
        Text alert;
        while ((alert = pendingAlerts.poll()) != null) {
            if (alertsEnabled && client.player != null) client.player.sendMessage(alert, false);
        }

        tickCounter++;
        if (tickCounter < scanInterval) return;
        tickCounter = 0;

        if (scanning || client.player == null || client.world == null) return;
        scanning = true;

        final BlockPos center = client.player.getBlockPos();
        final int radius = this.scanRadius;

        scanner.submit(() -> {
            try {
                Map<ChunkPos, Region> found = scan(client, center, radius);
                long now = System.nanoTime();
                for (ChunkPos chunk : found.keySet()) {
                    if (!regions.containsKey(chunk)) regionAnimations.put(chunk, now);
                    Region updated = found.get(chunk);
                    Region previous = regions.get(chunk);
                    if (alertsEnabled && hasNewFind(updated, previous)) {
                        String kinds = (updated.baseDetected ? "underground base candidate" : "")
                            + (updated.amethystDetected ? (updated.baseDetected ? " and amethyst" : "amethyst") : "");
                        String seedNote = worldSeed.isBlank() ? "" : " | seed " + worldSeed;
                        pendingAlerts.add(Text.literal("[Claude Debug] Found " + kinds + " near chunk "
                            + chunk.x + ", " + chunk.z + seedNote));
                    }
                }
                regionAnimations.keySet().removeIf(chunk -> !found.containsKey(chunk));
                regions.clear();
                regions.putAll(found);
            } catch (Exception ignored) {
            } finally {
                scanning = false;
            }
        });
    }

    private Map<ChunkPos, Region> scan(MinecraftClient client, BlockPos center, int chunkRadius) {
        Map<ChunkPos, Region> result = new HashMap<>();
        ChunkPos centerChunk = new ChunkPos(center);

        for (int cx = -chunkRadius; cx <= chunkRadius; cx++) {
            for (int cz = -chunkRadius; cz <= chunkRadius; cz++) {
                ChunkPos cp = new ChunkPos(centerChunk.x + cx, centerChunk.z + cz);
                WorldChunk chunk = client.world.getChunkManager().getWorldChunk(cp.x, cp.z);
                if (chunk == null) continue;

                Region region = analyzeChunk(client, chunk, cp);
                if (region != null && region.count > 0) {
                    result.put(cp, region);
                }
            }
        }

        // Players
        if (detectPlayers) {
            for (PlayerEntity player : client.world.getPlayers()) {
                if (player == client.player) continue;
                if (player.isSpectator()) continue;

                if (player.getY() <= playerMaxY) {
                    ChunkPos cp = new ChunkPos(player.getBlockPos());
                    Region region = result.computeIfAbsent(cp, Region::new);
                    region.addPlayer(player);
                    region.count += 25;
                    region.priority = true;
                }
            }
        }

        return result;
    }

    private Region analyzeChunk(MinecraftClient client, WorldChunk chunk, ChunkPos cp) {
        Region region = new Region(cp);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int worldX = (cp.x << 4) + x;
                int worldZ = (cp.z << 4) + z;
                int surfaceY = client.world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                    worldX, worldZ);
                for (int y = minY; y <= maxY; y++) {
                    BlockPos pos = new BlockPos(worldX, y, worldZ);
                    Block block = chunk.getBlockState(pos).getBlock();

                    if (detectGlass && y < 0 && isGlass(block)) {
                        region.add(pos);
                    }
                    if (detectGrass && isGrass(block) && y < 40) {
                        region.add(pos);
                    }
                    if (detectActivity && y < surfaceY && isActivity(block)) {
                        region.add(pos);
                        region.count += 2;
                    }
                    if (detectUndergroundBases && y < surfaceY) {
                        int category = baseEvidenceCategory(block);
                        if (category != 0) region.addBaseEvidence(pos, category);
                    }
                    if (detectAmethyst && isAmethyst(block)) {
                        region.add(pos);
                        region.count += 5;
                        region.amethystDetected = true;
                    }
                }

            }
        }
        region.baseDetected = region.isBaseCandidate();
        return region.count > 0 ? region : null;
    }

    private int baseEvidenceCategory(Block block) {
        if (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST || block == Blocks.BARREL
            || block == Blocks.ENDER_CHEST || block == Blocks.SHULKER_BOX) return 1;
        if (block == Blocks.CRAFTING_TABLE || block == Blocks.FURNACE || block == Blocks.BLAST_FURNACE
            || block == Blocks.SMOKER || block == Blocks.ENCHANTING_TABLE || block == Blocks.ANVIL
            || block == Blocks.CHIPPED_ANVIL || block == Blocks.DAMAGED_ANVIL) return 2;
        if (block == Blocks.TORCH || block == Blocks.WALL_TORCH || block == Blocks.SOUL_TORCH
            || block == Blocks.SOUL_WALL_TORCH || block == Blocks.LANTERN || block == Blocks.SOUL_LANTERN)
            return 4;
        if (block.getDefaultState().isIn(BlockTags.BEDS) || block.getDefaultState().isIn(BlockTags.DOORS)
            || block.getDefaultState().isIn(BlockTags.SIGNS)
            || block.getDefaultState().isIn(BlockTags.WALL_SIGNS)) return 8;
        return 0;
    }

    private boolean hasNewFind(Region current, Region previous) {
        return (current.baseDetected && (previous == null || !previous.baseDetected))
            || (current.amethystDetected && (previous == null || !previous.amethystDetected));
    }

    public void onRender(WorldRenderContext context) {
        if (renderingDisabled || regions.isEmpty()) return;

        MatrixStack matrices = context.matrices();
        Vec3d cam = context.worldState().cameraRenderState.pos;
        VertexConsumerProvider consumers = context.consumers();
        if (consumers == null) return;

        VertexConsumer lines = consumers.getBuffer(RenderLayers.lines());

        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        long now = System.nanoTime();

        for (Region region : regions.values()) {
            Long animationStart = regionAnimations.get(region.chunk);
            float progress = animationStart == null ? 1.0f
                : Math.min(1.0f, (now - animationStart) / 300_000_000.0f);
            progress = progress * progress * (3.0f - 2.0f * progress);
            double slideOffset = 16.0 * (1.0f - progress);
            float r = region.priority ? 1.0f : region.baseDetected ? 0.2f : 0.7f;
            float g = region.priority ? 0.2f : region.baseDetected ? 1.0f : 0.3f;
            float b = region.priority ? 0.2f : region.baseDetected ? 0.55f : 1.0f;
            float a = 0.8f;

            double y1, y2;
            if (singleLayer) {
                y1 = renderY;
                y2 = renderY + 0.15;
            } else {
                y1 = region.minY;
                y2 = region.maxY + 1;
            }

            // Simple box outline
            drawBox(lines, matrix,
                region.minX - slideOffset, y1, region.minZ,
                region.maxX + 1 - slideOffset, y2, region.maxZ + 1,
                r, g, b, a);
        }

        matrices.pop();
    }

    public void disableRendering() {
        renderingDisabled = true;
    }

    private void drawBox(VertexConsumer consumer, Matrix4f matrix,
                         double x1, double y1, double z1,
                         double x2, double y2, double z2,
                         float r, float g, float b, float a) {
        // Bottom
        line(consumer, matrix, x1, y1, z1, x2, y1, z1, r, g, b, a);
        line(consumer, matrix, x2, y1, z1, x2, y1, z2, r, g, b, a);
        line(consumer, matrix, x2, y1, z2, x1, y1, z2, r, g, b, a);
        line(consumer, matrix, x1, y1, z2, x1, y1, z1, r, g, b, a);
        // Top
        line(consumer, matrix, x1, y2, z1, x2, y2, z1, r, g, b, a);
        line(consumer, matrix, x2, y2, z1, x2, y2, z2, r, g, b, a);
        line(consumer, matrix, x2, y2, z2, x1, y2, z2, r, g, b, a);
        line(consumer, matrix, x1, y2, z2, x1, y2, z1, r, g, b, a);
        // Verticals
        line(consumer, matrix, x1, y1, z1, x1, y2, z1, r, g, b, a);
        line(consumer, matrix, x2, y1, z1, x2, y2, z1, r, g, b, a);
        line(consumer, matrix, x2, y1, z2, x2, y2, z2, r, g, b, a);
        line(consumer, matrix, x1, y1, z2, x1, y2, z2, r, g, b, a);
    }

    private void line(VertexConsumer c, Matrix4f m,
                      double x1, double y1, double z1,
                      double x2, double y2, double z2,
                      float r, float g, float b, float a) {
        c.vertex(m, (float) x1, (float) y1, (float) z1)
            .color(r, g, b, a)
            .normal(0, 1, 0)
            .lineWidth(1.0f);
        c.vertex(m, (float) x2, (float) y2, (float) z2)
            .color(r, g, b, a)
            .normal(0, 1, 0)
            .lineWidth(1.0f);
    }

    // Block helpers
    private boolean isGlass(Block b) {
        return b == Blocks.GLASS || b == Blocks.TINTED_GLASS
            || b.toString().contains("stained_glass");
    }

    private boolean isGrass(Block b) {
        return b == Blocks.GRASS_BLOCK || b == Blocks.SHORT_GRASS
            || b == Blocks.TALL_GRASS || b == Blocks.FERN
            || b == Blocks.LARGE_FERN || b == Blocks.MOSS_BLOCK;
    }

    private boolean isActivity(Block b) {
        return b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST
            || b == Blocks.BARREL || b == Blocks.ENDER_CHEST
            || b == Blocks.SHULKER_BOX
            || b == Blocks.CRAFTING_TABLE || b == Blocks.FURNACE
            || b == Blocks.BLAST_FURNACE || b == Blocks.SMOKER
            || b == Blocks.TORCH || b == Blocks.WALL_TORCH
            || b == Blocks.SOUL_TORCH || b == Blocks.LANTERN
            || b == Blocks.ENCHANTING_TABLE || b == Blocks.ANVIL
            || b == Blocks.HOPPER || b == Blocks.DROPPER;
    }

    private boolean isAmethyst(Block b) {
        return b == Blocks.AMETHYST_BLOCK || b == Blocks.BUDDING_AMETHYST
            || b == Blocks.AMETHYST_CLUSTER
            || b == Blocks.SMALL_AMETHYST_BUD || b == Blocks.MEDIUM_AMETHYST_BUD
            || b == Blocks.LARGE_AMETHYST_BUD;
    }

    private static class Region {
        final ChunkPos chunk;
        int count;
        int baseEvidence;
        int baseCategories;
        int storageEvidence;
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        boolean priority = false;
        boolean baseDetected = false;
        boolean amethystDetected = false;

        Region(ChunkPos chunk) {
            this.chunk = chunk;
        }

        void add(BlockPos pos) {
            count++;
            minX = Math.min(minX, pos.getX());
            maxX = Math.max(maxX, pos.getX());
            minY = Math.min(minY, pos.getY());
            maxY = Math.max(maxY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxZ = Math.max(maxZ, pos.getZ());
        }

        void addBaseEvidence(BlockPos pos, int category) {
            add(pos);
            baseEvidence++;
            baseCategories |= category;
            if (category == 1) storageEvidence++;
        }

        boolean isBaseCandidate() {
            boolean infrastructureCluster = baseEvidence >= 3 && Integer.bitCount(baseCategories) >= 2;
            boolean hasStrongEvidence = (baseCategories & (2 | 8)) != 0;
            boolean hasStorageAndLighting = storageEvidence >= 2 && (baseCategories & 4) != 0
                && baseEvidence >= 4;
            return infrastructureCluster && (hasStrongEvidence || hasStorageAndLighting);
        }

        void addPlayer(PlayerEntity player) {
            BlockPos p = player.getBlockPos();
            add(p);
            add(p.add(2, 0, 2));
            add(p.add(-2, 0, -2));
        }
    }
}