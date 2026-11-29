package me.eigenraven.personalspace.net;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

import me.eigenraven.personalspace.CommonProxy;
import me.eigenraven.personalspace.PersonalSpaceMod;
import me.eigenraven.personalspace.block.PortalTileEntity;
import me.eigenraven.personalspace.config.Config;
import me.eigenraven.personalspace.world.DimensionConfig;
import me.eigenraven.personalspace.world.DimensionConfigPackets;

/**
 * Replaces the 1.7.10 CodeChickenLib PacketCustom transport with Forge's SimpleNetworkWrapper.
 */
public final class Packets {

    public static final Packets INSTANCE = new Packets();

    private static final int ID_WORLD_LIST = 0;
    private static final int ID_CHANGE_WORLD_SETTINGS = 1;

    private SimpleNetworkWrapper channel;
    private boolean registered = false;

    private Packets() {}

    public void register() {
        if (registered) {
            return;
        }
        registered = true;
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(PersonalSpaceMod.CHANNEL);
        channel.registerMessage(WorldListHandler.class, WorldListMessage.class, ID_WORLD_LIST, Side.CLIENT);
        channel.registerMessage(
                ChangeSettingsHandler.class,
                ChangeSettingsMessage.class,
                ID_CHANGE_WORLD_SETTINGS,
                Side.SERVER);
    }

    public SimpleNetworkWrapper getChannel() {
        return channel;
    }

    // ------------------------------------------------------------------
    // World list (server -> client)
    // ------------------------------------------------------------------

    public static class WorldListMessage implements IMessage {

        public String[] allowedBiomes = new String[0];
        public String[] allowedBlocks = new String[0];
        public String[] allowedBoundaryBlocks = new String[0];
        public String[] allowedGapBlocks = new String[0];
        public String[] allowedCenterBlocks = new String[0];
        public final List<Integer> dimIds = new ArrayList<>();
        public final List<DimensionConfig> dimConfigs = new ArrayList<>();

        public WorldListMessage() {}

        @Override
        public void fromBytes(io.netty.buffer.ByteBuf buf) {
            allowedBiomes = readStringList(buf);
            allowedBlocks = readStringList(buf);
            allowedBoundaryBlocks = readStringList(buf);
            allowedGapBlocks = readStringList(buf);
            allowedCenterBlocks = readStringList(buf);
            int count = buf.readInt();
            for (int i = 0; i < count; i++) {
                int dimId = buf.readInt();
                DimensionConfig cfg = DimensionConfigPackets.fromPacket(buf);
                dimIds.add(dimId);
                dimConfigs.add(cfg);
            }
        }

        @Override
        public void toBytes(io.netty.buffer.ByteBuf buf) {
            writeStringList(buf, Config.allowedBiomes, true);
            writeStringList(buf, Config.allowedBlocks, false);
            writeStringList(buf, Config.allowedBoundaryBlocks, false);
            writeStringList(buf, Config.allowedGapBlocks, false);
            writeStringList(buf, Config.allowedCenterBlocks, false);
            List<Integer> validIds = new ArrayList<>();
            List<DimensionConfig> validConfigs = new ArrayList<>();
            synchronized (CommonProxy.getDimensionConfigObjects(false)) {
                for (Integer id : CommonProxy.getDimensionConfigObjects(false).keySet()) {
                    DimensionConfig cfg = CommonProxy.getDimensionConfigObjects(false).get(id);
                    if (id != null && cfg != null) {
                        validIds.add(id);
                        validConfigs.add(cfg);
                    }
                }
            }
            buf.writeInt(validIds.size());
            for (int i = 0; i < validIds.size(); i++) {
                buf.writeInt(validIds.get(i));
                DimensionConfigPackets.write(validConfigs.get(i), buf);
            }
        }
    }

    public static class WorldListHandler implements IMessageHandler<WorldListMessage, IMessage> {

        @Override
        public IMessage onMessage(WorldListMessage message, MessageContext ctx) {
            PersonalSpaceMod.proxy.handleWorldList(message);
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Settings change (client -> server)
    // ------------------------------------------------------------------

    public static class ChangeSettingsMessage implements IMessage {

        public int dimId;
        public int x, y, z;
        public String layersString;
        public String biome;
        public int skyColor;
        public float starBrightness;
        public int daylightCycle;
        public int skyType;
        public boolean clouds;
        public boolean weather;
        public boolean trees;
        public boolean vegetation;
        public boolean allowGenerationChanges;

        public String boundaryBlockA, boundaryBlockB;
        public int boundaryMetaA, boundaryMetaB, boundaryIntervalX, boundaryIntervalZ;
        public int gapWidth, gapPreset;
        public String gapBlockA, gapBlockB, gapBlockC;
        public int gapMetaA, gapMetaB, gapMetaC;
        public boolean applyToAllSurfaceLayers;
        public boolean centerEnabled;
        public int centerDirection;
        public String centerBlock;
        public int centerMeta;

        public ChangeSettingsMessage() {}

        public ChangeSettingsMessage(PortalTileEntity tile, DimensionConfig cfg) {
            this.dimId = tile.getWorld().provider.getDimension();
            BlockPos pos = tile.getPos();
            this.x = pos.getX();
            this.y = pos.getY();
            this.z = pos.getZ();
            this.layersString = cfg.getLayersAsString();
            this.biome = cfg.getBiomeId();
            this.skyColor = cfg.getSkyColor();
            this.starBrightness = cfg.getStarBrightness();
            this.daylightCycle = cfg.getDaylightCycle().ordinal();
            this.skyType = cfg.getSkyType().ordinal();
            this.clouds = cfg.isCloudsEnabled();
            this.weather = cfg.isWeatherEnabled();
            this.trees = cfg.isGeneratingTrees();
            this.vegetation = cfg.isGeneratingVegetation();
            this.allowGenerationChanges = cfg.getAllowGenerationChanges();
            this.boundaryBlockA = cfg.getBoundaryBlockA();
            this.boundaryBlockB = cfg.getBoundaryBlockB();
            this.boundaryMetaA = cfg.getBoundaryMetaA();
            this.boundaryMetaB = cfg.getBoundaryMetaB();
            this.boundaryIntervalX = cfg.getBoundaryChunkIntervalX();
            this.boundaryIntervalZ = cfg.getBoundaryChunkIntervalZ();
            this.gapWidth = cfg.getGapWidth();
            this.gapPreset = cfg.getGapPreset().ordinal();
            this.gapBlockA = cfg.getGapBlockA();
            this.gapBlockB = cfg.getGapBlockB();
            this.gapBlockC = cfg.getGapBlockC();
            this.gapMetaA = cfg.getGapMetaA();
            this.gapMetaB = cfg.getGapMetaB();
            this.gapMetaC = cfg.getGapMetaC();
            this.applyToAllSurfaceLayers = cfg.isApplyToAllSurfaceLayers();
            this.centerEnabled = cfg.isCenterEnabled();
            this.centerDirection = cfg.getCenterDirection().ordinal();
            this.centerBlock = cfg.getCenterBlock();
            this.centerMeta = cfg.getCenterMeta();
        }

        public DimensionConfig toConfig() {
            DimensionConfig cfg = new DimensionConfig();
            cfg.setLayers(layersString == null ? "" : layersString);
            cfg.setBiomeId(biome);
            cfg.setSkyColor(skyColor);
            cfg.setStarBrightness(starBrightness);
            cfg.setDaylightCycle(DimensionConfig.DaylightCycle.fromOrdinal(daylightCycle));
            cfg.setSkyType(DimensionConfig.SkyType.fromOrdinal(skyType));
            cfg.setCloudsEnabled(clouds);
            cfg.setWeatherEnabled(weather);
            cfg.setGeneratingTrees(trees);
            cfg.setGeneratingVegetation(vegetation);
            cfg.setAllowGenerationChanges(allowGenerationChanges);
            cfg.setBoundaryBlockA(boundaryBlockA);
            cfg.setBoundaryBlockB(boundaryBlockB);
            cfg.setBoundaryMetaA(boundaryMetaA);
            cfg.setBoundaryMetaB(boundaryMetaB);
            cfg.setBoundaryChunkIntervalX(boundaryIntervalX);
            cfg.setBoundaryChunkIntervalZ(boundaryIntervalZ);
            cfg.setGapWidth(gapWidth);
            cfg.setGapPreset(DimensionConfig.GapPreset.fromOrdinal(gapPreset));
            cfg.setGapBlockA(gapBlockA);
            cfg.setGapBlockB(gapBlockB);
            cfg.setGapBlockC(gapBlockC);
            cfg.setGapMetaA(gapMetaA);
            cfg.setGapMetaB(gapMetaB);
            cfg.setGapMetaC(gapMetaC);
            cfg.setApplyToAllSurfaceLayers(applyToAllSurfaceLayers);
            cfg.setCenterEnabled(centerEnabled);
            cfg.setCenterDirection(DimensionConfig.CenterDirection.fromOrdinal(centerDirection));
            cfg.setCenterBlock(centerBlock);
            cfg.setCenterMeta(centerMeta);
            return cfg;
        }

        @Override
        public void fromBytes(io.netty.buffer.ByteBuf buf) {
            this.dimId = buf.readInt();
            this.x = buf.readInt();
            this.y = buf.readInt();
            this.z = buf.readInt();
            this.layersString = readString(buf);
            this.biome = readString(buf);
            this.skyColor = buf.readInt();
            this.starBrightness = buf.readFloat();
            this.daylightCycle = buf.readByte();
            this.skyType = buf.readByte();
            this.clouds = buf.readBoolean();
            this.weather = buf.readBoolean();
            this.trees = buf.readBoolean();
            this.vegetation = buf.readBoolean();
            this.allowGenerationChanges = buf.readBoolean();
            this.boundaryBlockA = readString(buf);
            this.boundaryBlockB = readString(buf);
            this.boundaryMetaA = buf.readByte();
            this.boundaryMetaB = buf.readByte();
            this.boundaryIntervalX = buf.readByte();
            this.boundaryIntervalZ = buf.readByte();
            this.gapWidth = buf.readByte();
            this.gapPreset = buf.readByte();
            this.gapBlockA = readString(buf);
            this.gapBlockB = readString(buf);
            this.gapBlockC = readString(buf);
            this.gapMetaA = buf.readByte();
            this.gapMetaB = buf.readByte();
            this.gapMetaC = buf.readByte();
            this.applyToAllSurfaceLayers = buf.readBoolean();
            this.centerEnabled = buf.readBoolean();
            this.centerDirection = buf.readByte();
            this.centerBlock = readString(buf);
            this.centerMeta = buf.readByte();
        }

        @Override
        public void toBytes(io.netty.buffer.ByteBuf buf) {
            buf.writeInt(this.dimId);
            buf.writeInt(this.x);
            buf.writeInt(this.y);
            buf.writeInt(this.z);
            writeString(buf, this.layersString);
            writeString(buf, this.biome);
            buf.writeInt(this.skyColor);
            buf.writeFloat(this.starBrightness);
            buf.writeByte(this.daylightCycle);
            buf.writeByte(this.skyType);
            buf.writeBoolean(this.clouds);
            buf.writeBoolean(this.weather);
            buf.writeBoolean(this.trees);
            buf.writeBoolean(this.vegetation);
            buf.writeBoolean(this.allowGenerationChanges);
            writeString(buf, this.boundaryBlockA);
            writeString(buf, this.boundaryBlockB);
            buf.writeByte(this.boundaryMetaA);
            buf.writeByte(this.boundaryMetaB);
            buf.writeByte(this.boundaryIntervalX);
            buf.writeByte(this.boundaryIntervalZ);
            buf.writeByte(this.gapWidth);
            buf.writeByte(this.gapPreset);
            writeString(buf, this.gapBlockA);
            writeString(buf, this.gapBlockB);
            writeString(buf, this.gapBlockC);
            buf.writeByte(this.gapMetaA);
            buf.writeByte(this.gapMetaB);
            buf.writeByte(this.gapMetaC);
            buf.writeBoolean(this.applyToAllSurfaceLayers);
            buf.writeBoolean(this.centerEnabled);
            buf.writeByte(this.centerDirection);
            writeString(buf, this.centerBlock);
            buf.writeByte(this.centerMeta);
        }
    }

    public static class ChangeSettingsHandler implements IMessageHandler<ChangeSettingsMessage, IMessage> {

        @Override
        public IMessage onMessage(ChangeSettingsMessage message, MessageContext ctx) {
            final EntityPlayerMP sender = ctx.getServerHandler().player;
            if (sender == null) {
                return null;
            }
            final DimensionConfig cfg = message.toConfig();
            FMLCommonHandler.instance().getMinecraftServerInstance().addScheduledTask(() -> {
                if (sender.world == null || sender.world.provider.getDimension() != message.dimId) {
                    return;
                }
                TileEntity te = sender.world.getTileEntity(new BlockPos(message.x, message.y, message.z));
                if (te instanceof PortalTileEntity) {
                    ((PortalTileEntity) te).updateSettings(sender, cfg);
                }
            });
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Sending helpers
    // ------------------------------------------------------------------

    /** Sends the full world list + dimension configs to every connected client. */
    public void broadcastWorldList() {
        if (channel != null) {
            channel.sendToAll(new WorldListMessage());
        }
    }

    public void sendWorldListTo(EntityPlayerMP player) {
        if (channel != null && player != null) {
            channel.sendTo(new WorldListMessage(), player);
        }
    }

    public void sendChangeWorldSettings(PortalTileEntity tile, DimensionConfig config) {
        if (channel == null || tile == null || config == null || tile.getWorld() == null) {
            return;
        }
        channel.sendToServer(new ChangeSettingsMessage(tile, config));
    }

    // ------------------------------------------------------------------
    // Byte helpers
    // ------------------------------------------------------------------

    static void writeString(io.netty.buffer.ByteBuf buf, String str) {
        byte[] bytes = (str == null ? "" : str).getBytes(StandardCharsets.UTF_8);
        buf.writeInt(bytes.length);
        buf.writeBytes(bytes);
    }

    static String readString(io.netty.buffer.ByteBuf buf) {
        int len = buf.readInt();
        if (len < 0 || len > 327670) {
            throw new io.netty.handler.codec.DecoderException("Bad string length " + len);
        }
        byte[] bytes = new byte[len];
        buf.readBytes(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void writeStringList(io.netty.buffer.ByteBuf buf, java.util.Collection<String> values, boolean lowercase) {
        List<String> list = new ArrayList<>(values);
        buf.writeInt(list.size());
        for (String s : list) {
            writeString(buf, lowercase && s != null ? s.toLowerCase() : s);
        }
    }

    private static String[] readStringList(io.netty.buffer.ByteBuf buf) {
        int count = buf.readInt();
        String[] out = new String[Math.max(count, 0)];
        for (int i = 0; i < count; i++) {
            out[i] = readString(buf);
        }
        return out;
    }
}
