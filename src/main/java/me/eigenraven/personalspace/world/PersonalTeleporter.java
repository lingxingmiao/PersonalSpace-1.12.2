package me.eigenraven.personalspace.world;

import net.minecraft.entity.Entity;
import net.minecraft.world.Teleporter;
import net.minecraft.world.WorldServer;

import me.eigenraven.personalspace.block.PortalTileEntity;

public class PersonalTeleporter extends Teleporter {

    int x, y, z;
    private PortalTileEntity sourceTeleporter;

    public PersonalTeleporter(WorldServer world, int x, int y, int z) {
        super(world);
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public PersonalTeleporter(PortalTileEntity sourceTeleporter, WorldServer world) {
        super(world);
        this.sourceTeleporter = sourceTeleporter;
        this.x = sourceTeleporter.getTargetTeleportX();
        this.y = sourceTeleporter.getTargetTeleportY();
        this.z = sourceTeleporter.getTargetTeleportZ();
    }

    @Override
    public void placeEntity(net.minecraft.world.World world, Entity entity, float yaw) {
        float newYaw = yaw;
        if (sourceTeleporter != null) {
            double dX = sourceTeleporter.targetPosX - sourceTeleporter.getTargetTeleportX();
            double dZ = sourceTeleporter.targetPosZ - sourceTeleporter.getTargetTeleportZ();
            double distanceXZ = Math.sqrt(dX * dX + dZ * dZ);
            if (distanceXZ > 1.0e-4) {
                double computed = Math.acos(dX / distanceXZ) * 180 / Math.PI - 90;
                if (dZ < 0) {
                    computed = computed - 180;
                }
                newYaw = (float) computed;
            }
        }

        entity.setLocationAndAngles(x + 0.5, y + 0.1, z + 0.5, newYaw, 0.0F);
        entity.motionX = 0.0F;
        entity.motionY = 0.0F;
        entity.motionZ = 0.0F;
        entity.fallDistance = 0.0F;
        entity.setPortal(net.minecraft.util.math.BlockPos.ORIGIN);
    }

    @Override
    public void placeInPortal(Entity entityIn, float rotationYaw) {
        placeEntity(world, entityIn, rotationYaw);
    }

    @Override
    public boolean placeInExistingPortal(Entity entityIn, float rotationYaw) {
        placeEntity(world, entityIn, rotationYaw);
        return true;
    }

    @Override
    public boolean makePortal(Entity entityIn) {
        return true;
    }

    @Override
    public void removeStalePortalLocations(long worldTime) {}
}
