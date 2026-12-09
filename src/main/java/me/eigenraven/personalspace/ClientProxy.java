package me.eigenraven.personalspace;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import me.eigenraven.personalspace.block.PortalTileEntity;
import me.eigenraven.personalspace.block.RenderPortal;
import me.eigenraven.personalspace.gui.GuiEditWorld;
import me.eigenraven.personalspace.net.Packets;

@Mod.EventBusSubscriber(Side.CLIENT)
public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        net.minecraftforge.fml.client.registry.ClientRegistry
                .bindTileEntitySpecialRenderer(PortalTileEntity.class, new RenderPortal());
    }

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);
    }

    // register server commands in this event handler
    @Override
    public void serverStarting(net.minecraftforge.fml.common.event.FMLServerStartingEvent event) {
        super.serverStarting(event);
    }

    @Override
    public void serverStarted(net.minecraftforge.fml.common.event.FMLServerStartedEvent event) {
        super.serverStarted(event);
    }

    @Override
    public void serverStopping(net.minecraftforge.fml.common.event.FMLServerStoppingEvent event) {
        super.serverStopping(event);
    }

    @Override
    public void serverStopped(net.minecraftforge.fml.common.event.FMLServerStoppedEvent event) {
        super.serverStopped(event);
    }

    @Override
    public void openPortalGui(net.minecraft.world.World world, int x, int y, int z) {
        if (world == null) {
            return;
        }
        TileEntity wte = world.getTileEntity(new net.minecraft.util.math.BlockPos(x, y, z));
        if (!(wte instanceof PortalTileEntity)) {
            return;
        }
        PortalTileEntity te = (PortalTileEntity) wte;
        net.minecraft.client.entity.EntityPlayerSP player = net.minecraft.client.Minecraft.getMinecraft().player;
        if (player == null || player.world == null || player.world.provider == null) {
            return;
        }
        if (!te.active && player.world.provider.getDimension() != 0) {
            player.sendStatusMessage(
                    new net.minecraft.util.text.TextComponentString(
                            net.minecraft.client.resources.I18n.format("chat.overworldPersonalDimension")),
                    false);
            return;
        }
        if (!te.active || player.isSneaking()) {
            net.minecraft.client.Minecraft.getMinecraft().displayGuiScreen(new GuiEditWorld(te));
        }
    }

    @Override
    public void closePortalGui(PortalTileEntity owner) {
        net.minecraft.client.gui.GuiScreen screen = net.minecraft.client.Minecraft.getMinecraft().currentScreen;
        if (screen instanceof GuiEditWorld) {
            GuiEditWorld gui = (GuiEditWorld) screen;
            if (gui.tile == owner) {
                net.minecraft.client.Minecraft.getMinecraft().displayGuiScreen(null);
            }
        }
    }

    @Override
    public void handleWorldList(Packets.WorldListMessage message) {
        // Register the dimension ids immediately, on the network thread. Deferring this with addScheduledTask ran it
        // a tick later, but the client builds a WorldClient for a personal dimension as soon as SPacketRespawn arrives
        // - which can be the same tick - and that threw "Could not get provider type for dimension N". Registering
        // only touches the static DimensionManager tables, so it is safe to do here.
        for (int i = 0; i < message.dimIds.size(); i++) {
            message.dimConfigs.get(i).registerWithDimensionManager(message.dimIds.get(i), true);
        }
        // The config lists are read by the GUI, which must run on the client thread.
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            PersonalSpaceMod.clientAllowedBiomes = toList(message.allowedBiomes);
            PersonalSpaceMod.clientAllowedBlocks = toList(message.allowedBlocks);
            PersonalSpaceMod.clientAllowedBoundaryBlocks = toList(message.allowedBoundaryBlocks);
            PersonalSpaceMod.clientAllowedGapBlocks = toList(message.allowedGapBlocks);
            PersonalSpaceMod.clientAllowedCenterBlocks = toList(message.allowedCenterBlocks);
        });
    }

    private static List<String> toList(String[] values) {
        List<String> out = new ArrayList<>(values.length);
        for (String v : values) {
            if (v != null) {
                out.add(v);
            }
        }
        return out;
    }
}
