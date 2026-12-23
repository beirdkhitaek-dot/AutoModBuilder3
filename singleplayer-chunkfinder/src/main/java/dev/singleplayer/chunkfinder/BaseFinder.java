package dev.singleplayer.chunkfinder;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class BaseFinder {
    public volatile boolean scanEnabled = true;
    public volatile boolean alertsEnabled = true;
    public volatile int scanRadius = 3;
    public volatile int maxY = 96;

    private final Map<ChunkPos, BaseRegion> regions = new ConcurrentHashMap<>();
    private final Map<ChunkPos, Long> regionAnimations = new ConcurrentHashMap<>();
    private final Queue<Text> pendingAlerts = new ConcurrentLinkedQueue<>();
    private final ExecutorService scanner = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Singleplayer-Chunkfinder");
        thread.setDaemon(true);
        return thread;
    });

    private volatile boolean scanning;
    private volatile boolean singleplayerActive;
    private int tickCounter;
    private net.minecraft.client.world.ClientWorld observedWorld;

    public void tick(MinecraftClient client) {
        if (client.world != observedWorld) {
            observedWorld = client.world;
            regions.clear();
            regionAnimations.clear();
            pendingAlerts.clear();
            tickCounter = 0;
        }

        singleplayerActive = client.isInSingleplayer() && client.world != null && client.player != null;
        if (!singleplayerActive || !scanEnabled) {
            regions.clear();
            return;
        }

        Text alert;
        while ((alert = pendingAlerts.poll()) != null) {
            if (alertsEnabled && client.player != null) client.player.sendMessage(alert, false);
        }

        if (++tickCounter < 40 || scanning) return;
        tickCounter = 0;
        scanning = true;

        net.minecraft.client.world.ClientWorld world = client.world;
        BlockPos center = client.player.getBlockPos();
        int radius = scanRadius;
        int highestY = maxY;

        scanner.submit(() -> {
            try {
                Map<ChunkPos, BaseRegion> found = scan(world, center, radius, highestY);
                if (!singleplayerActive || !scanEnabled || observedWorld != world) return;

                long now = System.nanoTime();
                for (Map.Entry<ChunkPos, BaseRegion> entry : found.entrySet()) {
                    BaseRegion previous = regions.get(entry.getKey());
                    if (previous == null) {
                        regionAnimations.put(entry.getKey(), now);
                        if (alertsEnabled) {
                            ChunkPos chunk = entry.getKey();
                            pendingAlerts.add(Text.literal("[Chunkfinder] Underground base candidate at chunk "
                                + chunk.x + ", " + chunk.z + " (" + entry.getValue().evidenceCount + " blocks)"));
                        }
                    }
                }
                regionAnimations.keySet().removeIf(chunk -> !found.containsKey(chunk));
                regions.clear();
                regions.putAll(found);
            } finally {
                scanning = false;
            }
        });
    }

    private Map<ChunkPos, BaseRegion> scan(net.minecraft.client.world.ClientWorld world,
                                           BlockPos center, int radius, int highestY) {
        Map<ChunkPos, BaseRegion> result = new HashMap<>();
        ChunkPos centerChunk = new ChunkPos(center);
        int lowestY = Math.max(-64, world.getBottomY());

        for (int offsetX = -radius; offsetX <= radius; offsetX++) {
            for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
                ChunkPos chunkPos = new ChunkPos(centerChunk.x + offsetX, centerChunk.z + offsetZ);
                WorldChunk chunk = world.getChunkManager().getWorldChunk(chunkPos.x, chunkPos.z);
                if (chunk == null) continue;

                BaseRegion region = new BaseRegion(chunkPos);
                for (int localX = 0; localX < 16; localX++) {
                    for (int localZ = 0; localZ < 16; localZ++) {
                        int worldX = (chunkPos.x << 4) + localX;
                        int worldZ = (chunkPos.z << 4) + localZ;
                        int surfaceY = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, worldX, worldZ);
                        int scanTop = Math.min(highestY, surfaceY - 1);

                        for (int y = lowestY; y <= scanTop; y++) {
                            BlockPos pos = new BlockPos(worldX, y, worldZ);
                            int category = evidenceCategory(chunk.getBlockState(pos).getBlock());
                            if (category != 0) region.addEvidence(pos, category);
                        }
                    }
                }

                if (region.isCandidate()) result.put(chunkPos, region);
            }
        }
        return result;
    }

    private int evidenceCategory(Block block) {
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

    public void render(WorldRenderContext context) {
        if (!singleplayerActive || !scanEnabled || regions.isEmpty()) return;

        MatrixStack matrices = context.matrices();
        Vec3d camera = context.worldState().cameraRenderState.pos;
        VertexConsumerProvider consumers = context.consumers();
        if (consumers == null) return;

        VertexConsumer lines = consumers.getBuffer(RenderLayers.lines());
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        long now = System.nanoTime();

        for (BaseRegion region : regions.values()) {
            Long start = regionAnimations.get(region.chunk);
            float progress = start == null ? 1.0f : Math.min(1.0f, (now - start) / 300_000_000.0f);
            progress = progress * progress * (3.0f - 2.0f * progress);
            double slide = 16.0 * (1.0f - progress);
            drawBox(lines, matrix,
                region.minX - slide, region.minY, region.minZ,
                region.maxX + 1 - slide, region.maxY + 1, region.maxZ + 1,
                0.2f, 1.0f, 0.55f, 0.9f);
        }

        matrices.pop();
    }

    private void drawBox(VertexConsumer consumer, Matrix4f matrix,
                         double x1, double y1, double z1, double x2, double y2, double z2,
                         float red, float green, float blue, float alpha) {
        line(consumer, matrix, x1, y1, z1, x2, y1, z1, red, green, blue, alpha);
        line(consumer, matrix, x2, y1, z1, x2, y1, z2, red, green, blue, alpha);
        line(consumer, matrix, x2, y1, z2, x1, y1, z2, red, green, blue, alpha);
        line(consumer, matrix, x1, y1, z2, x1, y1, z1, red, green, blue, alpha);
        line(consumer, matrix, x1, y2, z1, x2, y2, z1, red, green, blue, alpha);
        line(consumer, matrix, x2, y2, z1, x2, y2, z2, red, green, blue, alpha);
        line(consumer, matrix, x2, y2, z2, x1, y2, z2, red, green, blue, alpha);
        line(consumer, matrix, x1, y2, z2, x1, y2, z1, red, green, blue, alpha);
        line(consumer, matrix, x1, y1, z1, x1, y2, z1, red, green, blue, alpha);
        line(consumer, matrix, x2, y1, z1, x2, y2, z1, red, green, blue, alpha);
        line(consumer, matrix, x2, y1, z2, x2, y2, z2, red, green, blue, alpha);
        line(consumer, matrix, x1, y1, z2, x1, y2, z2, red, green, blue, alpha);
    }

    private void line(VertexConsumer consumer, Matrix4f matrix,
                      double x1, double y1, double z1, double x2, double y2, double z2,
                      float red, float green, float blue, float alpha) {
        consumer.vertex(matrix, (float) x1, (float) y1, (float) z1)
            .color(red, green, blue, alpha).normal(0, 1, 0).lineWidth(1.0f);
        consumer.vertex(matrix, (float) x2, (float) y2, (float) z2)
            .color(red, green, blue, alpha).normal(0, 1, 0).lineWidth(1.0f);
    }

    private static final class BaseRegion {
        private final ChunkPos chunk;
        private int evidenceCount;
        private int categories;
        private int storageCount;
        private int minX = Integer.MAX_VALUE;
        private int minY = Integer.MAX_VALUE;
        private int minZ = Integer.MAX_VALUE;
        private int maxX = Integer.MIN_VALUE;
        private int maxY = Integer.MIN_VALUE;
        private int maxZ = Integer.MIN_VALUE;

        private BaseRegion(ChunkPos chunk) {
            this.chunk = chunk;
        }

        private void addEvidence(BlockPos pos, int category) {
            evidenceCount++;
            categories |= category;
            if (category == 1) storageCount++;
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }

        private boolean isCandidate() {
            boolean multipleTypes = Integer.bitCount(categories) >= 2;
            boolean hasCoreBlock = (categories & (2 | 8)) != 0;
            boolean hasStorageAndLight = storageCount >= 2 && (categories & 4) != 0 && evidenceCount >= 4;
            return evidenceCount >= 3 && multipleTypes && (hasCoreBlock || hasStorageAndLight);
        }
    }
}
