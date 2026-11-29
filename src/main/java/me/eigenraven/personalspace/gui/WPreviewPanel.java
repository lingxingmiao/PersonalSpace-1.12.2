package me.eigenraven.personalspace.gui;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.imageio.ImageIO;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IResource;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.gen.FlatLayerInfo;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import net.minecraft.client.gui.Gui;

import me.eigenraven.personalspace.world.DimensionConfig;

@SideOnly(Side.CLIENT)
public class WPreviewPanel extends Widget {

    private static final int TEX_SIZE = 128;
    private static final Map<String, Integer> textureColorCache = new HashMap<>();
    private DimensionConfig config;
    private final DynamicTexture texture;
    private final ResourceLocation textureLocation;
    private final int[] pixelData;
    private int lastHash = 0;

    public WPreviewPanel(Rectangle position, DimensionConfig config) {
        this.position = position;
        this.config = config;
        this.texture = new DynamicTexture(TEX_SIZE, TEX_SIZE);
        this.pixelData = texture.getTextureData();
        this.textureLocation = Minecraft.getMinecraft().getTextureManager()
                .getDynamicTextureLocation("personalspace_preview", texture);
    }

    public void setConfig(DimensionConfig config) {
        this.config = config;
        this.lastHash = 0;
    }

    @Override
    protected void drawImpl(int mouseX, int mouseY, float partialTicks) {
        int hash = computeConfigHash();
        if (hash != lastHash) {
            lastHash = hash;
            updatePreview();
        }

        // Draw border (the widget may be scaled down from the texture resolution)
        int drawW = position.width;
        int drawH = position.height;
        GlStateManager.disableTexture2D();
        Gui.drawRect(-1, -1, drawW + 1, drawH + 1, 0xFF000000);
        GlStateManager.enableTexture2D();

        // Draw texture
        GlStateManager.color(1, 1, 1, 1);
        Minecraft.getMinecraft().getTextureManager().bindTexture(textureLocation);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(0, drawH, 0).tex(0, 1).endVertex();
        buffer.pos(drawW, drawH, 0).tex(1, 1).endVertex();
        buffer.pos(drawW, 0, 0).tex(1, 0).endVertex();
        buffer.pos(0, 0, 0).tex(0, 0).endVertex();
        tess.draw();
    }

    private int computeConfigHash() {
        return Objects.hash(
                config.getBoundaryBlockA(),
                config.getBoundaryMetaA(),
                config.getBoundaryBlockB(),
                config.getBoundaryMetaB(),
                config.getBoundaryChunkIntervalX(),
                config.getBoundaryChunkIntervalZ(),
                config.getGapWidth(),
                config.getGapPreset(),
                config.getGapBlockA(),
                config.getGapMetaA(),
                config.getGapBlockB(),
                config.getGapMetaB(),
                config.getGapBlockC(),
                config.getGapMetaC(),
                config.isCenterEnabled(),
                config.getCenterDirection(),
                config.getCenterBlock(),
                config.getCenterMeta(),
                config.getLayersAsString());
    }

    private void updatePreview() {
        int intervalX = config.getBoundaryChunkIntervalX();
        int intervalZ = config.getBoundaryChunkIntervalZ();
        int gapWidth = config.getGapWidth();

        int mainColor = getTopLayerColor();
        // When the surface is a fluid, composite it over the ground underneath so the preview shows real water blue
        // while the terrain still reads through it.
        mainColor = compositeTopFluid(mainColor, getUnderFluidColor());



        if (intervalX <= 0 && intervalZ <= 0) {
            Arrays.fill(pixelData, mainColor);
            texture.updateDynamicTexture();
            return;
        }

        int periodX = intervalX + gapWidth;
        int periodZ = intervalZ + gapWidth;
        int periodXBlocks = periodX * 16;
        int periodZBlocks = periodZ * 16;

        int boundaryAColor = getBlockColor(config.getBoundaryBlockA(), config.getBoundaryMetaA());
        int boundaryBColor = getBlockColor(config.getBoundaryBlockB(), config.getBoundaryMetaB());
        int gapAColor = getBlockColor(config.getGapBlockA(), config.getGapMetaA());
        int gapBColor = getBlockColor(config.getGapBlockB(), config.getGapMetaB());
        int gapCColor = getBlockColor(config.getGapBlockC(), config.getGapMetaC());
        int centerColorRaw = config.isCenterEnabled() ? getBlockColor(config.getCenterBlock(), config.getCenterMeta())
                : 0;
        int centerColor = centerColorRaw != 0 ? centerColorRaw : mainColor;

        // Calculate uniform scale: show ~2 periods of the larger axis, keep chunks square
        int maxPeriodBlocks = Math.max(periodXBlocks > 0 ? periodXBlocks : 16, periodZBlocks > 0 ? periodZBlocks : 16);
        float scale = (maxPeriodBlocks * 2.0f) / TEX_SIZE;
        if (scale < 1.0f) scale = 1.0f;

        for (int pz = 0; pz < TEX_SIZE; pz++) {
            for (int px = 0; px < TEX_SIZE; px++) {
                int worldX = (int) (px * scale);
                int worldZ = (int) (pz * scale);
                int color = computeBlockColor(
                        worldX,
                        worldZ,
                        intervalX,
                        intervalZ,
                        gapWidth,
                        periodX,
                        periodZ,
                        periodXBlocks,
                        periodZBlocks,
                        mainColor,
                        boundaryAColor,
                        boundaryBColor,
                        gapAColor,
                        gapBColor,
                        gapCColor,
                        centerColor);
                pixelData[pz * TEX_SIZE + px] = color;
            }
        }

        texture.updateDynamicTexture();
    }

    private int computeBlockColor(int worldX, int worldZ, int intervalX, int intervalZ, int gapWidth, int periodX,
            int periodZ, int periodXBlocks, int periodZBlocks, int mainColor, int bAColor, int bBColor, int gapAColor,
            int gapBColor, int gapCColor, int centerColor) {
        int chunkX = worldX >> 4;
        int chunkZ = worldZ >> 4;
        int localX = worldX & 15;
        int localZ = worldZ & 15;

        boolean isGapChunkX = gapWidth > 0 && intervalX > 0 && periodX > 0 && mod(chunkX, periodX) >= intervalX;
        boolean isGapChunkZ = gapWidth > 0 && intervalZ > 0 && periodZ > 0 && mod(chunkZ, periodZ) >= intervalZ;

        // Gap
        if (isGapChunkX || isGapChunkZ) {
            return computeGapColor(
                    chunkX,
                    chunkZ,
                    localX,
                    localZ,
                    worldX,
                    worldZ,
                    isGapChunkX,
                    isGapChunkZ,
                    periodX,
                    periodZ,
                    gapWidth,
                    intervalX,
                    intervalZ,
                    gapAColor,
                    gapBColor,
                    gapCColor);
        }

        // Boundary
        boolean isBoundaryX, prevBoundaryX, isBoundaryZ, prevBoundaryZ;
        if (gapWidth > 0) {
            isBoundaryX = intervalX > 0 && periodX > 0 && mod(chunkX, periodX) == 0;
            prevBoundaryX = intervalX > 0 && periodX > 0 && mod(chunkX, periodX) == intervalX - 1;
            isBoundaryZ = intervalZ > 0 && periodZ > 0 && mod(chunkZ, periodZ) == 0;
            prevBoundaryZ = intervalZ > 0 && periodZ > 0 && mod(chunkZ, periodZ) == intervalZ - 1;
        } else {
            isBoundaryX = intervalX > 0 && mod(chunkX, intervalX) == 0;
            isBoundaryZ = intervalZ > 0 && mod(chunkZ, intervalZ) == 0;
            prevBoundaryX = intervalX > 0 && mod(chunkX + 1, intervalX) == 0;
            prevBoundaryZ = intervalZ > 0 && mod(chunkZ + 1, intervalZ) == 0;
        }

        if ((isBoundaryX && localX == 0) || (prevBoundaryX && localX == 15)
                || (isBoundaryZ && localZ == 0)
                || (prevBoundaryZ && localZ == 15)) {
            boolean useA = ((worldX + worldZ) & 1) == 0;
            if (useA) {
                return bAColor != 0 ? bAColor : (bBColor != 0 ? bBColor : mainColor);
            } else {
                return bBColor != 0 ? bBColor : (bAColor != 0 ? bAColor : mainColor);
            }
        }

        // Center
        if (config.isCenterEnabled() && intervalX > 0 && intervalZ > 0 && periodX > 0 && periodZ > 0) {
            DimensionConfig.CenterDirection dir = config.getCenterDirection();
            int dirOffX = (dir == DimensionConfig.CenterDirection.SW || dir == DimensionConfig.CenterDirection.NW) ? -1
                    : 0;
            int dirOffZ = (dir == DimensionConfig.CenterDirection.NE || dir == DimensionConfig.CenterDirection.NW) ? -1
                    : 0;
            int centerLocalX = intervalX * 8 + dirOffX;
            int centerLocalZ = intervalZ * 8 + dirOffZ;

            int modCX = mod(chunkX, periodX);
            int modCZ = mod(chunkZ, periodZ);

            if (modCX < intervalX && modCZ < intervalZ) {
                int areaBlockX = modCX * 16 + localX;
                int areaBlockZ = modCZ * 16 + localZ;
                // Make center marker 3x3 for visibility at any scale
                int dx = areaBlockX - centerLocalX;
                int dz = areaBlockZ - centerLocalZ;
                if (dx >= -1 && dx <= 1 && dz >= -1 && dz <= 1) {
                    return centerColor;
                }
            }
        }

        return mainColor;
    }

    private int computeGapColor(int chunkX, int chunkZ, int localX, int localZ, int worldX, int worldZ, boolean isGapX,
            boolean isGapZ, int periodX, int periodZ, int gapWidth, int intervalX, int intervalZ, int gapAColor,
            int gapBColor, int gapCColor) {
        DimensionConfig.GapPreset preset = config.getGapPreset();
        int gapWidthBlocks = gapWidth * 16;

        if (preset == DimensionConfig.GapPreset.ROAD) {
            boolean isIntersection = isGapX && isGapZ;
            boolean hasStripe = gapBColor != 0;

            if (isIntersection) {
                if (hasStripe) {
                    int gapOffsetX = mod(chunkX, periodX) - intervalX;
                    int offsetX = gapOffsetX * 16 + localX;
                    int gapOffsetZ = mod(chunkZ, periodZ) - intervalZ;
                    int offsetZ = gapOffsetZ * 16 + localZ;
                    boolean onEdgeX = offsetX == 0 || offsetX == gapWidthBlocks - 1;
                    boolean onEdgeZ = offsetZ == 0 || offsetZ == gapWidthBlocks - 1;
                    if (onEdgeX && onEdgeZ) {
                        return gapBColor;
                    }
                }
            } else {
                if (isGapX && periodX > 0) {
                    int gapChunkOffset = mod(chunkX, periodX) - intervalX;
                    int offsetInGap = gapChunkOffset * 16 + localX;
                    return computeRoadColor(offsetInGap, worldZ, gapWidthBlocks, gapAColor, gapBColor, gapCColor);
                } else if (isGapZ && periodZ > 0) {
                    int gapChunkOffset = mod(chunkZ, periodZ) - intervalZ;
                    int offsetInGap = gapChunkOffset * 16 + localZ;
                    return computeRoadColor(offsetInGap, worldX, gapWidthBlocks, gapAColor, gapBColor, gapCColor);
                }
            }
        }

        return gapAColor;
    }

    private int computeRoadColor(int offsetInGap, int alongRoad, int gapWidthBlocks, int gapAColor, int gapBColor,
            int gapCColor) {
        boolean hasStripe = gapBColor != 0;
        boolean hasDash = gapCColor != 0;

        // Edge lines (B block)
        if (hasStripe && (offsetInGap == 0 || offsetInGap == gapWidthBlocks - 1)) {
            return gapBColor;
        }
        // Center dashed line (C block)
        if (hasDash && gapWidthBlocks >= 4) {
            int center = gapWidthBlocks / 2;
            if ((offsetInGap == center || offsetInGap == center - 1) && mod(alongRoad + 2, 8) < 4) {
                return gapCColor;
            }
        }
        return gapAColor;
    }

    /**
     * Composites the top fluid layer over the terrain underneath, keeping the fluid's own colour.
     * <p>
     * The previous implementation discarded the fluid colour entirely and mixed a hard-coded tint into the block
     * below, so a world whose top layer is water never actually looked blue.
     */
    private int compositeTopFluid(int fluidColor, int underColor) {
        List<FlatLayerInfo> layers = config.getLayers();
        if (layers == null || layers.isEmpty()) {
            return fluidColor;
        }
        Block top = DimensionConfig.layerBlock(layers.get(layers.size() - 1));
        boolean water = top == Blocks.WATER || top == Blocks.FLOWING_WATER;
        boolean lava = top == Blocks.LAVA || top == Blocks.FLOWING_LAVA;
        if (!water && !lava) {
            return fluidColor;
        }
        // Thicker fluid hides more of the ground, but the fluid colour itself always dominates.
        int depth = 0;
        for (int i = layers.size() - 1; i >= 0; i--) {
            Block b = DimensionConfig.layerBlock(layers.get(i));
            if (b == Blocks.WATER || b == Blocks.FLOWING_WATER || b == Blocks.LAVA
                    || b == Blocks.FLOWING_LAVA) {
                depth += layers.get(i).getLayerCount();
            } else {
                break;
            }
        }
        float alpha = water ? Math.min(0.70F + 0.02F * depth, 0.92F) : 0.95F;
        int fr = fluidColor >> 16 & 0xFF, fg = fluidColor >> 8 & 0xFF, fb = fluidColor & 0xFF;
        int ur = underColor >> 16 & 0xFF, ug = underColor >> 8 & 0xFF, ub = underColor & 0xFF;
        int r = Math.round(fr * alpha + ur * (1 - alpha));
        int g = Math.round(fg * alpha + ug * (1 - alpha));
        int b = Math.round(fb * alpha + ub * (1 - alpha));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Colour of the first non-fluid layer below the fluid stack, or a dark default. */
    private int getUnderFluidColor() {
        List<FlatLayerInfo> layers = config.getLayers();
        if (layers == null) {
            return 0xFF202020;
        }
        for (int i = layers.size() - 1; i >= 0; i--) {
            Block b = DimensionConfig.layerBlock(layers.get(i));
            if (b == Blocks.WATER || b == Blocks.FLOWING_WATER || b == Blocks.LAVA
                    || b == Blocks.FLOWING_LAVA) {
                continue;
            }
            int c = getColorFromTexture(b, DimensionConfig.layerMeta(layers.get(i)));
            return c == 0 ? 0xFF808080 : c;
        }
        return 0xFF202020;
    }

    private int getTopLayerColor() {
        List<FlatLayerInfo> layers = config.getLayers();
        if (layers == null || layers.isEmpty()) {
            return 0xFF202020;
        }
        FlatLayerInfo topLayer = layers.get(layers.size() - 1);
        Block block = DimensionConfig.layerBlock(topLayer);
        if (block == null || block == Blocks.AIR) {
            return 0xFF202020;
        }
        int texColor = getColorFromTexture(block, DimensionConfig.layerMeta(topLayer));
        if (texColor != 0) return texColor;
        try {
            net.minecraft.block.material.MapColor mc = block.getMapColor(block.getDefaultState(), null, null);
            return 0xFF000000 | (mc != null ? mc.colorValue : 0x808080);
        } catch (Exception e) {
            return 0xFF808080;
        }
    }

    private int getBlockColor(String blockName, int meta) {
        if (blockName == null || blockName.isEmpty()) {
            return 0;
        }
        Block block = DimensionConfig.blockFromString(blockName);
        if (block == null || block == Blocks.AIR) {
            return 0;
        }
        int texColor = getColorFromTexture(block, meta);
        if (texColor != 0) return texColor;
        try {
            net.minecraft.block.material.MapColor mc = block.getMapColor(block.getStateFromMeta(meta), null, null);
            return 0xFF000000 | (mc != null ? mc.colorValue : 0x808080);
        } catch (Exception e) {
            return 0xFF808080;
        }
    }

    private static int getColorFromTexture(Block block, int meta) {
        // Fluids have no baked model in 1.12.2, so BlockModelShapes#getTexture returns the missing sprite. Their
        // material colour (MapColor.WATER / MapColor.TNT for lava) is the visually correct answer.
        if (block == Blocks.WATER || block == Blocks.FLOWING_WATER) {
            return 0xFF3F76E4;
        }
        if (block == Blocks.LAVA || block == Blocks.FLOWING_LAVA) {
            return 0xFFD45B12;
        }
        TextureAtlasSprite sprite = null;
        try {
            IBlockState state = block.getStateFromMeta(Math.min(Math.max(meta, 0), 15));
            sprite = Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelShapes().getTexture(state);
        } catch (Throwable ignored) {}
        if (sprite == null || sprite.getIconName() == null || sprite.getIconName().isEmpty()) {
            // Blocks without an item (e.g. minecraft:double_stone_slab) can fail the meta round trip; retry with the
            // default state so the preview still gets a real colour instead of the flat fallback.
            try {
                sprite = Minecraft.getMinecraft()
                        .getBlockRendererDispatcher()
                        .getBlockModelShapes()
                        .getTexture(block.getDefaultState());
            } catch (Throwable ignored) {}
        }
        if (sprite == null) return 0;

        String iconName = sprite.getIconName();
        if (iconName == null || iconName.isEmpty()) return 0;

        Integer cached = textureColorCache.get(iconName);
        if (cached != null) return cached;

        int color = computeColorFromSprite(sprite, iconName);
        textureColorCache.put(iconName, color);
        return color;
    }

    private static int computeColorFromSprite(TextureAtlasSprite sprite, String iconName) {
        try {
            ResourceLocation loc = new ResourceLocation(iconName);
            ResourceLocation texPath = new ResourceLocation(loc.getNamespace(), "textures/" + loc.getPath() + ".png");
            IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(texPath);
            BufferedImage image = ImageIO.read(resource.getInputStream());
            if (image != null && image.getWidth() > 0 && image.getHeight() > 0) {
                int w = image.getWidth();
                int h = Math.min(image.getHeight(), w);
                int[] pixels = new int[w * h];
                image.getRGB(0, 0, w, h, pixels, 0, w);
                return computeWeightedAverageColor(pixels);
            }
        } catch (Exception ignored) {}

        try {
            if (sprite.getFrameCount() > 0) {
                int[][] frameData = sprite.getFrameTextureData(0);
                if (frameData != null && frameData.length > 0 && frameData[0] != null) {
                    return computeWeightedAverageColor(frameData[0]);
                }
            }
        } catch (Exception ignored) {}

        try {
            int[] pixels = readSpritePixelsFromAtlas(sprite);
            if (pixels != null && pixels.length > 0) {
                return computeWeightedAverageColor(pixels);
            }
        } catch (Exception ignored) {}

        return 0;
    }

    private static int[] readSpritePixelsFromAtlas(TextureAtlasSprite sprite) {
        int spriteW = sprite.getIconWidth();
        int spriteH = sprite.getIconHeight();
        int ox = sprite.getOriginX();
        int oy = sprite.getOriginY();
        if (spriteW <= 0 || spriteH <= 0) return null;

        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        int atlasW = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int atlasH = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        if (atlasW <= 0 || atlasH <= 0) return null;
        if (ox + spriteW > atlasW || oy + spriteH > atlasH) return null;

        java.nio.IntBuffer buf = BufferUtils.createIntBuffer(atlasW * atlasH);
        GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buf);

        int[] spritePixels = new int[spriteW * spriteH];
        for (int y = 0; y < spriteH; y++) {
            for (int x = 0; x < spriteW; x++) {
                spritePixels[y * spriteW + x] = buf.get((oy + y) * atlasW + (ox + x));
            }
        }
        return spritePixels;
    }

    private static int computeWeightedAverageColor(int[] pixels) {
        double totalR = 0, totalG = 0, totalB = 0;
        double totalWeight = 0;

        for (int pixel : pixels) {
            int a = (pixel >> 24) & 0xFF;
            if (a < 128) continue;

            int r = (pixel >> 16) & 0xFF;
            int g = (pixel >> 8) & 0xFF;
            int b = pixel & 0xFF;

            double brightness = (r + g + b) / (3.0 * 255.0);
            double weight = 0.1 + 0.9 * brightness;

            totalR += r * weight;
            totalG += g * weight;
            totalB += b * weight;
            totalWeight += weight;
        }

        if (totalWeight <= 0) return 0;

        int avgR = Math.min(255, (int) (totalR / totalWeight));
        int avgG = Math.min(255, (int) (totalG / totalWeight));
        int avgB = Math.min(255, (int) (totalB / totalWeight));

        return 0xFF000000 | (avgR << 16) | (avgG << 8) | avgB;
    }

    private static int mod(int a, int b) {
        if (b <= 0) return 0;
        int m = a % b;
        return m < 0 ? m + b : m;
    }
}
