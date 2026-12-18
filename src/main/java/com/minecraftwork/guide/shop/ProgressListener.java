package com.minecraftwork.guide.shop;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.scheduler.BukkitTask;

/**
 * 记录玩家的「游戏史」:去过哪些维度、在每个群系待了多久。
 *
 * <p>每秒结算一次(20 tick):把在线玩家当前的维度和群系累加 20 tick。
 * 每分钟落一次盘,和商店的每日数据分开存。</p>
 */
public final class ProgressListener implements Listener {

    private static final long INTERVAL = 20L;

    private final GuidePlugin plugin;
    private BukkitTask task;
    private int ticks;

    public ProgressListener(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, INTERVAL, INTERVAL);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        plugin.shop().progress().markDimension(event.getPlayer().getUniqueId(),
                event.getPlayer().getWorld().getEnvironment());
    }

    private void tick() {
        ShopProgress progress = plugin.shop().progress();
        for (Player player : Bukkit.getOnlinePlayers()) {
            progress.markDimension(player.getUniqueId(), player.getWorld().getEnvironment());
            try {
                String biome = player.getLocation().getBlock().getBiome().name();
                progress.addBiomeTicks(player.getUniqueId(), biome, INTERVAL);
            } catch (Throwable ignored) {
                // 区块未加载等异常,跳过这一秒
            }
        }
        ticks++;
        if (ticks % 60 == 0) {
            progress.save();
        }
    }
}
