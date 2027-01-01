package com.bgsoftware.wildchests.listeners;

import com.bgsoftware.common.reflection.ReflectMethod;
import com.bgsoftware.wildchests.Locale;
import com.bgsoftware.wildchests.WildChestsPlugin;
import com.bgsoftware.wildchests.api.objects.chests.Chest;
import com.bgsoftware.wildchests.api.objects.data.ChestData;
import com.bgsoftware.wildchests.utils.ChestUtils;
import com.bgsoftware.wildchests.utils.ItemUtils;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

import javax.annotation.Nullable;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@SuppressWarnings("unused")
public final class BlockListener implements Listener {

    private final WildChestsPlugin plugin;
    private final BlockFace[] blockFaces = new BlockFace[]{BlockFace.WEST, BlockFace.EAST, BlockFace.NORTH, BlockFace.SOUTH};

    private static final EntityType WIND_CHARGE_TYPE = lookupEntityType("WIND_CHARGE");
    private static final EntityType BREEZE_WIND_CHARGE_TYPE = lookupEntityType("BREEZE_WIND_CHARGE");
    private static final ReflectMethod<Object> GET_EXPLOSION_RESULT = new ReflectMethod<>(BlockExplodeEvent.class, "getExplosionResult");

    public BlockListener(WildChestsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChestPlaceNearAnother(BlockPlaceEvent e) {
        if (!ChestUtils.isChest(e.getBlockPlaced().getType()))
            return;

        boolean hasNearbyChest = false;

        for (BlockFace blockFace : blockFaces) {
            Block block = e.getBlockPlaced().getRelative(blockFace);
            Material blockMaterial = block.getType();
            if (ChestUtils.isChest(blockMaterial)) {
                hasNearbyChest = true;
                if (plugin.getChestsManager().getChest(block.getLocation()) != null) {
                    e.setCancelled(true);
                    return;
                }
            }
        }

        ChestData chestData = plugin.getChestsManager().getChestData(e.getItemInHand());

        if (chestData == null)
            return;

        if (hasNearbyChest)
            e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChestPlace(BlockPlaceEvent e) {
        if (!ChestUtils.isChest(e.getBlockPlaced().getType()))
            return;

        ChestData chestData = plugin.getChestsManager().getChestData(e.getItemInHand());

        if (chestData == null)
            return;

        Chest chest = plugin.getChestsManager().addChest(e.getPlayer().getUniqueId(), e.getBlockPlaced().getLocation(), chestData);

        plugin.getProviders().notifyChestPlaceListeners(chest);

        //chest.onPlace(e);

        Locale.CHEST_PLACED.send(e.getPlayer(), chestData.getName(), e.getItemInHand().getItemMeta().getDisplayName());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChestBreak(BlockBreakEvent e) {
        Chest chest = plugin.getChestsManager().getChest(e.getBlock().getLocation());

        if (chest == null)
            return;

        e.setCancelled(true);

        if (e.getPlayer().getGameMode() != GameMode.CREATIVE) {
            ChestData chestData = chest.getData();
            ItemUtils.dropOrCollect(e.getPlayer(), chestData.getItemStack(), chestData.isAutoCollect(),
                    chest.getLocation(), false);
        }

        chest.onBreak(e);

        plugin.getProviders().notifyChestBreakListeners(e.getPlayer(), chest);

        chest.remove();
        e.getBlock().setType(Material.AIR);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChestExplode(EntityExplodeEvent e) {
        if (e.blockList().isEmpty())
            return;

        EntityType entityType = e.getEntityType();
        if (entityType == WIND_CHARGE_TYPE || entityType == BREEZE_WIND_CHARGE_TYPE)
            return;

        Player sourcePlayer = null;

        if (e.getEntity() instanceof TNTPrimed && ((TNTPrimed) e.getEntity()).getSource() instanceof Player) {
            sourcePlayer = (Player) ((TNTPrimed) e.getEntity()).getSource();
        }

        explodeChests(e.blockList(), sourcePlayer);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChestExplodeByBlock(BlockExplodeEvent e) {
        if (GET_EXPLOSION_RESULT.isValid() && GET_EXPLOSION_RESULT.invoke(e).toString().equals("TRIGGER_BLOCK"))
            return;

        explodeChests(e.blockList(), null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChestDestroyByEntity(EntityChangeBlockEvent e) {
        Block block = e.getBlock();

        if (!ChestUtils.isChest(block.getType()))
            return;

        Chest chest = plugin.getChestsManager().getChest(block.getLocation());

        if (chest == null)
            return;

        e.setCancelled(true);

        if (!plugin.getSettings().explosionProof)
            explodeChest(block, chest, null);
    }

    private void explodeChests(List<Block> blockList, @Nullable Player sourcePlayer) {
        for (Block block : new LinkedList<>(blockList)) {
            Chest chest = plugin.getChestsManager().getChest(block.getLocation());

            if (chest == null)
                continue;

            blockList.remove(block);

            if (!plugin.getSettings().explosionProof)
                explodeChest(block, chest, sourcePlayer);
        }
    }

    private void explodeChest(Block block, Chest chest, @Nullable Player sourcePlayer) {
        if (plugin.getSettings().explodeDropChance > 0 && (plugin.getSettings().explodeDropChance == 100 ||
                ThreadLocalRandom.current().nextInt(101) <= plugin.getSettings().explodeDropChance)) {
            ChestData chestData = chest.getData();
            ItemUtils.dropOrCollect(null, chestData.getItemStack(), false,
                    chest.getLocation(), false);
        }

        chest.onBreak(new BlockBreakEvent(block, sourcePlayer));

        plugin.getProviders().notifyChestBreakListeners(sourcePlayer, chest);

        chest.remove();
        block.setType(Material.AIR);
    }

    @Nullable
    private static EntityType lookupEntityType(String name) {
        try {
            return EntityType.valueOf(name);
        } catch (IllegalArgumentException error) {
            return null;
        }
    }

}
