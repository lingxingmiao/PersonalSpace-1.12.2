package me.eigenraven.personalspace.client;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

import me.eigenraven.personalspace.PersonalSpaceMod;

/**
 * Registers the inventory models for the portal items.
 * <p>
 * In 1.12.2 an {@code ItemBlock} has no implicit item model: {@code ItemModelMesher} only knows the items listed in its
 * lookup table, and Forge does not populate that table for modded items. Without the registration below the mesher
 * returns {@code null} and silently falls back to {@code ModelManager.getMissingModel()} - the black-and-purple cube -
 * without printing anything to the log, which is why the item looked broken while every model actually loaded.
 */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = PersonalSpaceMod.MODID)
public final class ModelRegistration {

    private ModelRegistration() {}

    @SubscribeEvent
    public static void onModelRegistry(ModelRegistryEvent event) {
        register(PersonalSpaceMod.BLOCK_PORTAL, "personal_portal");
        register(PersonalSpaceMod.BP_MIGRATION_2, "personal_portal_migration2");
        register(PersonalSpaceMod.BP_MIGRATION_3, "personal_portal_migration3");
        register(PersonalSpaceMod.BP_MIGRATION_4, "personal_portal_migration4");
    }

    /**
     * Maps an item to its {@code #inventory} model. {@code setCustomModelResourceLocation} both records the mesher
     * lookup and asks the bakery to load that model, so this single call covers everything.
     */
    private static void register(Block block, String path) {
        if (block == null) {
            return;
        }
        Item item = Item.getItemFromBlock(block);
        if (item == null || item == Items.AIR) {
            return;
        }
        ModelLoader.setCustomModelResourceLocation(
                item,
                0,
                new ModelResourceLocation(PersonalSpaceMod.MODID + ":" + path, "inventory"));
    }
}
