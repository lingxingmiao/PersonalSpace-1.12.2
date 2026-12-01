package me.eigenraven.personalspace.world;

import java.util.Arrays;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DimensionType;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.biome.BiomeProviderSingle;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.client.IRenderHandler;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import me.eigenraven.personalspace.CommonProxy;
import me.eigenraven.personalspace.PersonalSpaceMod;
import me.eigenraven.personalspace.config.Config;

/**
 * Based on WorldProviderEnd
 */
public class PersonalWorldProvider extends WorldProvider {

    DimensionConfig config;
    DimensionConfig.SkyType lastSkyType = null;

    public PersonalWorldProvider() {
        // Called by Forge, followed by setDimension
    }

    @Override
    protected void init() {
        getConfig();
        this.hasSkyLight = true;
        this.biomeProvider = new BiomeProviderSingle(net.minecraft.init.Biomes.PLAINS);
        // Match vanilla end-like lighting with a normal daylight ramp
        this.generateLightBrightnessTable();
    }

    public net.minecraft.world.World getWorldObj() {
        return this.world;
    }

    public DimensionConfig getConfig() {
        if (this.config == null) {
            boolean isClient = (this.world != null) ? this.world.isRemote
                    : net.minecraftforge.fml.common.FMLCommonHandler.instance()
                            .getEffectiveSide()
                            .isClient();
            if (Config.debugLogging) {
                PersonalSpaceMod.LOG.info(
                        "PersonalWorldProvider loading config for dim {}, client {}",
                        this.getDimension(),
                        isClient,
                        new Throwable());
            }
            this.config = DimensionConfig.getForDimension(this.getDimension(), isClient);
            if (this.config == null && isClient) {
                // The client can reach a personal dimension before the server's dimension list packet has been
                // processed (the dimension is entered during the connection handshake). Fall back to a default config
                // so the provider keeps working; the real one arrives moments later.
                this.config = new DimensionConfig();
                this.config.setAllowGenerationChanges(true);
                if (Config.debugLogging) {
                    PersonalSpaceMod.LOG.info(
                            "PersonalSpace: using a provisional config for client dimension {} until the server sends the real one",
                            this.getDimension());
                }
            }
            if (this.config == null) {
                PersonalSpaceMod.LOG.error(
                        "PersonalSpace couldn't find dimension config for dimension {}, detected side: {}\nknown client dimension IDs: {}\nknown server dimension IDs: {}\n",
                        this.getDimension(),
                        isClient ? "CLIENT" : "SERVER",
                        Arrays.toString(CommonProxy.getDimensionConfigObjects(true).keySet().toArray()),
                        Arrays.toString(CommonProxy.getDimensionConfigObjects(false).keySet().toArray()),
                        new Throwable());
            }
        }
        return this.config;
    }

    @Override
    public DimensionType getDimensionType() {
        return DimensionConfig.getOrCreateDimensionType();
    }

    @Override
    public IChunkGenerator createChunkGenerator() {
        return new PersonalChunkProvider(this, this.world.getSeed());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public Vec3d getFogColor(float sunAngle, float timeSinceLastTick) {
        if (getConfig().getDaylightCycle() == DimensionConfig.DaylightCycle.CYCLE) {
            // Vanilla WorldProvider#getFogColor is @SideOnly(CLIENT), so inline its maths.
            float f = net.minecraft.util.math.MathHelper.cos(sunAngle * ((float) Math.PI * 2F)) * 2.0F + 0.5F;
            f = net.minecraft.util.math.MathHelper.clamp(f, 0.0F, 1.0F);
            float f1 = 0.7529412F;
            float f2 = 0.84705883F;
            float f3 = 1.0F;
            f1 = f1 * (f * 0.94F + 0.06F);
            f2 = f2 * (f * 0.94F + 0.06F);
            f3 = f3 * (f * 0.91F + 0.09F);
            return new Vec3d((double) f1, (double) f2, (double) f3);
        }
        int baseColor = this.config.getSkyColor();

        float red = (float) (baseColor >> 16 & 255) / 255.0F;
        float green = (float) (baseColor >> 8 & 255) / 255.0F;
        float blue = (float) (baseColor & 255) / 255.0F;
        return new Vec3d((double) red, (double) green, (double) blue);
    }

    @Override
    public BlockPos getSpawnPoint() {
        return new BlockPos(8, Math.min(getConfig().getGroundLevel() + 2, this.world.getHeight() - 1), 8);
    }

    @Override
    public BlockPos getRandomizedSpawnPoint() {
        return getSpawnPoint();
    }

    @Override
    public BlockPos getSpawnCoordinate() {
        return new BlockPos(8, getAverageGroundLevel(), 8);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public Vec3d getSkyColor(Entity cameraEntity, float partialTicks) {
        if (getConfig().getDaylightCycle() == DimensionConfig.DaylightCycle.CYCLE) {
            return getFogColor(calculateCelestialAngle(this.world.getWorldTime(), partialTicks), partialTicks);
        }
        return getFogColor(0.0f, partialTicks);
    }

    @Override
    public boolean canRespawnHere() {
        return false;
    }

    @Override
    public boolean isSurfaceWorld() {
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public float getCloudHeight() {
        return getConfig().isCloudsEnabled() ? 128.0F : Float.NEGATIVE_INFINITY;
    }

    @Override
    public boolean canCoordinateBeSpawn(int x, int z) {
        BlockPos pos = new BlockPos(x, 0, z);
        return this.world.getGroundAboveSeaLevel(pos).getMaterial().blocksMovement();
    }

    @Override
    public int getAverageGroundLevel() {
        return getConfig().getGroundLevel();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean doesXZShowFog(int x, int z) {
        return false;
    }

    @Override
    public boolean isSkyColored() {
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public double getVoidFogYFactor() {
        return 1.0D;
    }

    @Override
    public String getSaveFolder() {
        String name = getConfig().getSaveDir(this.getDimension());
        if (Config.debugLogging) {
            PersonalSpaceMod.LOG.info("Save folder for dim id {} is {}", this.getDimension(), name, new Throwable());
        }
        return name;
    }

    @Override
    public boolean isDaytime() {
        if (getConfig().getDaylightCycle() == DimensionConfig.DaylightCycle.CYCLE) {
            // World#isDaytime() delegates straight back to this provider, so use the vanilla condition directly.
            return this.world.getSkylightSubtracted() < 4;
        }

        return !this.getConfig().isNightTime();
    }

    @Override
    public float getSunBrightnessFactor(float par1) {
        if (this.getConfig().isNightTime()) {
            return 0.0F;
        }
        float f = vanillaCelestialAngle(par1);
        float f1 = 1.0F - (net.minecraft.util.math.MathHelper.cos(f * ((float) Math.PI * 2F)) * 2.0F + 0.5F);
        f1 = net.minecraft.util.math.MathHelper.clamp(f1, 0.0F, 1.0F);
        f1 = 1.0F - f1;
        f1 = (float) ((double) f1 * (1.0D - (double) (this.world.getRainStrength(par1) * 5.0F) / 16.0D));
        f1 = (float) ((double) f1 * (1.0D - (double) (this.world.getThunderStrength(par1) * 5.0F) / 16.0D));
        return f1;
    }

    @Override
    public float getSunBrightness(float par1) {
        if (getConfig().getDaylightCycle() == DimensionConfig.DaylightCycle.CYCLE) {
            float f = vanillaCelestialAngle(par1);
            float f1 = 1.0F - (net.minecraft.util.math.MathHelper.cos(f * ((float) Math.PI * 2F)) * 2.0F + 0.2F);
            f1 = net.minecraft.util.math.MathHelper.clamp(f1, 0.0F, 1.0F);
            f1 = 1.0F - f1;
            return f1 * 0.2F + 0.2F;
        }

        return this.getConfig().isNightTime() ? 0.2F : 1.0F;
    }

    @Override
    public float getStarBrightness(float par1) {
        if (getConfig().getDaylightCycle() == DimensionConfig.DaylightCycle.CYCLE) {
            float f = vanillaCelestialAngle(par1);
            float f1 = 1.0F - (net.minecraft.util.math.MathHelper.cos(f * ((float) Math.PI * 2F)) * 2.0F + 0.25F);
            f1 = net.minecraft.util.math.MathHelper.clamp(f1, 0.0F, 1.0F);
            return f1 * f1 * 0.5F;
        }
        return getConfig().getStarBrightness();
    }

    @Override
    public float calculateCelestialAngle(long p_76563_1_, float p_76563_3_) {
        if (getConfig().getDaylightCycle() == DimensionConfig.DaylightCycle.CYCLE)
            return super.calculateCelestialAngle(p_76563_1_, p_76563_3_);

        return this.getConfig().isNightTime() ? 0.5f : 0.0f;
    }

    @Override
    public void calculateInitialWeather() {
        if (this.getConfig().isWeatherEnabled()) {
            super.calculateInitialWeather();
        } else {
            this.world.rainingStrength = 0.0F;
            this.world.thunderingStrength = 0.0F;
            this.world.prevRainingStrength = 0.0F;
            this.world.prevThunderingStrength = 0.0F;
        }
    }

    @Override
    public void updateWeather() {
        if (!this.world.isRemote && !this.getConfig().isWeatherEnabled()) {
            this.resetRainAndThunder();
            this.world.rainingStrength = 0.0F;
            this.world.thunderingStrength = 0.0F;
            this.world.prevRainingStrength = 0.0F;
            this.world.prevThunderingStrength = 0.0F;
        } else {
            super.updateWeather();
        }
    }

    @Override
    public boolean canDoLightning(Chunk chunk) {
        return this.getConfig().isWeatherEnabled();
    }

    @Override
    public boolean canDoRainSnowIce(Chunk chunk) {
        return this.getConfig().isWeatherEnabled();
    }

    @Override
    public boolean canBlockFreeze(BlockPos pos, boolean byWater) {
        return this.getConfig().isWeatherEnabled() && super.canBlockFreeze(pos, byWater);
    }

    @Override
    public boolean canSnowAt(BlockPos pos, boolean checkLight) {
        return this.getConfig().isWeatherEnabled() && super.canSnowAt(pos, checkLight);
    }

    /**
     * Vanilla celestial-angle maths. World#getCelestialAngle(partialTicks) delegates to this provider, so it cannot be
     * used from inside a provider override.
     */
    private float vanillaCelestialAngle(float partialTicks) {
        long worldTime = this.world.getWorldTime();
        int i = (int) (worldTime % 24000L);
        float f = ((float) i + partialTicks) / 24000.0F - 0.25F;
        if (f < 0.0F) {
            ++f;
        }
        if (f > 1.0F) {
            --f;
        }
        float f1 = 1.0F - (float) ((Math.cos((double) f * Math.PI) + 1.0D) / 2.0D);
        f = f + (f1 - f) / 3.0F;
        return f;
    }

    private void updateSkyType() {
        if (this.world == null || !this.world.isRemote) {
            return;
        }
        DimensionConfig.SkyType currentSkyType = getConfig().getSkyType();
        if (lastSkyType != currentSkyType) {
            lastSkyType = currentSkyType;
            Object sky = lastSkyType.makeSkyProvider();
            Object clouds = lastSkyType.makeCloudProvider();
            setSkyRenderer(sky instanceof IRenderHandler ? (IRenderHandler) sky : null);
            setCloudRenderer(clouds instanceof IRenderHandler ? (IRenderHandler) clouds : null);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IRenderHandler getSkyRenderer() {
        updateSkyType();
        return super.getSkyRenderer();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IRenderHandler getCloudRenderer() {
        updateSkyType();
        return super.getCloudRenderer();
    }
}

