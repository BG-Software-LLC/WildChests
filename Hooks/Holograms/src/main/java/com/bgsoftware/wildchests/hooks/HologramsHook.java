package com.bgsoftware.wildchests.hooks;

import com.bgsoftware.wildchests.WildChestsPlugin;
import com.bgsoftware.wildchests.api.objects.chests.Chest;
import com.bgsoftware.wildchests.api.objects.chests.StorageChest;
import com.bgsoftware.wildchests.objects.chests.WChest;
import com.bgsoftware.wildchests.objects.data.WChestData;
import com.bgsoftware.wildchests.scheduler.Scheduler;
import com.bgsoftware.wildchests.utils.ChestUtils;
import com.bgsoftware.wildchests.utils.StringUtils;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.server.PluginDisableEvent;

import java.math.BigInteger;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@SuppressWarnings("unused")
public final class HologramsHook implements Listener {

    private static final long UPDATE_INTERVAL = 20L;

    private final WildChestsPlugin plugin;
    private final Map<Chest, TextDisplay> holograms = new ConcurrentHashMap<>();
    private final Map<UUID, String> playerNames = new ConcurrentHashMap<>();

    private HologramsHook(WildChestsPlugin plugin) {
        this.plugin = plugin;
    }

    public static void register(WildChestsPlugin plugin) {
        HologramsHook hologramsHook = new HologramsHook(plugin);
        Bukkit.getPluginManager().registerEvents(hologramsHook, plugin);
        Scheduler.runRepeatingTaskAsync(hologramsHook::updateHolograms, UPDATE_INTERVAL);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent e) {
        playerNames.put(e.getPlayer().getUniqueId(), e.getPlayer().getName());
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent e) {
        if (e.getPlugin() == plugin)
            holograms.values().forEach(TextDisplay::remove);
    }

    private void updateHolograms() {
        holograms.forEach((chest, hologram) -> {
            if (((WChest) chest).isRemoved() || !hologram.isValid())
                Scheduler.runTask(hologram.getLocation(), () -> removeHologram(chest));
        });

        for (Chest chest : plugin.getChestsManager().getChests()) {
            boolean hasHologram = !((WChestData) chest.getData()).getHologram().isEmpty() || holograms.containsKey(chest);
            Location location = chest.getLocation();

            if (hasHologram && location.getWorld() != null)
                Scheduler.runTask(location, () -> updateHologram(chest, location));
        }
    }

    private void updateHologram(Chest chest, Location location) {
        if (((WChest) chest).isRemoved() ||
                !location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4))
            return;

        WChestData chestData = (WChestData) chest.getData();

        if (chestData.getHologram().isEmpty() || !ChestUtils.isChest(location.getBlock().getType())) {
            removeHologram(chest);
            return;
        }

        Location hologramLocation = location.clone().add(0.5, 1 + chestData.getHologramHeight(), 0.5);
        TextDisplay hologram = holograms.get(chest);

        if (hologram == null || !hologram.isValid() || hologram.getLocation().getY() != hologramLocation.getY()) {
            removeHologram(chest);
            hologram = spawnHologram(hologramLocation);
            holograms.put(chest, hologram);
        }

        hologram.setText(getHologramText(chest, chestData, location));
    }

    private void removeHologram(Chest chest) {
        TextDisplay hologram = holograms.remove(chest);
        if (hologram != null)
            hologram.remove();
    }

    private TextDisplay spawnHologram(Location location) {
        TextDisplay hologram = location.getWorld().spawn(location, TextDisplay.class);
        hologram.setPersistent(false);
        hologram.setBillboard(Display.Billboard.CENTER);
        hologram.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
        hologram.setShadowed(true);
        return hologram;
    }

    private String getHologramText(Chest chest, WChestData chestData, Location location) {
        String text = ChatColor.translateAlternateColorCodes('&', String.join("\n", chestData.getHologram()))
                .replace("{player-name}", getPlayerName(chest.getPlacer()))
                .replace("{chest-name}", chestData.getName())
                .replace("{display-name}", chestData.getItemRaw().getItemMeta().getDisplayName())
                .replace("{world}", location.getWorld().getName())
                .replace("{x}", String.valueOf(location.getBlockX()))
                .replace("{y}", String.valueOf(location.getBlockY()))
                .replace("{z}", String.valueOf(location.getBlockZ()))
                .replace("{multiplier}", String.valueOf(chestData.getMultiplier()))
                .replace("{pages}", String.valueOf(chest.getPagesAmount()));

        if (chest instanceof StorageChest) {
            StorageChest storageChest = (StorageChest) chest;
            BigInteger maxAmount = storageChest.getMaxAmount();
            text = text
                    .replace("{item}", StringUtils.format(storageChest.getItemStack().getType().name().replace("_", " ")))
                    .replace("{amount}", storageChest.getAmount().toString())
                    .replace("{max-amount}", maxAmount.signum() > 0 ? maxAmount.toString() : "\u221E");
        }

        return text;
    }

    private String getPlayerName(UUID player) {
        return playerNames.computeIfAbsent(player, uuid -> String.valueOf(Bukkit.getOfflinePlayer(uuid).getName()));
    }

}
