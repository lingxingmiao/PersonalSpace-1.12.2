package me.eigenraven.personalspace.world;

import java.util.ArrayList;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.gen.FlatLayerInfo;

import io.netty.buffer.ByteBuf;
import me.eigenraven.personalspace.PersonalSpaceMod;

public class DimensionConfigPackets {

    private DimensionConfigPackets() {}

    public static void write(DimensionConfig config, ByteBuf pkt) {
        writeString(pkt, config.getSaveDirOverrideForPacket());
        pkt.writeInt(config.getSkyColor());
        pkt.writeFloat(config.getStarBrightness());
        pkt.writeInt(config.getRawBiomeId());
        pkt.writeByte(config.getDaylightCycle().ordinal());
        pkt.writeBoolean(config.isCloudsEnabled());
        pkt.writeByte(config.getSkyType().ordinal());
        pkt.writeBoolean(config.isWeatherEnabled());
        pkt.writeBoolean(config.isGeneratingVegetation());
        pkt.writeBoolean(config.isGeneratingTrees());
        pkt.writeBoolean(config.getAllowGenerationChanges());
        pkt.writeShort(config.getLayers().size());
        for (FlatLayerInfo info : config.getLayers()) {
            Block block = DimensionConfig.layerBlock(info);
            pkt.writeInt(block == null ? 0 : Block.getIdFromBlock(block));
            pkt.writeByte(DimensionConfig.layerMeta(info));
            pkt.writeShort(info.getLayerCount());
        }

        writeString(pkt, config.getBoundaryBlockA());
        pkt.writeByte(config.getBoundaryMetaA());
        writeString(pkt, config.getBoundaryBlockB());
        pkt.writeByte(config.getBoundaryMetaB());
        pkt.writeByte(config.getBoundaryChunkIntervalX());
        pkt.writeByte(config.getBoundaryChunkIntervalZ());

        pkt.writeByte(config.getGapWidth());
        pkt.writeByte(config.getGapPreset().ordinal());
        writeString(pkt, config.getGapBlockA());
        pkt.writeByte(config.getGapMetaA());
        writeString(pkt, config.getGapBlockB());
        pkt.writeByte(config.getGapMetaB());
        writeString(pkt, config.getGapBlockC());
        pkt.writeByte(config.getGapMetaC());
        pkt.writeBoolean(config.isApplyToAllSurfaceLayers());

        pkt.writeBoolean(config.isCenterEnabled());
        pkt.writeByte(config.getCenterDirection().ordinal());
        writeString(pkt, config.getCenterBlock());
        pkt.writeByte(config.getCenterMeta());
    }

    public static void readInto(DimensionConfig config, ByteBuf pkt) {
        config.setSaveDirOverride(readString(pkt));
        config.setNeedsSavingForPacket(true);
        config.setSkyColor(pkt.readInt());
        config.setStarBrightness(pkt.readFloat());
        int biomeId = pkt.readInt();
        net.minecraft.world.biome.Biome biome = net.minecraft.world.biome.Biome.getBiome(biomeId);
        String biomeName = DimensionConfig.biomeName(biome);
        config.setBiomeId(biomeName == null ? "Plains" : biomeName);
        config.setDaylightCycle(DimensionConfig.DaylightCycle.fromOrdinal(pkt.readByte()));
        config.setCloudsEnabled(pkt.readBoolean());
        config.setSkyType(DimensionConfig.SkyType.fromOrdinal(pkt.readByte()));
        config.setWeatherEnabled(pkt.readBoolean());
        config.setGeneratingVegetation(pkt.readBoolean());
        config.setGeneratingTrees(pkt.readBoolean());
        config.setAllowGenerationChanges(pkt.readBoolean());
        config.setLayersFromPacket(readLayers(pkt));

        config.setBoundaryBlockA(readString(pkt));
        config.setBoundaryMetaA(pkt.readByte());
        config.setBoundaryBlockB(readString(pkt));
        config.setBoundaryMetaB(pkt.readByte());
        config.setBoundaryChunkIntervalX(pkt.readByte());
        config.setBoundaryChunkIntervalZ(pkt.readByte());

        config.setGapWidth(pkt.readByte());
        config.setGapPreset(DimensionConfig.GapPreset.fromOrdinal(pkt.readByte()));
        config.setGapBlockA(readString(pkt));
        config.setGapMetaA(pkt.readByte());
        config.setGapBlockB(readString(pkt));
        config.setGapMetaB(pkt.readByte());
        config.setGapBlockC(readString(pkt));
        config.setGapMetaC(pkt.readByte());
        config.setApplyToAllSurfaceLayers(pkt.readBoolean());

        config.setCenterEnabled(pkt.readBoolean());
        config.setCenterDirection(DimensionConfig.CenterDirection.fromOrdinal(pkt.readByte()));
        config.setCenterBlock(readString(pkt));
        config.setCenterMeta(pkt.readByte());
    }

    /**
     * UTF-8 string with a varint length: {@link net.minecraft.network.PacketBuffer} is not available on both sides in
     * exactly the same shape, so this module does its own encoding on a plain {@link ByteBuf}.
     */
    static void writeString(ByteBuf pkt, String str) {
        if (str == null) {
            str = "";
        }
        byte[] bytes = str.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        writeVarInt(pkt, bytes.length);
        pkt.writeBytes(bytes);
    }

    static String readString(ByteBuf pkt) {
        int len = readVarInt(pkt);
        if (len < 0 || len > 32767) {
            throw new io.netty.handler.codec.DecoderException("Bad string length " + len);
        }
        byte[] bytes = new byte[len];
        pkt.readBytes(bytes);
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }

    static void writeVarInt(ByteBuf buf, int value) {
        while ((value & 0xFFFFFF80) != 0) {
            buf.writeByte(value & 0x7F | 0x80);
            value >>>= 7;
        }
        buf.writeByte(value);
    }

    static int readVarInt(ByteBuf buf) {
        int i = 0;
        int j = 0;
        while (true) {
            byte b0 = buf.readByte();
            i |= (b0 & 127) << j++ * 7;
            if (j > 5) {
                throw new RuntimeException("VarInt too big");
            }
            if ((b0 & 128) != 128) {
                break;
            }
        }
        return i;
    }

    public static DimensionConfig fromPacket(ByteBuf pkt) {
        DimensionConfig config = new DimensionConfig();
        readInto(config, pkt);
        return config;
    }

    private static ArrayList<FlatLayerInfo> readLayers(ByteBuf pkt) {
        int layerCount = pkt.readShort();
        ArrayList<FlatLayerInfo> layers = new ArrayList<>(layerCount);
        int y = 0;
        for (int layerI = 0; layerI < layerCount; ++layerI) {
            int blockId = pkt.readInt();
            int meta = pkt.readByte();
            int count = pkt.readShort();
            Block block = Block.getBlockById(blockId);
            if (block == null) {
                block = net.minecraft.init.Blocks.AIR;
            }
            FlatLayerInfo info = new FlatLayerInfo(3, count, block, MathHelper.clamp(meta, 0, 15));
            info.setMinY(y);
            layers.add(info);
            y += count;
        }
        return layers;
    }
}
