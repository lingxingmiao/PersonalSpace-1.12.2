package me.eigenraven.personalspace.block;

import java.util.Random;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import me.eigenraven.personalspace.PersonalSpaceMod;
import me.eigenraven.personalspace.config.Config;
import me.eigenraven.personalspace.net.Packets;
import me.eigenraven.personalspace.world.DimensionConfig;
import me.eigenraven.personalspace.world.PersonalTeleporter;
import me.eigenraven.personalspace.world.PersonalWorldProvider;

public class PortalTileEntity extends TileEntity implements net.minecraft.util.ITickable {

    public static final EnumFacing DEFAULT_FACING = EnumFacing.NORTH;

    // Client-side book animation state (matches TileEntityEnchantmentTable fields)
    public int tickCount;
    public float pagePosition;
    public float prevPagePosition;
    public float pageTarget;
    public float pageVelocity;
    private static final Random RAND = new Random();

    public boolean active = false;
    public int targetDimId = 0;
    public int targetPosX = 8;
    public int targetPosY = 8;
    public int targetPosZ = 8;
    public EnumFacing targetFacing = DEFAULT_FACING;
    public EnumFacing facing = DEFAULT_FACING;

    public PortalTileEntity() {}

    /**
     * The book hovers above the (0.75 high) portal block and tilts outward, so the default render box - which is
     * derived from the collision shape - clips it and the book disappears after a chunk reload. Widen the box to
     * cover the whole block column plus some margin.
     */
    @Override
    public net.minecraft.util.math.AxisAlignedBB getRenderBoundingBox() {
        net.minecraft.util.math.BlockPos p = getPos();
        return new net.minecraft.util.math.AxisAlignedBB(
                p.getX() - 0.5D,
                p.getY() - 0.25D,
                p.getZ() - 0.5D,
                p.getX() + 1.5D,
                p.getY() + 1.75D,
                p.getZ() + 1.5D);
    }

    @Override
    public void update() {
        if (!world.isRemote) {
            // The portal block's item/tile state changes only through NBT sync.
            return;
        }

        prevPagePosition = pagePosition;

        if (RAND.nextInt(40) == 0) {
            float prev = pageTarget;
            do {
                pageTarget += (float) (RAND.nextInt(4) - RAND.nextInt(4));
            } while (prev == pageTarget);
        }

        ++tickCount;
        float delta = (pageTarget - pagePosition) * 0.4F;
        delta = MathHelper.clamp(delta, -0.2F, 0.2F);
        pageVelocity += (delta - pageVelocity) * 0.9F;
        pagePosition += pageVelocity;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        if (tag.hasKey("x") || tag.hasKey("y") || tag.hasKey("z")) {
            super.readFromNBT(tag);
        }
        boolean isLegacy = false;
        if (tag.hasKey("isReturnPortal")) {
            isLegacy = true;
            if (tag.getBoolean("isReturnPortal")) {
                this.targetDimId = 0;
            }
        }
        if (tag.hasKey("remoteDimensionId")) {
            isLegacy = true;
            this.targetDimId = tag.getInteger("remoteDimensionId");
        }
        if (tag.hasKey("remotePos")) {
            isLegacy = true;
            int[] pos_array = tag.getIntArray("remotePos");
            if (pos_array.length >= 3) {
                this.targetPosX = pos_array[0];
                this.targetPosY = pos_array[1];
                this.targetPosZ = pos_array[2];
            }
        }
        if (tag.hasKey("remoteDir")) {
            isLegacy = true;
            byte remoteDir = tag.getByte("remoteDir");
            switch (remoteDir) {
                case 0:
                    this.facing = EnumFacing.NORTH;
                    break;
                case 1:
                    this.facing = EnumFacing.EAST;
                    break;
                case 3:
                    this.facing = EnumFacing.WEST;
                    break;
                default:
                    this.facing = EnumFacing.SOUTH;
                    break;
            }
        }
        if (tag.hasKey("localDimensionId")) {
            isLegacy = true;
        }
        if (tag.hasKey("localDir")) {
            isLegacy = true;
        }

        if (tag.hasKey("active")) {
            this.active = tag.getBoolean("active");
        }
        if (tag.hasKey("target")) {
            int[] t_array = tag.getIntArray("target");
            if (t_array.length >= 4) {
                this.targetDimId = t_array[0];
                this.targetPosX = t_array[1];
                this.targetPosY = t_array[2];
                this.targetPosZ = t_array[3];
            }
        }
        if (tag.hasKey("facing")) {
            facing = facingFromOrdinal(tag.getInteger("facing"));
        }
        if (tag.hasKey("targetFacing")) {
            targetFacing = facingFromOrdinal(tag.getInteger("targetFacing"));
        }

        if (isLegacy) {
            this.active = true;
            PersonalSpaceMod.LOG.info(
                    "Migrated old UW portal to dim {} : target {},{},{}",
                    targetDimId,
                    targetPosX,
                    targetPosY,
                    targetPosZ);
            markDirty();
        }
    }

    /**
     * 1.7.10 ForgeDirection ordinals: DOWN, UP, NORTH, SOUTH, WEST, EAST. 1.12.2 EnumFacing is the same order, so the
     * mapping is a plain lookup with a sanity fallback.
     */
    private static EnumFacing facingFromOrdinal(int ord) {
        EnumFacing[] values = EnumFacing.values();
        if (ord < 0 || ord >= values.length) {
            return DEFAULT_FACING;
        }
        return values[ord];
    }

    @Override
    public void markDirty() {
        super.markDirty();
    }

    /**
     * Pushes the tile's data to nearby clients. Kept separate from markDirty(): calling notifyBlockUpdate from
     * markDirty() also fires during readFromNBT (i.e. while a chunk is loading), which rebroadcasts the tile and
     * disrupts the freshly loaded state.
     */
    public void syncToClients() {
        if (world != null && !world.isRemote) {
            world.notifyBlockUpdate(pos, world.getBlockState(pos), world.getBlockState(pos), 3);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setBoolean("active", this.active);
        tag.setIntArray("target", new int[] { this.targetDimId, this.targetPosX, this.targetPosY, this.targetPosZ });
        tag.setInteger("facing", this.facing.ordinal());
        tag.setInteger("targetFacing", this.targetFacing.ordinal());
        return tag;
    }

    /**
     * The client's {@code handleUpdateTag} feeds this straight into {@link #readFromNBT}, and {@code TileEntity}'s own
     * {@code readFromNBT} derives {@code pos} from the x/y/z tags. Stripping them (as an earlier version did) left the
     * client-side tile at (0,0,0), which broke anything position-dependent - notably the tile entity renderer.
     */
    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        NBTTagCompound tag = new NBTTagCompound();
        writeToNBT(tag);
        return new SPacketUpdateTileEntity(pos, 1, tag);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        readFromNBT(pkt.getNbtCompound());
        PersonalSpaceMod.proxy.closePortalGui(this);
    }

    public void transport(EntityPlayerMP player) {
        if (world.isRemote || !this.active || player == null) {
            return;
        }
        if (!DimensionManager.isDimensionRegistered(this.targetDimId)) {
            PersonalSpaceMod.LOG.warn(
                    "Player {} attempted to teleport to dimension {} which is not registered yet",
                    player.getGameProfile(),
                    this.targetDimId);
            return;
        }

        PersonalTeleporter tp = new PersonalTeleporter(this, (WorldServer) this.world);

        player.server.getPlayerList().transferPlayerToDimension(player, this.targetDimId, tp);
    }

    public int getTargetTeleportX() {
        return targetPosX + targetFacing.getXOffset();
    }

    public int getTargetTeleportY() {
        return targetPosY + targetFacing.getYOffset();
    }

    public int getTargetTeleportZ() {
        return targetPosZ + targetFacing.getZOffset();
    }

    public void linkOtherPortal(boolean spawnNewPortal, EntityPlayerMP player) {
        if (!this.active) {
            return;
        }
        if (world.isRemote) {
            return;
        }
        WorldServer otherWorld = DimensionManager.getWorld(this.targetDimId);
        if (otherWorld == null) {
            DimensionManager.initDimension(this.targetDimId);
            otherWorld = DimensionManager.getWorld(this.targetDimId);
        }
        if (otherWorld == null) {
            PersonalSpaceMod.LOG.fatal("Couldn't initialize world {}", this.targetDimId);
            return;
        }
        int otherX = targetPosX, otherY = targetPosY, otherZ = targetPosZ;
        searchloop: for (otherX = targetPosX - 1; otherX <= targetPosX + 1; otherX++) {
            for (otherY = targetPosY - 1; otherY <= targetPosY + 1; otherY++) {
                if (otherY < 0 || otherY > otherWorld.getHeight()) continue;
                for (otherZ = targetPosZ - 1; otherZ <= targetPosZ + 1; otherZ++) {
                    BlockPos check = new BlockPos(otherX, otherY, otherZ);
                    if (!otherWorld.isBlockLoaded(check)) {
                        otherWorld.getChunkProvider().provideChunk(otherX >> 4, otherZ >> 4);
                    }
                    if (otherWorld.getBlockState(check).getBlock() instanceof PortalBlock) {
                        break searchloop;
                    }
                }
            }
        }
        PortalTileEntity otherPortal = null;
        BlockPos otherPos = new BlockPos(otherX, otherY, otherZ);

        if (otherWorld.getBlockState(otherPos).getBlock() == PersonalSpaceMod.BLOCK_PORTAL) {
            TileEntity wte = otherWorld.getTileEntity(otherPos);
            if (wte instanceof PortalTileEntity) {
                otherPortal = (PortalTileEntity) wte;
            }
        } else if (spawnNewPortal) {
            otherX = targetPosX;
            otherY = targetPosY;
            otherZ = targetPosZ;
            otherPos = new BlockPos(otherX, otherY, otherZ);
            otherWorld.setBlockState(
                    otherPos,
                    PersonalSpaceMod.BLOCK_PORTAL.getDefaultState(),
                    3);
            otherPortal = (PortalTileEntity) otherWorld.getTileEntity(otherPos);
        }
        if (otherPortal != null) {
            otherPortal.active = true;
            DimensionConfig otherPortalDimCfg = DimensionConfig.getForDimension(otherPortal.targetDimId, false);
            if (otherPortal.targetDimId != world.provider.getDimension() && otherPortalDimCfg != null) {
                if (player != null) {
                    player.sendStatusMessage(
                            new TextComponentTranslation("chat.personalWorld.relinked.error"),
                            false);
                }
                return;
            }
            otherPortal.targetDimId = world.provider.getDimension();
            otherPortal.targetPosX = pos.getX();
            otherPortal.targetPosY = pos.getY();
            otherPortal.targetPosZ = pos.getZ();
            otherPortal.targetFacing = facing;
            otherPortal.markDirty();
            otherPortal.syncToClients();
            if (player != null) {
                player.sendStatusMessage(
                        new TextComponentTranslation("chat.personalWorld.relinked", targetDimId),
                        false);
            }
            PersonalSpaceMod.LOG.info(
                    "Linked portal at {}:{},{},{} to {}:{},{},{}",
                    targetDimId,
                    otherX,
                    otherY,
                    otherZ,
                    world.provider.getDimension(),
                    pos.getX(),
                    pos.getY(),
                    pos.getZ());
        }
    }

    public void updateSettings(EntityPlayerMP player, DimensionConfig unsafeConfig) {
        if (world.isRemote || player == null) {
            return;
        }
        if (!world.isBlockModifiable(player, pos)) {
            // permissions check
            player.sendStatusMessage(new TextComponentTranslation("chat.personalWorld.denied"), false);
            PersonalSpaceMod.LOG.warn(
                    "Player {} tried to modify settings for portal block @{},{},{} (dim {}, target dim {}), denied - spawn protection.",
                    player,
                    pos.getX(),
                    pos.getY(),
                    pos.getZ(),
                    world.provider.getDimension(),
                    targetDimId);
            return;
        }
        // Send a fake block break event to test permissions further
        if (Config.useBlockEventChecks) {
            BlockEvent.BreakEvent fakeBreakEvent = new BlockEvent.BreakEvent(
                    world,
                    pos,
                    world.getBlockState(pos),
                    player);
            if (MinecraftForge.EVENT_BUS.post(fakeBreakEvent)) {
                player.sendStatusMessage(new TextComponentTranslation("chat.personalWorld.denied"), false);
                PersonalSpaceMod.LOG.warn(
                        "Player {} tried to modify settings for portal block @{},{},{} (dim {}, target dim {}), denied - block permission.",
                        player,
                        pos.getX(),
                        pos.getY(),
                        pos.getZ(),
                        world.provider.getDimension(),
                        targetDimId);
                return;
            }
        }
        if (!DimensionConfig.canUseLayers(unsafeConfig.getLayersAsString(), false)) {
            player.sendStatusMessage(new TextComponentTranslation("chat.personalWorld.badLayers"), false);
            PersonalSpaceMod.LOG.warn(
                    "Player {} tried to modify settings for portal block @{},{},{} (dim {}, target dim {}), denied - using forbidden layers.",
                    player,
                    pos.getX(),
                    pos.getY(),
                    pos.getZ(),
                    world.provider.getDimension(),
                    targetDimId);
            return;
        }
        if (!DimensionConfig.canUseBiome(unsafeConfig.getBiomeId(), false)) {
            unsafeConfig.setBiomeId("Plains");
        }
        DimensionConfig sanitized = new DimensionConfig();
        sanitized.copyFrom(unsafeConfig, false, true, true);
        boolean createdNewDim = false;
        int targetDimId = 0;
        if (this.world.provider instanceof PersonalWorldProvider) {
            targetDimId = this.world.provider.getDimension();
        } else if (this.active) {
            targetDimId = this.targetDimId;
        }
        boolean changed = true;
        if (targetDimId > 0) {
            DimensionConfig realConfig = DimensionConfig.getForDimension(targetDimId, false);
            if (realConfig == null) {
                return;
            }
            changed = realConfig.copyFrom(sanitized, false, true, realConfig.getAllowGenerationChanges());
            realConfig.setAllowGenerationChanges(false);
            PersonalSpaceMod.INSTANCE.onDimSettingsChangeServer(targetDimId);
        } else {
            if (this.world.provider.getDimension() != 0) {
                return;
            }
            // create new dimension
            targetDimId = DimensionConfig.nextFreeDimId();
            sanitized.setAllowGenerationChanges(false);
            sanitized.registerWithDimensionManager(targetDimId, false);
            PersonalSpaceMod.INSTANCE.onDimSettingsChangeServer(targetDimId);
            this.active = true;
            this.targetDimId = targetDimId;
            this.targetPosY = sanitized.getGroundLevel() + 1;
            markDirty();
            syncToClients();
            createdNewDim = true;

            linkOtherPortal(true, player);
        }
        Packets.INSTANCE.broadcastWorldList();
        if (createdNewDim) {
            player.sendStatusMessage(new TextComponentTranslation("chat.personalWorld.created"), false);
        } else if (changed) {
            player.sendStatusMessage(new TextComponentTranslation("chat.personalWorld.updated"), false);
        }
    }
}
