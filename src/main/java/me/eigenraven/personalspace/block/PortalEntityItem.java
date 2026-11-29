package me.eigenraven.personalspace.block;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

public class PortalEntityItem extends EntityItem {

    public PortalEntityItem(World world) {
        super(world);
    }

    public PortalEntityItem(World world, double x, double y, double z) {
        super(world, x, y, z);
    }

    public PortalEntityItem(World world, double x, double y, double z, ItemStack stack) {
        super(world, x, y, z, stack);
    }

    public PortalEntityItem(World world, Entity location, ItemStack itemstack) {
        super(world, location.posX, location.posY, location.posZ, itemstack);
        this.motionX = location.motionX;
        this.motionY = location.motionY;
        this.motionZ = location.motionZ;
        this.rotationPitch = location.rotationPitch;
        this.rotationYaw = location.rotationYaw;
        this.setPickupDelay(10);
    }

    @Override
    public boolean isEntityInvulnerable(DamageSource source) {
        // Only the void may destroy a portal item.
        if (source == DamageSource.OUT_OF_WORLD) {
            return false;
        }
        return true;
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float dmg) {
        if (src == DamageSource.OUT_OF_WORLD) {
            return super.attackEntityFrom(src, dmg);
        }
        return false;
    }
}

