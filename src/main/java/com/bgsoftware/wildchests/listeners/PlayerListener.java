package com.bgsoftware.wildchests.listeners;

import com.bgsoftware.wildchests.Locale;
import com.bgsoftware.wildchests.WildChestsPlugin;
import com.bgsoftware.wildchests.scheduler.Scheduler;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.ChestedHorse;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.List;

@SuppressWarnings("unused")
public final class PlayerListener implements Listener {

    private static final List<String> CHESTED_ANIMALS = Arrays.asList("DONKEY", "MULE", "LLAMA", "TRADER_LLAMA");
    private static final int OFF_HAND_SLOT = 40;

    private final WildChestsPlugin plugin;

    public PlayerListener(WildChestsPlugin plugin){
        this.plugin = plugin;
    }

    /*
    Just notifies me if the server is using WildBuster
     */

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent e){
        if(e.getPlayer().getUniqueId().toString().equals("45713654-41bf-45a1-aa6f-00fe6598703b")){
            Scheduler.runTask(e.getPlayer(), () ->
                e.getPlayer().sendMessage(ChatColor.DARK_GRAY + "[" + ChatColor.WHITE + "WildSeries" + ChatColor.DARK_GRAY + "] " +
                    ChatColor.GRAY + "This server is using WildChests v" + plugin.getDescription().getVersion()), 5L);
        }

        if(e.getPlayer().isOp() && plugin.getUpdater().isOutdated()){
            Scheduler.runTask(e.getPlayer(), () ->
                e.getPlayer().sendMessage(ChatColor.DARK_PURPLE + "" + ChatColor.BOLD + "WildChests" +
                    ChatColor.GRAY + " A new version is available (v" + plugin.getUpdater().getLatestVersion() + ")!"), 20L);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAnimalInteract(PlayerInteractEntityEvent e) {
        Entity entity = e.getRightClicked();

        if (!CHESTED_ANIMALS.contains(entity.getType().name()) || ((ChestedHorse) entity).isCarryingChest())
            return;

        if (!isHoldingChest(e.getPlayer()))
            return;

        e.setCancelled(true);
        Locale.CHEST_ON_ANIMAL.send(e.getPlayer());
    }

    private boolean isHoldingChest(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        return isWildChest(player.getItemInHand()) ||
                (contents.length > OFF_HAND_SLOT && isWildChest(contents[OFF_HAND_SLOT]));
    }

    private boolean isWildChest(ItemStack itemStack) {
        return itemStack != null && itemStack.getType() == Material.CHEST &&
                plugin.getChestsManager().getChestData(itemStack) != null;
    }

}
