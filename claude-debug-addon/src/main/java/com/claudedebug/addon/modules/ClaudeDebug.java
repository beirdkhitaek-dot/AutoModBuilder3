package com.claudedebug.addon.modules;

import com.claudedebug.addon.ClaudeDebugAddon;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.text.Text;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

import java.util.*;
import java.util.concurrent.*;

public class ClaudeDebug extends Module {

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgDetect = settings.createGroup("Detection");
    private final SettingGroup sgPlayers = settings.createGroup("Players / Activity");
    private final SettingGroup sgGeode = settings.createGroup("Amethyst / Seed");
    private final SettingGroup sgRender = settings.createGroup("Render");
    private final SettingGroup sgPerf = settings.createGroup("Performance");

    // Detection
    private final Setting<Boolean> detectGlass = sgDetect.add(new BoolSetting.Builder()
        .name("hidden-glass-below-y0")
        .description("Detect glass / tinted glass below Y=0")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> detectLightLeaks = sgDetect.add(new BoolSetting.Builder()
        .name("leaked-light")
        .description("Detect abnormal light sources deep underground")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> detectUndergroundGrass = sgDetect.add(new BoolSetting.Builder()
        .name("underground-grass")
        .description("Detect grass / vegetation blocks underground")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> detectUndergroundBases = sgDetect.add(new BoolSetting.Builder()
        .name("underground-bases")
        .description("Detect clusters of player infrastructure below the surface")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> detectionAlerts = sgDetect.add(new BoolSetting.Builder()
        .name("detection-alerts")
        .description("Send a chat alert when a new base candidate or amethyst region is found")
        .defaultValue(true)
        .build());

    private final Setting<Integer> minY = sgDetect.add(new IntSetting.Builder()
        .name("scan-min-y")
        .description("Lowest Y to scan")
        .defaultValue(-64)
        .range(-64, 0)
        .sliderRange(-64, 0)
        .build());

    private final Setting<Integer> maxY = sgDetect.add(new IntSetting.Builder()
        .name("scan-max-y")
        .description("Highest Y to scan")
        .defaultValue(96)
        .range(-64, 320)
        .sliderRange(-64, 128)
        .build());

    private final Setting<Integer> mergeThreshold = sgDetect.add(new IntSetting.Builder()
        .name("merge-threshold")
        .description("If a chunk has this many detections, treat as dense and merge neighbors")
        .defaultValue(12)
        .range(3, 100)
        .sliderRange(5, 40)
        .build());

    // Players
    private final Setting<Boolean> detectPlayers = sgPlayers.add(new BoolSetting.Builder()
        .name("underground-players")
        .description("Detect other players who are underground")
        .defaultValue(true)
        .build());

    private final Setting<Integer> playerMaxY = sgPlayers.add(new IntSetting.Builder()
        .name("player-max-y")
        .description("Only flag players at or below this Y")
        .defaultValue(0)
        .range(-64, 64)
        .sliderRange(-64, 32)
        .build());

    private final Setting<Boolean> highlightPlayerChunks = sgPlayers.add(new BoolSetting.Builder()
        .name("highlight-player-chunks")
        .description("Mark the chunk of an underground player as high priority")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> detectActivitySigns = sgPlayers.add(new BoolSetting.Builder()
        .name("activity-signs")
        .description("Flag common player blocks underground (chests, furnaces, torches, etc.)")
        .defaultValue(true)
        .build());

    // Geode
    private final Setting<Boolean> useSeedGeode = sgGeode.add(new BoolSetting.Builder()
        .name("amethyst-geode-scan")
        .description("Scan loaded chunks for amethyst clusters / budding amethyst")
        .defaultValue(true)
        .build());

    private final Setting<String> worldSeed = sgGeode.add(new StringSetting.Builder()
        .name("world-seed")
        .description("Optional seed reference; scans real blocks in loaded chunks only")
        .defaultValue("")
        .build());

    // Render
    private final Setting<Integer> renderY = sgRender.add(new IntSetting.Builder()
        .name("render-y-level")
        .description("Y height for the single-layer overlay")
        .defaultValue(-20)
        .range(-64, 64)
        .sliderRange(-64, 32)
        .build());

    private final Setting<Boolean> singleLayer = sgRender.add(new BoolSetting.Builder()
        .name("single-layer-render")
        .description("Render as flat single-layer slice")
        .defaultValue(true)
        .build());

    private final Setting<SettingColor> color = sgRender.add(new ColorSetting.Builder()
        .name("color")
        .description("Normal detection color")
        .defaultValue(new SettingColor(180, 80, 255, 120))
        .build());

    private final Setting<SettingColor> playerColor = sgRender.add(new ColorSetting.Builder()
        .name("player-color")
        .description("Color when a real player is detected")
        .defaultValue(new SettingColor(255, 50, 50, 160))
        .build());

    private final Setting<SettingColor> baseColor = sgRender.add(new ColorSetting.Builder()
        .name("base-color")
        .description("Overlay color for underground base candidates")
        .defaultValue(new SettingColor(50, 240, 170, 140))
        .build());

    private final Setting<Boolean> fill = sgRender.add(new BoolSetting.Builder()
        .name("fill")
        .defaultValue(true)
        .build());

    // Performance
    private final Setting<Integer> scanRadius = sgPerf.add(new IntSetting.Builder()
        .name("scan-chunk-radius")
        .description("Horizontal chunk radius to scan")
        .defaultValue(4)
        .range(1, 10)
        .sliderRange(1, 8)
        .build());

    private final Setting<Integer> scanInterval = sgPerf.add(new IntSetting.Builder()
        .name("scan-interval-ticks")
        .description("How often to re-scan (higher = less stutter)")
        .defaultValue(40)
        .range(10, 200)
        .sliderRange(20, 100)
        .build());

    // State
    private final Map<ChunkPos, DetectionRegion> regions = new ConcurrentHashMap<>();
    private final Map<ChunkPos, Long> regionAnimations = new ConcurrentHashMap<>();
    private final Queue<Text> pendingAlerts = new ConcurrentLinkedQueue<>();
    private final ExecutorService scanner = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ClaudeDebug-Scanner");
        t.setDaemon(true);
        return t;
    });
    private int tickCounter = 0;
    private volatile boolean scanning = false;

    public ClaudeDebug() {
        super(ClaudeDebugAddon.CATEGORY, "claude-debug",
            "Detects underground base candidates, amethyst, hidden glass, vegetation, and players in loaded chunks.");
    }

    @Override
    public void onActivate() {
        regions.clear();
        tickCounter = 0;
    }

    @Override
    public void onDeactivate() {
        regions.clear();
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.world == null) return;

        Text alert;
        while ((alert = pendingAlerts.poll()) != null) {
            if (detectionAlerts.get()) mc.player.sendMessage(alert, false);
        }

        tickCounter++;
        if (tickCounter < scanInterval.get()) return;
        tickCounter = 0;

        if (scanning) return;
        scanning = true;

        final BlockPos playerPos = mc.player.getBlockPos();
        final int radius = scanRadius.get();

        scanner.submit(() -> {
            try {
                Map<ChunkPos, DetectionRegion> newRegions = scanAround(playerPos, radius);
                long now = System.nanoTime();
                for (ChunkPos chunk : newRegions.keySet()) {
                    if (!regions.containsKey(chunk)) regionAnimations.put(chunk, now);
                    DetectionRegion updated = newRegions.get(chunk);
                    DetectionRegion previous = regions.get(chunk);
                    if (detectionAlerts.get() && hasNewFind(updated, previous)) {
                        String kinds = (updated.baseDetected ? "underground base candidate" : "")
                            + (updated.amethystDetected ? (updated.baseDetected ? " and amethyst" : "amethyst") : "");
                        String seedNote = worldSeed.get().isBlank() ? "" : " | seed " + worldSeed.get();
                        pendingAlerts.add(Text.literal("[Claude Debug] Found " + kinds + " near chunk "
                            + chunk.x + ", " + chunk.z + seedNote));
                    }
                }
                regionAnimations.keySet().removeIf(chunk -> !newRegions.containsKey(chunk));
                regions.clear();
                regions.putAll(newRegions);
            } catch (Exception ignored) {
            } finally {
                scanning = false;
            }
        });
    }

    private Map<ChunkPos, DetectionRegion> scanAround(BlockPos center, int chunkRadius) {
        Map<ChunkPos, DetectionRegion> result = new HashMap<>();
        ChunkPos centerChunk = new ChunkPos(center);

        // Block-based scan
        for (int cx = -chunkRadius; cx <= chunkRadius; cx++) {
            for (int cz = -chunkRadius; cz <= chunkRadius; cz++) {
                ChunkPos cp = new ChunkPos(centerChunk.x + cx, centerChunk.z + cz);
                WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cp.x, cp.z);
                if (chunk == null) continue;

                DetectionRegion region = analyzeChunk(chunk, cp);
                if (region != null && region.count > 0) {
                    result.put(cp, region);
                }
            }
        }

        // Underground players
        if (detectPlayers.get()) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player == mc.player) continue;
                if (player.isSpectator()) continue;

                if (player.getY() <= playerMaxY.get()) {
                    ChunkPos cp = new ChunkPos(player.getBlockPos());
                    DetectionRegion region = result.computeIfAbsent(cp, DetectionRegion::new);
                    region.addPlayer(player);
                    region.count += 25;
                    if (highlightPlayerChunks.get()) {
                        region.priority = true;
                    }
                }
            }
        }

        return result;
    }

    private DetectionRegion analyzeChunk(WorldChunk chunk, ChunkPos cp) {
        DetectionRegion region = new DetectionRegion(cp);
        int yMin = this.minY.get();
        int yMax = this.maxY.get();

        // Simple but safe iteration (can be optimized later with sections)
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int worldX = (cp.x << 4) + x;
                int worldZ = (cp.z << 4) + z;
                int surfaceY = mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                    worldX, worldZ);
                for (int y = yMin; y <= yMax; y++) {
                    BlockPos pos = new BlockPos(worldX, y, worldZ);
                    Block block = chunk.getBlockState(pos).getBlock();

                    if (detectGlass.get() && y < 0 && isGlass(block)) {
                        region.add(pos);
                    }
                    if (detectUndergroundGrass.get() && isGrassLike(block) && y < 40) {
                        region.add(pos);
                    }
                    if (detectActivitySigns.get() && y < surfaceY && isPlayerActivityBlock(block)) {
                        region.add(pos);
                        region.count += 2; // extra weight
                    }
                    if (detectUndergroundBases.get() && y < surfaceY) {
                        int category = baseEvidenceCategory(block);
                        if (category != 0) region.addBaseEvidence(pos, category);
                    }
                    if (useSeedGeode.get() && isAmethyst(block)) {
                        region.add(pos);
                        region.count += 5;
                        region.amethystDetected = true;
                    }
                    // Light leak heuristic can be expanded with getLightLevel if needed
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

    private boolean hasNewFind(DetectionRegion current, DetectionRegion previous) {
        return (current.baseDetected && (previous == null || !previous.baseDetected))
            || (current.amethystDetected && (previous == null || !previous.amethystDetected));
    }

    private boolean isGlass(Block b) {
        return b == Blocks.GLASS || b == Blocks.TINTED_GLASS
            || b == Blocks.WHITE_STAINED_GLASS || b == Blocks.ORANGE_STAINED_GLASS
            || b == Blocks.MAGENTA_STAINED_GLASS || b == Blocks.LIGHT_BLUE_STAINED_GLASS
            || b == Blocks.YELLOW_STAINED_GLASS || b == Blocks.LIME_STAINED_GLASS
            || b == Blocks.PINK_STAINED_GLASS || b == Blocks.GRAY_STAINED_GLASS
            || b == Blocks.LIGHT_GRAY_STAINED_GLASS || b == Blocks.CYAN_STAINED_GLASS
            || b == Blocks.PURPLE_STAINED_GLASS || b == Blocks.BLUE_STAINED_GLASS
            || b == Blocks.BROWN_STAINED_GLASS || b == Blocks.GREEN_STAINED_GLASS
            || b == Blocks.RED_STAINED_GLASS || b == Blocks.BLACK_STAINED_GLASS;
    }

    private boolean isGrassLike(Block b) {
        return b == Blocks.GRASS_BLOCK || b == Blocks.SHORT_GRASS
            || b == Blocks.TALL_GRASS || b == Blocks.FERN
            || b == Blocks.LARGE_FERN || b == Blocks.MOSS_BLOCK
            || b == Blocks.MOSS_CARPET;
    }

    private boolean isPlayerActivityBlock(Block b) {
        return b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST
            || b == Blocks.BARREL || b == Blocks.ENDER_CHEST
            || b == Blocks.SHULKER_BOX
            || b == Blocks.CRAFTING_TABLE || b == Blocks.FURNACE
            || b == Blocks.BLAST_FURNACE || b == Blocks.SMOKER
            || b == Blocks.TORCH || b == Blocks.WALL_TORCH
            || b == Blocks.SOUL_TORCH || b == Blocks.SOUL_WALL_TORCH
            || b == Blocks.LANTERN || b == Blocks.SOUL_LANTERN
            || b == Blocks.ENCHANTING_TABLE || b == Blocks.ANVIL
            || b == Blocks.CHIPPED_ANVIL || b == Blocks.DAMAGED_ANVIL
            || b == Blocks.HOPPER || b == Blocks.DROPPER || b == Blocks.DISPENSER;
    }

    private boolean isAmethyst(Block b) {
        return b == Blocks.AMETHYST_BLOCK || b == Blocks.BUDDING_AMETHYST
            || b == Blocks.AMETHYST_CLUSTER
            || b == Blocks.SMALL_AMETHYST_BUD || b == Blocks.MEDIUM_AMETHYST_BUD
            || b == Blocks.LARGE_AMETHYST_BUD;
    }

    @EventHandler
    private void onRender3D(Render3DEvent event) {
        if (regions.isEmpty()) return;

        int y = renderY.get();
        long now = System.nanoTime();
        for (DetectionRegion region : regions.values()) {
            SettingColor col = region.priority ? playerColor.get()
                : region.baseDetected ? baseColor.get() : color.get();
            Long animationStart = regionAnimations.get(region.chunk);
            float progress = animationStart == null ? 1.0f
                : Math.min(1.0f, (now - animationStart) / 300_000_000.0f);
            progress = progress * progress * (3.0f - 2.0f * progress);
            double slideOffset = 16.0 * (1.0f - progress);

            if (singleLayer.get()) {
                Box box = new Box(
                    region.minX - slideOffset, y, region.minZ,
                    region.maxX + 1 - slideOffset, y + 0.12, region.maxZ + 1
                );
                event.renderer.box(box, col, col, fill.get() ? ShapeMode.Both : ShapeMode.Lines, 0);
            } else {
                Box box = new Box(
                    region.minX - slideOffset, region.minY, region.minZ,
                    region.maxX + 1 - slideOffset, region.maxY + 1, region.maxZ + 1
                );
                event.renderer.box(box, col, col, fill.get() ? ShapeMode.Both : ShapeMode.Lines, 0);
            }
        }
    }

    private static class DetectionRegion {
        final ChunkPos chunk;
        int count;
        int baseEvidence;
        int baseCategories;
        int storageEvidence;
        boolean amethystDetected;
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        boolean priority = false;
        boolean baseDetected = false;
        final List<String> playerNames = new ArrayList<>();

        DetectionRegion(ChunkPos chunk) {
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
            playerNames.add(player.getName().getString());
            BlockPos p = player.getBlockPos();
            add(p);
            // expand a little so the box is visible
            add(p.add(2, 0, 2));
            add(p.add(-2, 0, -2));
        }
    }
}