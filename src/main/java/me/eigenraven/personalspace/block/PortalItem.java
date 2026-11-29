package me.eigenraven.personalspace.block;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;

public class PortalItem extends ItemBlock {

    public PortalItem(Block block) {
        super(block);
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack itemStack, @Nullable World world, List<String> list, ITooltipFlag flag) {
        if (itemStack.getTagCompound() != null) {
            int[] target = itemStack.getTagCompound().getIntArray("target");
            if (target.length >= 4) {
                list.add(String.format("DIM%d: %d, %d, %d", target[0], target[1], target[2], target[3]));
            }
        }
    }

    @Override
    public boolean hasEffect(ItemStack itemStack) {
        return itemStack != null && itemStack.getTagCompound() != null && itemStack.getTagCompound().hasKey("target");
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
            EnumFacing clickSide, float hitX, float hitY, float hitZ) {
        for (int xc = pos.getX() - 2; xc <= pos.getX() + 2; xc++) {
            for (int yc = pos.getY() - 2; yc <= pos.getY() + 2; yc++) {
                for (int zc = pos.getZ() - 2; zc <= pos.getZ() + 2; zc++) {
                    BlockPos check = new BlockPos(xc, yc, zc);
                    if (world.isBlockLoaded(check)) {
                        if (world.getBlockState(check).getBlock() instanceof PortalBlock) {
                            if (!world.isRemote && player != null) {
                                player.sendStatusMessage(
                                        new TextComponentTranslation("chat.personalWorld.proximity"),
                                        false);
                            }
                            return EnumActionResult.FAIL;
                        }
                    }
                }
            }
        }
        return super.onItemUse(player, world, pos, hand, clickSide, hitX, hitY, hitZ);
    }

    /**
     * Prevents despawning of portals on the ground
     */
    @Override
    public int getEntityLifespan(ItemStack itemStack, World world) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean hasCustomEntity(ItemStack stack) {
        return true;
    }

    /**
     * Override the portal item entity to be indestructible by fire, lava, cactus, explosion etc. damage
     */
    @Override
    public Entity createEntity(World world, Entity location, ItemStack itemstack) {
        return new PortalEntityItem(world, location, itemstack);
    }
}
