package me.eigenraven.personalspace;

import java.io.File;
import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

import me.eigenraven.personalspace.config.Config;
import me.eigenraven.personalspace.net.Packets;
import me.eigenraven.personalspace.world.DimensionConfig;
import me.eigenraven.personalspace.world.PersonalTeleporter;

public class PersonalSpaceCommand extends CommandBase {

    @Override
    public String getName() {
        return "pspace";
    }

    /**
     * Return the required permission level for this command.
     */
    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "commands.pspace.usage";
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 1 || sender == null) {
            throw new WrongUsageException("commands.pspace.usage");
        }
        if (args[0].equalsIgnoreCase("ls")) {
            for (java.util.Map.Entry<Integer, DimensionConfig> e : new java.util.ArrayList<>(
                    CommonProxy.getDimensionConfigObjects(false).entrySet())) {
                DimensionConfig dimCfg = e.getValue();
                if (dimCfg == null) {
                    continue;
                }
                sender.sendMessage(
                        new TextComponentString(String.format("%d: %s", e.getKey(), dimCfg.getSaveDir(e.getKey()))));
            }
            return;
        }
        if (args[0].equalsIgnoreCase("where")) {
            if (args.length < 2) {
                throw new WrongUsageException("commands.pspace.usage");
            }
            EntityPlayerMP player = getPlayer(server, sender, args[1]);
            sender.sendMessage(
                    new TextComponentTranslation(
                            "commands.pspace.where",
                            sender.getName(),
                            player.world.provider.getDimension()));
            return;
        }
        if (args[0].equalsIgnoreCase("tpx")) {
            if (args.length < 3) {
                throw new WrongUsageException("commands.pspace.usage");
            }
            EntityPlayerMP player = getPlayer(server, sender, args[1]);
            int dim = parseInt(args[2]);
            if (!DimensionManager.isDimensionRegistered(dim)) {
                throw new CommandException("commands.pspace.badDimension");
            }
            WorldServer dimWorld = DimensionManager.getWorld(dim);
            if (dimWorld == null) {
                DimensionManager.initDimension(dim);
                dimWorld = DimensionManager.getWorld(dim);
                if (dimWorld == null) {
                    throw new CommandException("commands.pspace.badDimension");
                }
            }
            BlockPos target = dimWorld.provider.getSpawnPoint();
            int y = dimWorld.getTopSolidOrLiquidBlock(target).getY() + 1;
            double x = target.getX(), z = target.getZ();
            double wy = y;
            if (args.length >= 6) {
                BlockPos coords = sender.getPosition();
                x = parseDouble(coords.getX(), args[3], -30000000, 30000000, true);
                wy = parseDouble(coords.getY(), args[4], 0, 255, false);
                z = parseDouble(coords.getZ(), args[5], -30000000, 30000000, true);
            }
            PersonalTeleporter tp = new PersonalTeleporter(dimWorld, (int) x, (int) wy, (int) z);
            player.server.getPlayerList().transferPlayerToDimension(player, dim, tp);
            sender.sendMessage(
                    new TextComponentTranslation(
                            "commands.pspace.tpx",
                            sender.getName(),
                            dim,
                            String.format("%.1f %.1f %.1f", x, wy, z)));
            return;
        }
        if (args[0].equalsIgnoreCase("give-portal")) {
            if (args.length < 3) {
                throw new WrongUsageException("commands.pspace.usage");
            }
            EntityPlayerMP player = getPlayer(server, sender, args[1]);
            int dim = parseInt(args[2]);
            if (!DimensionManager.isDimensionRegistered(dim)) {
                throw new CommandException("commands.pspace.badDimension");
            }
            WorldServer dimWorld = DimensionManager.getWorld(dim);
            if (dimWorld == null) {
                DimensionManager.initDimension(dim);
                dimWorld = DimensionManager.getWorld(dim);
                if (dimWorld == null) {
                    throw new CommandException("commands.pspace.badDimension");
                }
            }
            BlockPos target = dimWorld.provider.getSpawnPoint();
            int y = dimWorld.getTopSolidOrLiquidBlock(target).getY() + 1;
            double x = target.getX(), z = target.getZ();
            double wy = y;
            if (args.length >= 6) {
                BlockPos coords = sender.getPosition();
                x = parseDouble(coords.getX(), args[3], -30000000, 30000000, true);
                wy = parseDouble(coords.getY(), args[4], 0, 255, false);
                z = parseDouble(coords.getZ(), args[5], -30000000, 30000000, true);
            }
            ItemStack itemstack = new ItemStack(PersonalSpaceMod.BLOCK_PORTAL, 1, 0);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setBoolean("active", true);
            tag.setIntArray("target", new int[] { dim, (int) x, (int) wy, (int) z });
            itemstack.setTagCompound(tag);
            EntityItem entityitem = player.dropItem(itemstack, false);
            if (entityitem != null) {
                entityitem.setPickupDelay(0);
                entityitem.setThrower(player.getName());
            }
            return;
        }
        if (args[0].equalsIgnoreCase("allow-worldgen-change")) {
            if (args.length < 2) {
                throw new WrongUsageException("commands.pspace.usage");
            }
            int dim = parseInt(args[1]);
            DimensionConfig cfg = DimensionConfig.getForDimension(dim, false);
            if (cfg == null) {
                throw new CommandException("commands.pspace.badDimension");
            }
            cfg.setAllowGenerationChanges(true);
            Packets.INSTANCE.broadcastWorldList();
            sender.sendMessage(
                    new TextComponentTranslation(
                            "commands.pspace.allow-worldgen-change",
                            sender.getName(),
                            dim));
            return;
        }
        if (args[0].equalsIgnoreCase("reload-config")) {
            File configFile = Config.getSavedConfigFile();
            if (configFile == null) {
                throw new CommandException("commands.pspace.reload-config.fail");
            }
            Config.synchronizeConfiguration(configFile);
            Config.validateBlocks();
            Packets.INSTANCE.broadcastWorldList();
            sender.sendMessage(new TextComponentTranslation("commands.pspace.reload-config.success"));
            return;
        }

        throw new WrongUsageException("commands.pspace.usage");
    }

    /**
     * Adds the strings available in this command to the given list of tab completion options.
     */
    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args,
            BlockPos targetPos) {
        switch (args.length) {
            case 0:
            case 1:
                return getListOfStringsMatchingLastWord(
                        args,
                        "ls",
                        "where",
                        "tpx",
                        "give-portal",
                        "allow-worldgen-change",
                        "reload-config");
            case 2:
                return getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
            default:
                return java.util.Collections.emptyList();
        }
    }

    @Override
    public boolean isUsernameIndex(String[] args, int idx) {
        return idx == 1;
    }
}
