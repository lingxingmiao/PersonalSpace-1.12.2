package me.eigenraven.personalspace;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketChangeGameState;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLInterModComms;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerAboutToStartEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.registries.IForgeRegistry;

import org.apache.commons.lang3.tuple.MutablePair;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.google.common.collect.Lists;

import me.eigenraven.personalspace.block.PortalBlock;
import me.eigenraven.personalspace.block.PortalEntityItem;
import me.eigenraven.personalspace.block.PortalItem;
import me.eigenraven.personalspace.block.PortalTileEntity;
import me.eigenraven.personalspace.config.Config;
import me.eigenraven.personalspace.net.Packets;
import me.eigenraven.personalspace.world.DimensionConfig;
import me.eigenraven.personalspace.world.PersonalWorldProvider;

@Mod(
        modid = PersonalSpaceMod.MODID,
        version = PersonalSpaceMod.VERSION,
        name = PersonalSpaceMod.MODNAME,
        acceptedMinecraftVersions = "[1.12,1.13)",
        dependencies = "after:appliedenergistics2;after:thaumcraft;after:galacticraftcore;after:natura")
public class PersonalSpaceMod {

    public static final String MODID = "personalspace";
    public static final String MODNAME = "PersonalSpace";
    public static final String VERSION = "1.1.4";

    public static final String DIM_METADATA_FILE = "personalspace_metadata.cfg";

    /** Shared {@link DimensionType} id used by every personal dimension; kept out of vanilla's 0/-1/1 range. */
    public static final int PERSONALSPACE_DIMENSION_TYPE_ID = -100;

    public static DimensionType DIMENSION_TYPE = null;

    @Mod.Instance
    public static PersonalSpaceMod INSTANCE;

    public static Logger LOG = LogManager.getLogger(MODID);

    @SidedProxy(
            clientSide = "me.eigenraven.personalspace.ClientProxy",
            serverSide = "me.eigenraven.personalspace.CommonProxy")
    public static CommonProxy proxy;

    public static PortalBlock BLOCK_PORTAL, BP_MIGRATION_2, BP_MIGRATION_3, BP_MIGRATION_4;

    public static final String CHANNEL = MODID;

    public static java.util.List<String> clientAllowedBlocks = Lists.newArrayList();
    public static java.util.List<String> clientAllowedBiomes = Lists.newArrayList();
    public static java.util.List<String> clientAllowedBoundaryBlocks = Lists.newArrayList();
    public static java.util.List<String> clientAllowedGapBlocks = Lists.newArrayList();
    public static java.util.List<String> clientAllowedCenterBlocks = Lists.newArrayList();

    private boolean stopping = false;
    private static Field worldInfoField = null;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        // Both mods create personal dimensions and would fight over dimension ids, so refuse to run alongside
        // UtilityWorlds instead of failing in confusing ways later.
        if (Loader.isModLoaded("utilityworlds")) {
            throw new RuntimeException(
                    "PersonalSpace cannot be loaded in the same instance as the UtilityWorlds mod, because it replaces its functionality. Please remove one of them.");
        }
        proxy.preInit(event);
        Packets.INSTANCE.register();

        BLOCK_PORTAL = new PortalBlock();
        BLOCK_PORTAL.setRegistryName(MODID, "personal_portal")
                .setTranslationKey("personal_portal");
        ForgeRegistries.BLOCKS.register(BLOCK_PORTAL);

        BP_MIGRATION_2 = new PortalBlock();
        BP_MIGRATION_2.setRegistryName(MODID, "personal_portal_migration2")
                .setTranslationKey("personal_portal_legacy");
        ForgeRegistries.BLOCKS.register(BP_MIGRATION_2);

        BP_MIGRATION_3 = new PortalBlock();
        BP_MIGRATION_3.setRegistryName(MODID, "personal_portal_migration3")
                .setTranslationKey("personal_portal_legacy");
        ForgeRegistries.BLOCKS.register(BP_MIGRATION_3);

        BP_MIGRATION_4 = new PortalBlock();
        BP_MIGRATION_4.setRegistryName(MODID, "personal_portal_migration4")
                .setTranslationKey("personal_portal_legacy");
        ForgeRegistries.BLOCKS.register(BP_MIGRATION_4);

        ForgeRegistries.ITEMS.register(new PortalItem(BLOCK_PORTAL).setRegistryName(MODID, "personal_portal"));
        ForgeRegistries.ITEMS
                .register(new PortalItem(BP_MIGRATION_2).setRegistryName(MODID, "personal_portal_migration2"));
        ForgeRegistries.ITEMS
                .register(new PortalItem(BP_MIGRATION_3).setRegistryName(MODID, "personal_portal_migration3"));
        ForgeRegistries.ITEMS
                .register(new PortalItem(BP_MIGRATION_4).setRegistryName(MODID, "personal_portal_migration4"));
        BLOCK_PORTAL.setCreativeTab(net.minecraft.creativetab.CreativeTabs.TRANSPORTATION);

        net.minecraftforge.fml.common.registry.GameRegistry
                .registerTileEntity(PortalTileEntity.class, new ResourceLocation(MODID, "personal_portal"));

        EntityEntry entry = EntityEntryBuilder.create()
                .entity(PortalEntityItem.class)
                .id(new ResourceLocation(MODID, "portal_item"), 1)
                .name("PortalItem")
                .tracker(64, 20, true)
                .build();
        ForgeRegistries.ENTITIES.register(entry);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.init(event);
        if (Loader.isModLoaded("appliedenergistics2")) {
            removeAe2Meteors();
        }

        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance().bus().register(this);
    }

    /**
     * AE2 integration without a hard dependency: reflectively fetch the AE2 world-gen registry and disable meteorite
     * generation inside personal dimensions.
     */
    private void removeAe2Meteors() {
        try {
            Class<?> aeApiClass = Class.forName("appeng.api.AEApi");
            Object aeApi = aeApiClass.getMethod("instance").invoke(null);
            if (aeApi == null) {
                return;
            }
            Object registries = aeApiClass.getMethod("registries").invoke(aeApi);
            Object worldgen = registries.getClass().getMethod("worldgen").invoke(registries);
            Class<?> worldGenTypeClass = Class.forName("appeng.api.features.IWorldGen$WorldGenType");
            Object meteorites = null;
            for (Object constant : worldGenTypeClass.getEnumConstants()) {
                if ("Meteorites".equals(constant.toString())) {
                    meteorites = constant;
                }
            }
            if (meteorites == null) {
                return;
            }
            Method disable = null;
            for (Method m : worldgen.getClass().getMethods()) {
                if ("disableWorldGenForProviderID".equals(m.getName())) {
                    disable = m;
                    break;
                }
            }
            if (disable == null) {
                return;
            }
            Class<?> providerClass = disable.getParameterTypes()[1];
            if (providerClass.isAssignableFrom(PersonalWorldProvider.class)) {
                disable.invoke(worldgen, meteorites, PersonalWorldProvider.class);
                LOG.info("Disabled AE2 meteorite worldgen for personal dimensions");
            }
        } catch (ClassNotFoundException e) {
            // AE2 not present
        } catch (Exception e) {
            LOG.warn("Couldn't disable AE2 meteorites in personal dimensions", e);
        }
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        proxy.postInit(event);
    }

    @Mod.EventHandler
    public void completeInit(FMLLoadCompleteEvent event) {
        proxy.completeInit(event);
        Config.validateBlocks();
    }

    @Mod.EventHandler
    public void serverAboutToStart(FMLServerAboutToStartEvent event) {
        stopping = false;
        proxy.serverAboutToStart(event);
        loadDimensionConfigs();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        proxy.serverStarting(event);
        event.registerServerCommand(new PersonalSpaceCommand());
    }

    /**
     * Locates the current save directory without forcing any world to load.
     * <p>
     * {@code DimensionManager.getCurrentSaveRootDirectory()} only answers once the overworld exists, and asking the
     * server for dimension 0 is not an option either: at {@code FMLServerAboutToStartEvent} Forge routes that through
     * {@code DimensionManager.initDimension}, which throws "Cannot Hotload Dim: Overworld is not Loaded!". So when the
     * path is not available yet this simply returns null and the caller retries later.
     */
    private static File resolveSaveDirectory() {
        File saveDir = DimensionManager.getCurrentSaveRootDirectory();
        if (saveDir != null && saveDir.isDirectory()) {
            return saveDir;
        }
        return null;
    }

    void loadDimensionConfigs() {
        try {
            deregisterDimensions(false);
            File saveDir = resolveSaveDirectory();
            if (saveDir == null || !saveDir.isDirectory()) {
                LOG.warn(
                        "PersonalSpace could not resolve the save directory yet; personal dimensions will be "
                                + "registered on the next server lifecycle event");
                return;
            }
            LOG.info("Searching for PS worlds at {}", saveDir.getPath());
            for (File dir : Objects.requireNonNull(saveDir.listFiles())) {
                if (!dir.isDirectory()) {
                    continue;
                }
                File dimConfig = new File(dir, DIM_METADATA_FILE);
                if (dimConfig.exists() && dimConfig.isFile()) {
                    try {
                        DimensionConfig dimCfg = new DimensionConfig();
                        int dimId = dimCfg.syncWithFile(dimConfig, false, 0);
                        dimCfg.setSaveDirOverride(dir.getName());
                        dimCfg.registerWithDimensionManager(dimId, false);
                        LOG.info("Loaded PersonalSpace world {} (at {})", dimId, dir.getName());
                    } catch (Exception e) {
                        LOG.error("Couldn't load personal dimension data from " + dimConfig.getPath(), e);
                    }
                    continue;
                }
                // Metadata not found, test for UW worlds.
                MutablePair<DimensionConfig, Integer> dc = DimensionConfig.fromUtilityWorldsWorld(dir.getName());
                if (dc != null) {
                    dc.getLeft().registerWithDimensionManager(dc.getRight(), false);
                    saveConfig(dc.getRight(), dc.getLeft());
                    LOG.info("Migrated world {} (at {}) from utilityworlds", dc.getRight(), dir.getName());
                }
            }
            bulkDimSettingsUpdate();
        } catch (Exception e) {
            LOG.error("Caught error while loading and registering personal space dimensions", e);
        }
    }

    private void saveConfig(int dimId, DimensionConfig config) throws IOException {
        File saveDir = DimensionManager.getCurrentSaveRootDirectory();
        if (saveDir == null || !saveDir.isDirectory()) {
            return;
        }
        saveDir = new File(saveDir, config.getSaveDir(dimId));
        if (!(saveDir.exists() && saveDir.isDirectory())) {
            if (!saveDir.mkdirs()) {
                throw new IOException(
                        "Couldn't create save directory for personal dimension " + config.getSaveDir(dimId));
            }
        }
        File dataFile = new File(saveDir, DIM_METADATA_FILE);
        config.syncWithFile(dataFile, true, dimId);
    }

    @SubscribeEvent
    public void worldLoad(WorldEvent.Load event) {
        if (event.getWorld().isRemote) return;
        if (!(event.getWorld().provider instanceof PersonalWorldProvider)) return;
        PersonalWorldProvider provider = (PersonalWorldProvider) event.getWorld().provider;
        DimensionConfig config = provider.getConfig();
        if (config == null) return;
        try {
            WorldInfo derivedInfo = event.getWorld().getWorldInfo();
            WorldInfo standaloneInfo = new WorldInfo(derivedInfo.cloneNBTCompound(null));
            // DerivedWorldInfo.cloneNBTCompound writes its own default fields, not the
            // delegate's values. Copy time/weather from the live getters which delegate correctly.
            standaloneInfo.setWorldTime(derivedInfo.getWorldTime());
            standaloneInfo.setRaining(derivedInfo.isRaining());
            standaloneInfo.setRainTime(derivedInfo.getRainTime());
            standaloneInfo.setThundering(derivedInfo.isThundering());
            standaloneInfo.setThunderTime(derivedInfo.getThunderTime());

            if (config.isTimeDataPersisted()) {
                config.applyTimeTo(standaloneInfo);
                LOG.info("Restored persisted time/weather for personal dimension {}", provider.getDimension());
            } else {
                config.captureTimeFrom(standaloneInfo);
                LOG.info(
                        "Initialized time/weather from overworld for personal dimension {} (first load)",
                        provider.getDimension());
            }

            if (!config.isWeatherEnabled()) {
                standaloneInfo.setRaining(false);
                standaloneInfo.setThundering(false);
            }

            if (worldInfoField == null) {
                worldInfoField = net.minecraftforge.fml.relauncher.ReflectionHelper
                        .findField(World.class, "worldInfo", "field_72986_A");
            }
            worldInfoField.set(event.getWorld(), standaloneInfo);
        } catch (Exception e) {
            LOG.error("Failed to decouple WorldInfo for dimension " + provider.getDimension(), e);
        }
    }

    @SubscribeEvent
    public void worldSave(WorldEvent.Save event) {
        if (event.getWorld().isRemote) return;
        if (!(event.getWorld().provider instanceof PersonalWorldProvider)) return;
        PersonalWorldProvider provider = (PersonalWorldProvider) event.getWorld().provider;
        DimensionConfig config = provider.getConfig();
        if (config == null) return;
        try {
            config.captureTimeFrom(event.getWorld().getWorldInfo());
            if (!config.needsSaving()) return;
            saveConfig(provider.getDimension(), config);
        } catch (Exception e) {
            LOG.fatal("Couldn't save personal dimension data for " + provider.getSaveFolder(), e);
        }
    }

    @SubscribeEvent
    public void playerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        WorldServer world = DimensionManager.getWorld(event.toDim);
        if (world == null || !(world.provider instanceof PersonalWorldProvider)) return;
        DimensionConfig config = ((PersonalWorldProvider) world.provider).getConfig();
        if (config == null || !config.isWeatherEnabled()) return;
        // Vanilla SPacketChangeGameState(1) "begin rain" resets client rainingStrength to 0, and
        // WorldClient.updateWeatherBody is a no-op so it never recovers.
        // State 7/8 set rainingStrength/thunderStrength without the reset.
        float rain = world.getRainStrength(1.0F);
        float thunder = world.getThunderStrength(1.0F);
        if (rain > 0.0F) {
            player.connection.sendPacket(new SPacketChangeGameState(7, rain));
        }
        if (thunder > 0.0F) {
            player.connection.sendPacket(new SPacketChangeGameState(8, thunder));
        }
    }

    @SubscribeEvent
    public void worldUnload(WorldEvent.Unload event) {
        if (stopping) return;
        if (event.getWorld().isRemote) return;
        if (!(event.getWorld().provider instanceof PersonalWorldProvider)) return;
        PersonalWorldProvider provider = (PersonalWorldProvider) event.getWorld().provider;
        DimensionConfig config = provider.getConfig();
        if (config == null) return;
        config.captureTimeFrom(event.getWorld().getWorldInfo());
        config.markDirty();
        try {
            saveConfig(provider.getDimension(), config);
        } catch (IOException e) {
            LOG.error("Couldn't save dimension " + provider.getDimension() + " on unload", e);
        }
    }

    private static final String NATURA_MODID = "natura";
    private static final String NATURA_IMC = "set-worldgen-overrides";
    private static final String NATURA_IMC_DIMS = "dimensions";
    private static final String NATURA_IMC_SETS = "settings";
    private static final int NATURA_DIM_WORLDGEN_CROP_BIT = 1;
    private static final int NATURA_DIM_WORLDGEN_CLOUD_BIT = 2;
    private static final int NATURA_DIM_WORLDGEN_TREE_BIT = 4;

    private static final String THAUMCRAFT_MODID = "Thaumcraft";
    private static Field thaumcraftDimensionBlacklist = null;

    private static int naturaConfigForDim(DimensionConfig config) {
        int gen = 0;
        if (config.isGeneratingVegetation()) {
            gen |= NATURA_DIM_WORLDGEN_CROP_BIT;
            gen |= NATURA_DIM_WORLDGEN_CLOUD_BIT;
        }
        if (config.isGeneratingTrees()) {
            gen |= NATURA_DIM_WORLDGEN_TREE_BIT;
        }
        return gen;
    }

    @SuppressWarnings("unchecked")
    private static HashMap<Integer, Integer> getThaumcraftDimensionBlacklist() {
        if (Loader.isModLoaded(THAUMCRAFT_MODID)) {
            try {
                if (thaumcraftDimensionBlacklist == null) {
                    Class<?> klass = Class.forName("thaumcraft.common.lib.world.ThaumcraftWorldGenerator");
                    thaumcraftDimensionBlacklist = klass.getField("dimensionBlacklist");
                }
                return (HashMap<Integer, Integer>) thaumcraftDimensionBlacklist.get(null);
            } catch (ClassNotFoundException | NoSuchFieldException | IllegalAccessException e) {
                return null;
            }
        }
        return null;
    }

    private void bulkDimSettingsUpdate() {
        java.util.List<Integer> dimIds = new java.util.ArrayList<>();
        java.util.List<Integer> dimNaturaGens = new java.util.ArrayList<>();
        HashMap<Integer, Integer> tcBlacklist = getThaumcraftDimensionBlacklist();
        synchronized (CommonProxy.getDimensionConfigObjects(false)) {
            for (Map.Entry<Integer, DimensionConfig> e : CommonProxy.getDimensionConfigObjects(false).entrySet()) {
                int dimId = e.getKey();
                DimensionConfig config = e.getValue();
                if (config == null) {
                    continue;
                }
                dimIds.add(dimId);
                dimNaturaGens.add(naturaConfigForDim(config));
                if (tcBlacklist != null) {
                    if (config.isGeneratingTrees()) {
                        tcBlacklist.remove(dimId);
                    } else {
                        tcBlacklist.put(dimId, 1); // disable vegetation but not aura node functionality
                    }
                }
            }
        }
        if (Loader.isModLoaded(NATURA_MODID) && !dimIds.isEmpty()) {
            NBTTagCompound naturaImc = new NBTTagCompound();
            naturaImc.setIntArray(NATURA_IMC_DIMS, toIntArray(dimIds));
            naturaImc.setIntArray(NATURA_IMC_SETS, toIntArray(dimNaturaGens));
            FMLInterModComms.sendRuntimeMessage(this, NATURA_MODID, NATURA_IMC, naturaImc);
        }
    }

    private static int[] toIntArray(java.util.List<Integer> list) {
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = list.get(i);
        }
        return out;
    }

    public void onDimSettingsChangeServer(int dimId) {
        DimensionConfig config = DimensionConfig.getForDimension(dimId, false);
        if (config == null) {
            return;
        }
        HashMap<Integer, Integer> tcBlacklist = getThaumcraftDimensionBlacklist();
        if (tcBlacklist != null) {
            if (config.isGeneratingTrees()) {
                tcBlacklist.remove(dimId);
            } else {
                tcBlacklist.put(dimId, 0);
            }
        }
        if (Loader.isModLoaded(NATURA_MODID)) {
            NBTTagCompound naturaImc = new NBTTagCompound();
            naturaImc.setIntArray(NATURA_IMC_DIMS, new int[] { dimId });
            naturaImc.setIntArray(NATURA_IMC_SETS, new int[] { naturaConfigForDim(config) });
            FMLInterModComms.sendRuntimeMessage(this, NATURA_MODID, NATURA_IMC, naturaImc);
        }
    }

    private static boolean thermosLogged = false;

    public static boolean isInThermos() {
        try {
            Class.forName("thermos.ThermosRemapper");
            if (!thermosLogged) {
                thermosLogged = true;
                LOG.warn("Thermos detected, applying workarounds");
            }
            return true;
        } catch (ClassNotFoundException e) {
            if (!thermosLogged) {
                thermosLogged = true;
                LOG.info("Thermos not detected");
            }
            return false;
        }
    }

    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        proxy.serverStarted(event);
        // Safety net: if the save directory was not resolvable yet in serverAboutToStart (fresh world, where Forge has
        // not created the overworld at that point), register the personal dimensions now that it certainly exists.
        if (CommonProxy.getDimensionConfigObjects(false).isEmpty()) {
            loadDimensionConfigs();
        }
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        stopping = true;
        proxy.serverStopping(event);
        Map<Integer, DimensionConfig> configs = CommonProxy.getDimensionConfigObjects(false);
        synchronized (configs) {
            for (Map.Entry<Integer, DimensionConfig> e : configs.entrySet()) {
                DimensionConfig dimCfg = e.getValue();
                if (dimCfg == null) continue;
                WorldServer world = DimensionManager.getWorld(e.getKey());
                if (world != null && !world.isRemote) {
                    dimCfg.captureTimeFrom(world.getWorldInfo());
                    dimCfg.markDirty();
                }
            }
            // Save all dirty configs
            for (Map.Entry<Integer, DimensionConfig> e : configs.entrySet()) {
                DimensionConfig dimCfg = e.getValue();
                if (dimCfg == null || !dimCfg.needsSaving()) continue;
                try {
                    saveConfig(e.getKey(), dimCfg);
                } catch (IOException ex) {
                    LOG.error("Couldn't save dimension " + e.getKey(), ex);
                }
            }
        }
    }

    private void deregisterDimensions(boolean isClient) {
        Map<Integer, DimensionConfig> configs = CommonProxy.getDimensionConfigObjects(isClient);
        synchronized (configs) {
            for (Integer dimId : new java.util.ArrayList<>(configs.keySet())) {
                if (DimensionManager.isDimensionRegistered(dimId)) {
                    LOG.info("Deregistering PersonalSpace dimension {}", dimId);
                    DimensionManager.unregisterDimension(dimId);
                }
            }
            configs.clear();
        }
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        stopping = false;
        proxy.serverStopped(event);
        deregisterDimensions(false);
        if (FMLCommonHandler.instance().getSide() == Side.CLIENT) {
            deregisterDimensions(true);
        }
    }

    /**
     * Push the dimension list to a player as soon as they join, so the portal GUI knows the available blocks/biomes.
     */
    @SubscribeEvent
    public void playerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            Packets.INSTANCE.sendWorldListTo((EntityPlayerMP) event.player);
        }
    }

    /**
     * Sends the dimension list as early as possible.
     * <p>
     * The client builds a WorldClient through {@code DimensionManager.createProviderFor} when it receives
     * {@code SPacketRespawn} for a personal dimension, so the ids must be registered before the player is ever moved
     * into one. {@code PlayerLoggedInEvent} can fire after that packet on a fast connection, hence this earlier hook
     * as well; the login hook stays as a fallback for clients that were already connected.
     */
    @SubscribeEvent
    public void clientConnected(net.minecraftforge.fml.common.network.FMLNetworkEvent.ServerConnectionFromClientEvent event) {
        net.minecraft.network.play.INetHandlerPlayServer handler = event.getHandler();
        if (handler instanceof net.minecraft.network.NetHandlerPlayServer) {
            net.minecraft.entity.player.EntityPlayerMP player =
                    ((net.minecraft.network.NetHandlerPlayServer) handler).player;
            if (player != null) {
                Packets.INSTANCE.sendWorldListTo(player);
            }
        }
    }
    @SubscribeEvent
    public void clientDisconnectionHandler(net.minecraftforge.fml.common.network.FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        // clear all dynamic dimensions on disconnection
        deregisterDimensions(true);
        deregisterDimensions(false);
    }

    /**
     * 1.12.2 migration hook: remaps the UtilityWorlds portal blocks to ours so old worlds keep their portals.
     */
    @SubscribeEvent
    public void missingMappings(RegistryEvent.MissingMappings<net.minecraft.block.Block> event) {
        remapMissing(event, ForgeRegistries.BLOCKS);
    }

    @SubscribeEvent
    public void missingMappingsItems(RegistryEvent.MissingMappings<net.minecraft.item.Item> event) {
        remapMissing(event, ForgeRegistries.ITEMS);
    }

    private <T extends net.minecraftforge.registries.IForgeRegistryEntry<T>> void remapMissing(
            RegistryEvent.MissingMappings<T> event, IForgeRegistry<T> registry) {
        for (RegistryEvent.MissingMappings.Mapping<T> mapping : event.getAllMappings()) {
            String name = mapping.key.toString();
            if (!name.startsWith("utilityworlds:")) {
                continue;
            }
            String remapped;
            switch (name) {
                case "utilityworlds:uw_portal_mining":
                    remapped = "personal_portal";
                    break;
                case "utilityworlds:uw_portal_void":
                    remapped = "personal_portal_migration2";
                    break;
                case "utilityworlds:uw_portal_garden":
                    remapped = "personal_portal_migration3";
                    break;
                case "utilityworlds:uw_portal_return":
                    remapped = "personal_portal_migration4";
                    break;
                default:
                    continue;
            }
            T target = registry.getValue(new ResourceLocation(MODID, remapped));
            if (target != null) {
                mapping.remap(target);
            }
        }
    }
    public static void debug(String message) {
        LOG.debug(message);
    }

    public static void info(String message) {
        LOG.info(message);
    }

    public static void warn(String message) {
        LOG.warn(message);
    }

    public static void error(String message) {
        LOG.error(message);
    }
}
