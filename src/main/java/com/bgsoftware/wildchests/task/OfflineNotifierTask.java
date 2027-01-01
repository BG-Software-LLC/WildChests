package com.bgsoftware.wildchests.task;

import com.bgsoftware.wildchests.Locale;
import com.bgsoftware.wildchests.WildChestsPlugin;
import com.bgsoftware.wildchests.scheduler.Scheduler;
import com.bgsoftware.wildchests.utils.StringUtils;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class OfflineNotifierTask {

    private static final WildChestsPlugin plugin = WildChestsPlugin.getPlugin();
    private static final long SAVE_INTERVAL = 1200L;

    private static final Map<UUID, Map<Material, TransactionDetails>> transactions = new HashMap<>();
    private static final Set<UUID> playersToSave = new HashSet<>();

    private OfflineNotifierTask() {

    }

    public static void start() {
        Scheduler.runRepeatingTaskAsync(OfflineNotifierTask::save, SAVE_INTERVAL);
    }

    public static synchronized void addTransaction(UUID player, Material type, int amount, BigDecimal earnings) {
        loadTransaction(player, type, amount, earnings);
        playersToSave.add(player);
    }

    public static synchronized void loadTransaction(UUID player, Material type, int amount, BigDecimal earnings) {
        TransactionDetails transaction = transactions.computeIfAbsent(player, p -> new LinkedHashMap<>())
                .computeIfAbsent(type, t -> new TransactionDetails(new ItemStack(t), 0, BigDecimal.ZERO));
        transaction.increaseAmount(amount);
        transaction.increaseEarnings(earnings);
    }

    public static synchronized void notifyPlayer(Player player) {
        Map<Material, TransactionDetails> playerTransactions = transactions.remove(player.getUniqueId());

        if (playerTransactions == null)
            return;

        playersToSave.add(player.getUniqueId());

        if (Locale.MONEY_EARNED_OFFLINE.isEmpty())
            return;

        BigDecimal totalEarned = BigDecimal.ZERO;
        for (TransactionDetails transaction : playerTransactions.values())
            totalEarned = totalEarned.add(transaction.getEarnings());

        Locale.MONEY_EARNED_OFFLINE.send(player, format(totalEarned));

        if (plugin.getSettings().detailedNotifier) {
            for (TransactionDetails transaction : playerTransactions.values()) {
                Locale.SOLD_CHEST_LINE.send(player, transaction.getAmount(),
                        StringUtils.format(transaction.getItemStack().getType().name()), format(transaction.getEarnings()));
            }
        }
    }

    public static synchronized void save() {
        for (UUID player : playersToSave) {
            Collection<TransactionDetails> playerTransactions =
                    transactions.getOrDefault(player, Collections.emptyMap()).values();
            plugin.getDataHandler().saveOfflineTransactions(player, playerTransactions);
        }

        playersToSave.clear();
    }

    private static String format(BigDecimal amount) {
        return plugin.getSettings().sellFormat ? StringUtils.fancyFormat(amount) : StringUtils.format(amount);
    }

}
