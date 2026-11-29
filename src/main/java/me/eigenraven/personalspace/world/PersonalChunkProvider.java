package me.eigenraven.personalspace.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.FlatLayerInfo;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.TerrainGen;

import me.eigenraven.personalspace.PersonalSpaceMod;
import me.eigenraven.personalspace.config.Config;

public class PersonalChunkProvider implements IChunkGenerator {

    private final PersonalWorldProvider world;
    private final World worldObj;
    private final long seed;
    private final Random random;
    private String savedBiomeName = null;
    private int savedBiomeId = -1;

    public PersonalChunkProvider(PersonalWorldProvider world, long seed) {
        this.world = world;
        this.worldObj = world.getWorldObj();
        this.seed = seed;
        this.random = new Random(seed);
        if (Config.debugLogging) {
            PersonalSpaceMod.LOG.info("PersonalChunkProvider created for world {}", world.getDimension(), new Throwable());
        }
    }

    @Override
    public Chunk generateChunk(int chunkX, int chunkZ) {
        Chunk chunk = new Chunk(this.worldObj, chunkX, chunkZ);

        List<FlatLayerInfo> layers = world.getConfig().getLayers();
        int y = 0;
        int worldHeight = this.worldObj.getHeight();
        for (FlatLayerInfo info : layers) {
            Block block = DimensionConfig.layerBlock(info);
            IBlockState state = DimensionConfig.layerState(info);
            if (block == null || block == Blocks.AIR || state == null) {
                y += info.getLayerCount();
                continue;
            }
            for (; y < info.getMinY() + info.getLayerCount() && y < worldHeight; ++y) {
                int yChunk = y >> 4;
                ExtendedBlockStorage ebs = chunk.getBlockStorageArray()[yChunk];
                if (ebs == null) {
                    ebs = new ExtendedBlockStorage(y & ~15, true);
                    chunk.getBlockStorageArray()[yChunk] = ebs;
                }
                for (int z = 0; z < 16; ++z) {
                    for (int x = 0; x < 16; ++x) {
                        ebs.set(x, y & 15, z, state);
                    }
                }
            }
            if (y >= worldHeight) {
                break;
            }
        }

        DimensionConfig cfg = world.getConfig();

        int groundLevel = cfg.getGroundLevel() - 1;
        if (groundLevel >= 0 && groundLevel < worldHeight) {
            List<Integer> surfaceLevels = cfg.isApplyToAllSurfaceLayers() ? getExposedSurfaceLevels(layers, worldHeight)
                    : Collections.singletonList(groundLevel);

            int intervalX = MathHelper.clamp(cfg.getBoundaryChunkIntervalX(), 0, 20);
            int intervalZ = MathHelper.clamp(cfg.getBoundaryChunkIntervalZ(), 0, 20);

            int gapWidth = MathHelper.clamp(cfg.getGapWidth(), 0, 5);
            int periodX = intervalX + gapWidth;
            int periodZ = intervalZ + gapWidth;
            boolean isGapChunkX = gapWidth > 0 && intervalX > 0 && mod(chunkX, periodX) >= intervalX;
            boolean isGapChunkZ = gapWidth > 0 && intervalZ > 0 && mod(chunkZ, periodZ) >= intervalZ;

            if (isGapChunkX || isGapChunkZ) {
                for (int surfaceLevel : surfaceLevels) {
                    generateGapInChunk(
                            chunk,
                            chunkX,
                            chunkZ,
                            surfaceLevel,
                            cfg,
                            isGapChunkX,
                            isGapChunkZ,
                            periodX,
                            periodZ,
                            gapWidth,
                            intervalX,
                            intervalZ);
                }
            }

            boolean isBoundaryX, prevBoundaryX, isBoundaryZ, prevBoundaryZ;
            if (gapWidth > 0) {
                // isBoundaryX: draw at localX=0 -> first area chunk after gap (mod == 0)
                isBoundaryX = intervalX > 0 && mod(chunkX, periodX) == 0;
                // prevBoundaryX: draw at localX=15 -> last area chunk before gap (mod == interval-1)
                prevBoundaryX = intervalX > 0 && mod(chunkX, periodX) == intervalX - 1;
                isBoundaryZ = intervalZ > 0 && mod(chunkZ, periodZ) == 0;
                prevBoundaryZ = intervalZ > 0 && mod(chunkZ, periodZ) == intervalZ - 1;
            } else {
                isBoundaryX = intervalX > 0 && mod(chunkX, intervalX) == 0;
                isBoundaryZ = intervalZ > 0 && mod(chunkZ, intervalZ) == 0;
                prevBoundaryX = intervalX > 0 && mod(chunkX + 1, intervalX) == 0;
                prevBoundaryZ = intervalZ > 0 && mod(chunkZ + 1, intervalZ) == 0;
            }

            Block boundaryBlockA = cfg.getBoundaryBlockAResolved();
            int boundaryMetaA = cfg.getBoundaryMetaA();
            Block boundaryBlockB = cfg.getBoundaryBlockBResolved();
            int boundaryMetaB = cfg.getBoundaryMetaB();

            boolean hasA = boundaryBlockA != null && boundaryBlockA != Blocks.AIR;
            boolean hasB = boundaryBlockB != null && boundaryBlockB != Blocks.AIR;

            boolean canDrawBoundary = hasA || hasB;

            if (canDrawBoundary && !isGapChunkX
                    && !isGapChunkZ
                    && (isBoundaryX || prevBoundaryX || isBoundaryZ || prevBoundaryZ)) {
                for (int surfaceLevel : surfaceLevels) {
                    int yChunk = surfaceLevel >> 4;
                    int yLocal = surfaceLevel & 15;
                    ExtendedBlockStorage ebs = chunk.getBlockStorageArray()[yChunk];
                    if (ebs == null) {
                        ebs = new ExtendedBlockStorage(surfaceLevel & ~15, true);
                        chunk.getBlockStorageArray()[yChunk] = ebs;
                    }

                    for (int localZ = 0; localZ < 16; localZ++) {
                        if (isBoundaryX) {
                            int localX = 0;
                            int worldX = (chunkX << 4) + localX;
                            int worldZ = (chunkZ << 4) + localZ;

                            StripeBlock stripe = getStripeBlock(
                                    worldX,
                                    worldZ,
                                    boundaryBlockA,
                                    boundaryMetaA,
                                    boundaryBlockB,
                                    boundaryMetaB);
                            place(ebs, localX, yLocal, localZ, stripe);
                        }
                        if (prevBoundaryX) {
                            int localX = 15;
                            int worldX = (chunkX << 4) + localX;
                            int worldZ = (chunkZ << 4) + localZ;

                            StripeBlock stripe = getStripeBlock(
                                    worldX,
                                    worldZ,
                                    boundaryBlockA,
                                    boundaryMetaA,
                                    boundaryBlockB,
                                    boundaryMetaB);
                            place(ebs, localX, yLocal, localZ, stripe);
                        }
                    }

                    for (int localX = 0; localX < 16; localX++) {
                        if (isBoundaryZ) {
                            int localZ = 0;
                            int worldX = (chunkX << 4) + localX;
                            int worldZ = (chunkZ << 4) + localZ;

                            StripeBlock stripe = getStripeBlock(
                                    worldX,
                                    worldZ,
                                    boundaryBlockA,
                                    boundaryMetaA,
                                    boundaryBlockB,
                                    boundaryMetaB);
                            place(ebs, localX, yLocal, localZ, stripe);
                        }

                        if (prevBoundaryZ) {
                            int localZ = 15;
                            int worldX = (chunkX << 4) + localX;
                            int worldZ = (chunkZ << 4) + localZ;

                            StripeBlock stripe = getStripeBlock(
                                    worldX,
                                    worldZ,
                                    boundaryBlockA,
                                    boundaryMetaA,
                                    boundaryBlockB,
                                    boundaryMetaB);
                            place(ebs, localX, yLocal, localZ, stripe);
                        }
                    }
                }
            }

            // --- Center block generation ---
            if (cfg.isCenterEnabled() && intervalX > 0 && intervalZ > 0) {
                Block centerBlock = cfg.getCenterBlockResolved();
                int centerMeta = cfg.getCenterMeta();
                if (centerBlock != null && centerBlock != Blocks.AIR) {
                    DimensionConfig.CenterDirection dir = cfg.getCenterDirection();
                    int dirOffX = (dir == DimensionConfig.CenterDirection.SW
                            || dir == DimensionConfig.CenterDirection.NW) ? -1 : 0;
                    int dirOffZ = (dir == DimensionConfig.CenterDirection.NE
                            || dir == DimensionConfig.CenterDirection.NW) ? -1 : 0;
                    int centerLocalX = intervalX * 8 + dirOffX;
                    int centerLocalZ = intervalZ * 8 + dirOffZ;

                    int modCX = mod(chunkX, periodX);
                    int modCZ = mod(chunkZ, periodZ);

                    if (modCX < intervalX && modCZ < intervalZ) {
                        int blockStartX = modCX * 16;
                        int blockStartZ = modCZ * 16;
                        if (centerLocalX >= blockStartX && centerLocalX < blockStartX + 16
                                && centerLocalZ >= blockStartZ
                                && centerLocalZ < blockStartZ + 16) {
                            int lx = centerLocalX - blockStartX;
                            int lz = centerLocalZ - blockStartZ;
                            IBlockState centerState = stateFor(centerBlock, centerMeta);
                            for (int surfaceLevel : surfaceLevels) {
                                int yChunk = surfaceLevel >> 4;
                                int yLocal = surfaceLevel & 15;
                                ExtendedBlockStorage ebs = chunk.getBlockStorageArray()[yChunk];
                                if (ebs == null) {
                                    ebs = new ExtendedBlockStorage(surfaceLevel & ~15, true);
                                    chunk.getBlockStorageArray()[yChunk] = ebs;
                                }
                                ebs.set(lx, yLocal, lz, centerState);
                            }
                        }
                    }
                }
            }
        }

        if (chunkX == 0 && chunkZ == 0) {
            // Spawn platform sits just above the configured ground level (in the air, not replacing the top layer).
            int platformLevel = Math.min(this.world.getAverageGroundLevel(), this.worldObj.getHeight() - 1);
            int yChunk = platformLevel >> 4;
            ExtendedBlockStorage ebs = chunk.getBlockStorageArray()[yChunk];
            if (ebs == null) {
                ebs = new ExtendedBlockStorage(platformLevel & ~15, true);
                chunk.getBlockStorageArray()[yChunk] = ebs;
            }
            IBlockState slab = Blocks.DOUBLE_STONE_SLAB.getDefaultState();
            for (int z = 4; z < 13; z++) {
                for (int x = 4; x < 13; x++) {
                    ebs.set(x, platformLevel & 15, z, slab);
                }
            }
        }

        if (savedBiomeId < 0 || !Objects.equals(savedBiomeName, world.getConfig().getBiomeId())) {
            savedBiomeName = world.getConfig().getBiomeId();
            savedBiomeId = world.getConfig().getRawBiomeId();
        }

        Arrays.fill(chunk.getBiomeArray(), (byte) savedBiomeId);
        chunk.generateSkylightMap();

        return chunk;
    }

    private static void place(ExtendedBlockStorage ebs, int x, int y, int z, StripeBlock stripe) {
        if (stripe.block != null && stripe.block != Blocks.AIR) {
            ebs.set(x, y, z, stateFor(stripe.block, stripe.meta));
        }
    }

    /**
     * Resolves a block+metadata pair to a block state.
     * <p>
     * Some 1.12.2 blocks cannot round-trip through {@code getStateFromMeta}: {@code minecraft:double_stone_slab} stores
     * its variant in bits 0-2 and the "seamless" flag in bit 3, so metadata values such as 8 exist and are fine, but
     * blocks that <em>reject</em> out-of-range metadata (or that only expose a subset of states through meta) would
     * throw or silently fall back to air. Trying the declared metadata first and degrading to the default state keeps
     * the generator robust for every allowed block.
     */
    static IBlockState stateFor(Block block, int meta) {
        if (block == null || block == Blocks.AIR) {
            return Blocks.AIR.getDefaultState();
        }
        int clamped = MathHelper.clamp(meta, 0, 15);
        try {
            IBlockState state = block.getStateFromMeta(clamped);
            if (state != null) {
                return state;
            }
        } catch (Throwable ignored) {}
        try {
            return block.getDefaultState();
        } catch (Throwable t) {
            PersonalSpaceMod.LOG.error("Couldn't resolve a block state for {} meta {}", block.getRegistryName(), meta, t);
            return Blocks.AIR.getDefaultState();
        }
    }

    private List<Integer> getExposedSurfaceLevels(List<FlatLayerInfo> layers, int worldHeight) {
        boolean[] solid = new boolean[worldHeight];

        for (FlatLayerInfo info : layers) {
            Block block = DimensionConfig.layerBlock(info);
            if (block == null || block == Blocks.AIR) {
                continue;
            }

            int startY = MathHelper.clamp(info.getMinY(), 0, worldHeight);
            int endY = MathHelper.clamp(info.getMinY() + info.getLayerCount(), 0, worldHeight);
            for (int y = startY; y < endY; y++) {
                solid[y] = true;
            }
        }

        List<Integer> surfaceLevels = new ArrayList<>();
        // A surface layer is a non-air layer with air directly above it.
        // In air;stone*3;air, only the top stone layer is a surface layer.
        for (int y = 0; y < worldHeight; y++) {
            if (solid[y] && (y + 1 >= worldHeight || !solid[y + 1])) {
                surfaceLevels.add(y);
            }
        }
        return surfaceLevels;
    }

    private static final class StripeBlock {

        final Block block;
        final int meta;

        StripeBlock(Block block, int meta) {
            this.block = block;
            this.meta = meta;
        }
    }

    private StripeBlock getStripeBlock(int worldX, int worldZ, Block blockA, int metaA, Block blockB, int metaB) {
        boolean useA = ((worldX + worldZ) & 1) == 0;

        if (useA) {
            if (blockA != null && blockA != Blocks.AIR) {
                return new StripeBlock(blockA, metaA);
            }
            if (blockB != null && blockB != Blocks.AIR) {
                return new StripeBlock(blockB, metaB);
            }
        } else {
            if (blockB != null && blockB != Blocks.AIR) {
                return new StripeBlock(blockB, metaB);
            }
            if (blockA != null && blockA != Blocks.AIR) {
                return new StripeBlock(blockA, metaA);
            }
        }

        return new StripeBlock(null, 0);
    }

    private int mod(int a, int b) {
        int m = a % b;
        return m < 0 ? m + b : m;
    }

    private void generateGapInChunk(Chunk chunk, int chunkX, int chunkZ, int surfaceLevel, DimensionConfig cfg,
            boolean isGapX, boolean isGapZ, int periodX, int periodZ, int gapWidth, int intervalX, int intervalZ) {
        int yChunk = surfaceLevel >> 4;
        ExtendedBlockStorage ebs = chunk.getBlockStorageArray()[yChunk];
        if (ebs == null) {
            ebs = new ExtendedBlockStorage(surfaceLevel & ~15, true);
            chunk.getBlockStorageArray()[yChunk] = ebs;
        }

        DimensionConfig.GapPreset preset = cfg.getGapPreset();
        Block gapBlockA = cfg.getGapBlockAResolved();
        int gapMetaA = cfg.getGapMetaA();
        Block gapBlockB = cfg.getGapBlockBResolved();
        int gapMetaB = cfg.getGapMetaB();
        Block gapBlockC = cfg.getGapBlockCResolved();
        int gapMetaC = cfg.getGapMetaC();

        if (gapBlockA == null || gapBlockA == Blocks.AIR) return;

        int gapWidthBlocks = gapWidth * 16;
        int yLocal = surfaceLevel & 15;

        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                int worldX = (chunkX << 4) + localX;
                int worldZ = (chunkZ << 4) + localZ;

                Block block = gapBlockA;
                int meta = gapMetaA;

                if (preset == DimensionConfig.GapPreset.ROAD) {
                    boolean isIntersection = isGapX && isGapZ;
                    boolean hasStripe = gapBlockB != null && gapBlockB != Blocks.AIR;
                    if (isIntersection) {
                        // At intersection: draw corner blocks where both edges meet
                        if (hasStripe) {
                            int gapOffsetX = mod(chunkX, periodX) - intervalX;
                            int offsetX = gapOffsetX * 16 + localX;
                            int gapOffsetZ = mod(chunkZ, periodZ) - intervalZ;
                            int offsetZ = gapOffsetZ * 16 + localZ;
                            boolean onEdgeX = offsetX == 0 || offsetX == gapWidthBlocks - 1;
                            boolean onEdgeZ = offsetZ == 0 || offsetZ == gapWidthBlocks - 1;
                            if (onEdgeX && onEdgeZ) {
                                block = gapBlockB;
                                meta = gapMetaB;
                            }
                        }
                    } else {
                        if (isGapX && periodX > 0) {
                            int gapChunkOffset = mod(chunkX, periodX) - intervalX;
                            int offsetInGap = gapChunkOffset * 16 + localX;
                            StripeBlock road = getRoadBlock(
                                    offsetInGap,
                                    worldZ,
                                    gapWidthBlocks,
                                    gapBlockA,
                                    gapMetaA,
                                    gapBlockB,
                                    gapMetaB,
                                    gapBlockC,
                                    gapMetaC);
                            block = road.block;
                            meta = road.meta;
                        } else if (isGapZ && periodZ > 0) {
                            int gapChunkOffset = mod(chunkZ, periodZ) - intervalZ;
                            int offsetInGap = gapChunkOffset * 16 + localZ;
                            StripeBlock road = getRoadBlock(
                                    offsetInGap,
                                    worldX,
                                    gapWidthBlocks,
                                    gapBlockA,
                                    gapMetaA,
                                    gapBlockB,
                                    gapMetaB,
                                    gapBlockC,
                                    gapMetaC);
                            block = road.block;
                            meta = road.meta;
                        }
                    }
                } else {
                    // SOLID preset: use block A with configured meta
                    block = gapBlockA;
                    meta = gapMetaA;
                }

                if (block != null && block != Blocks.AIR) {
                    ebs.set(localX, yLocal, localZ, stateFor(block, meta));
                }
            }
        }
    }

    private StripeBlock getRoadBlock(int offsetInGap, int alongRoad, int gapWidthBlocks, Block blockA, int metaA,
            Block blockB, int metaB, Block blockC, int metaC) {
        boolean hasStripe = blockB != null && blockB != Blocks.AIR;
        boolean hasDash = blockC != null && blockC != Blocks.AIR;

        // Edge lines (B block)
        if (hasStripe && (offsetInGap == 0 || offsetInGap == gapWidthBlocks - 1)) {
            return new StripeBlock(blockB, metaB);
        }

        // Center dashed line (C block)
        if (hasDash && gapWidthBlocks >= 4) {
            int center = gapWidthBlocks / 2;
            if ((offsetInGap == center || offsetInGap == center - 1) && mod(alongRoad + 2, 8) < 4) {
                return new StripeBlock(blockC, metaC);
            }
        }

        return new StripeBlock(blockA, metaA);
    }

    @Override
    public void populate(int chunkX, int chunkZ) {
        net.minecraft.world.WorldServer worldserver = (net.minecraft.world.WorldServer) this.worldObj;
        Biome biome = this.worldObj.getBiome(new BlockPos(chunkX * 16 + 16, 0, chunkZ * 16 + 16));
        this.random.setSeed(this.seed);
        long i1 = this.random.nextLong() / 2L * 2L + 1L;
        long j1 = this.random.nextLong() / 2L * 2L + 1L;
        this.random.setSeed((long) chunkX * i1 + (long) chunkZ * j1 ^ this.seed);
        BlockPos chunkPos = new BlockPos(chunkX * 16, 0, chunkZ * 16);

        if (this.world.getConfig().isGeneratingVegetation()
                && TerrainGen.decorate(
                        this.worldObj,
                        this.random,
                        chunkPos,
                        DecorateBiomeEvent.Decorate.EventType.FLOWERS)) {
            biome.decorate(this.worldObj, this.random, new BlockPos(chunkX * 16, 0, chunkZ * 16));
        }
        if (this.world.getConfig().isGeneratingTrees() && TerrainGen.decorate(
                this.worldObj,
                this.random,
                chunkPos,
                DecorateBiomeEvent.Decorate.EventType.TREE)) {
            int x = chunkX * 16 + this.random.nextInt(16) + 8;
            int z = chunkZ * 16 + this.random.nextInt(16) + 8;
            int y = this.worldObj.getHeight(new BlockPos(x, 0, z)).getY();
            WorldGenAbstractTree tree = Biomes.PLAINS.getRandomTreeFeature(this.random);
            tree.setDecorationDefaults();

            if (tree.generate(this.worldObj, this.random, new BlockPos(x, y, z))) {
                tree.setDecorationDefaults();
            }
        }
    }

    @Override
    public boolean generateStructures(Chunk chunkIn, int x, int z) {
        return false;
    }

    @Override
    public List<Biome.SpawnListEntry> getPossibleCreatures(EnumCreatureType creatureType, BlockPos pos) {
        return Collections.emptyList();
    }

    @Nullable
    @Override
    public BlockPos getNearestStructurePos(World worldIn, String structureName, BlockPos position,
            boolean findUnexplored) {
        return null;
    }

    @Override
    public void recreateStructures(Chunk chunkIn, int x, int z) {}

    @Override
    public boolean isInsideStructure(World worldIn, String structureName, BlockPos pos) {
        return false;
    }
}
