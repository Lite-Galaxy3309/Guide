package com.minecraftwork.guide.shop;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.util.Text;
import org.bukkit.GameMode;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 每日任务的进度统计:挖方块、走距离、杀生物。
 *
 * <p>只有在这三项达标后商店才会对玩家开放(除非付费解锁或当天自然开放),
 * 而<b>商品本身的时长/分数墙不受任务影响</b> —— 任务只解锁「进店资格」。</p>
 *
 * <p>写盘有节流:每 30 秒最多落一次,任务完成时立刻落一次,避免每挖一块石头都写 YAML。</p>
 */
public final class QuestListener implements Listener {

    private static final long SAVE_INTERVAL_MS = 30_000L;

    private final GuidePlugin plugin;

    /** 走路的零头缓冲,凑满 1 格才计入。 */
    private final Map<UUID, Double> travelBuffer = new HashMap<>();

    private long lastSave;

    public QuestListener(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (event.getPlayer().getGameMode() == GameMode.CREATIVE) {
            return;
        }
        add(event.getPlayer(), "mine", 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || killer.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        if (!(event.getEntity() instanceof LivingEntity) || event.getEntity() instanceof Player) {
            return;
        }
        add(killer, "kill", 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null) {
            return;
        }
        if (event.getFrom().getWorld() != event.getTo().getWorld()) {
            return;
        }
        double distance = event.getFrom().distance(event.getTo());
        // 传送、回弹之类的巨大跳变不算
        if (distance <= 0.0D || distance > 20.0D) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE || player.isFlying()) {
            return;
        }

        UUID uuid = player.getUniqueId();
        double buffer = travelBuffer.getOrDefault(uuid, 0.0D) + distance;
        int whole = (int) Math.floor(buffer);
        travelBuffer.put(uuid, buffer - whole);
        if (whole > 0) {
            add(player, "travel", whole);
        }
    }

    /** 推进某项任务;达标时发消息并落盘。 */
    private void add(Player player, String type, int amount) {
        ShopService shop = plugin.shop();
        if (!shop.questsEnabled()) {
            return;
        }
        UUID uuid = player.getUniqueId();
        if (shop.data().questDone(uuid, type)) {
            return;
        }
        int total = shop.data().addQuestProgress(uuid, type, amount);
        int target = shop.questTarget(type);

        if (total >= target) {
            shop.data().markQuestDone(uuid, type);
            shop.data().save();
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player,
                    "&a每日任务完成:&f{} &7({})",
                    plugin.lang().get(player, shop.questName(type)), target));
            if (shop.questsMet(player)) {
                plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player,
                        "&6今天的任务已全部达成,&f/guide shop &6已为你开放!"));
            }
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastSave >= SAVE_INTERVAL_MS) {
            lastSave = now;
            shop.data().save();
        }
    }
}
