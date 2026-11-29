package me.eigenraven.personalspace.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import me.eigenraven.personalspace.PersonalSpaceMod;

public class PortalBlock extends Block implements ITileEntityProvider {

    private static final AxisAlignedBB BOUNDS = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.75D, 1.0D);

    public PortalBlock() {
        super(Material.ROCK);
        this.setHardness(25.0F);
        this.setResistance(6000000.0F);
        this.setLightOpacity(0);
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isNormalCube(IBlockState state, IBlockAccess world, BlockPos pos) {
        return false;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return BOUNDS;
    }

    @Nullable
    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
        return BOUNDS;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int metadata) {
        return new PortalTileEntity();
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        if (world.isRemote) {
            PersonalSpaceMod.proxy.openPortalGui(world, pos.getX(), pos.getY(), pos.getZ());
            return true;
        } else {
            TileEntity wte = world.getTileEntity(pos);
            if (!(wte instanceof PortalTileEntity)) {
                return false;
            }
            PortalTileEntity te = (PortalTileEntity) wte;
            if (te.active && !player.isSneaking() && player instanceof EntityPlayerMP) {
                te.transport((EntityPlayerMP) player);
                return true;
            }
        }
        return true;
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer,
            ItemStack fromItem) {
        TileEntity wte = world.getTileEntity(pos);
        if (!(wte instanceof PortalTileEntity)) {
            return;
        }
        PortalTileEntity te = (PortalTileEntity) wte;
        double dx = placer.posX - (double) pos.getX();
        double dz = placer.posZ - (double) pos.getZ();
        if (Math.abs(dx) > Math.abs(dz)) {
            te.facing = (dx > 0) ? EnumFacing.EAST : EnumFacing.WEST;
        } else {
            te.facing = (dz > 0) ? EnumFacing.SOUTH : EnumFacing.NORTH;
        }
        if (world.isRemote) {
            return;
        }
        if (fromItem.hasTagCompound()) {
            te.readFromNBT(fromItem.getTagCompound());
            EntityPlayerMP player = null;
            if (placer instanceof EntityPlayerMP) {
                player = (EntityPlayerMP) placer;
            }
            te.linkOtherPortal(false, player);
        }
        te.markDirty();
    }

    ItemStack getItemStack(World w, BlockPos pos) {
        ItemStack drop = new ItemStack(PersonalSpaceMod.BLOCK_PORTAL);
        TileEntity wte = w.getTileEntity(pos);
        if (wte instanceof PortalTileEntity) {
            PortalTileEntity te = (PortalTileEntity) wte;
            NBTTagCompound tag = new NBTTagCompound();
            te.writeToNBT(tag);
            tag.removeTag("x");
            tag.removeTag("y");
            tag.removeTag("z");
            tag.removeTag("facing");
            drop.setTagCompound(tag);
        }
        return drop;
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state,
            int fortune) {
        if (world instanceof World) {
            drops.add(getItemStack((World) world, pos));
        } else {
            drops.add(new ItemStack(PersonalSpaceMod.BLOCK_PORTAL));
        }
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos,
            EntityPlayer player) {
        return getItemStack(world, pos);
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player,
            boolean willHarvest) {
        // Drop our configured item immediately so the tile entity data is not lost.
        if (willHarvest && !world.isRemote) {
            List<ItemStack> drops = new ArrayList<>(1);
            drops.add(getItemStack(world, pos));
            for (ItemStack stack : drops) {
                spawnAsEntity(world, pos, stack);
            }
        }
        world.setBlockToAir(pos);
        return true;
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    @Override
    public PortalBlock setCreativeTab(CreativeTabs tab) {
        super.setCreativeTab(tab);
        return this;
    }

    @Override
    public boolean isToolEffective(String type, IBlockState state) {
        return "pickaxe".equals(type);
    }
}
