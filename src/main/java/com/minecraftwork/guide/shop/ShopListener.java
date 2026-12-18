package com.minecraftwork.guide.shop;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** 玩家登录时播报当天的商店开放情况。 */
public final class ShopListener implements Listener {

    private final GuidePlugin plugin;

    public ShopListener(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission("guide.shop")) {
            return;
        }

        // 先滚动一次,确保跨天后的开放状态与限购计数已经刷新
        plugin.shop().data().rollDayIfNeeded();

        // 推迟 1 秒,避免和登录时的其他消息挤在一起
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            ShopService shop = plugin.shop();
            if (shop.data().isOpenToday()) {
                int remaining = shop.remainingToday(player);
                String tail = remaining < 0
                        ? "" : plugin.lang().get(player, "&7,你今天还剩 &f{} &7次", remaining);
                plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player,
                        "&a今日经验商店已开放&7,每人限购 &f{} &7次{}&7。输入 &f/guide shop&7 打开。",
                        shop.dailyLimit(), tail));
            } else {
                plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player,
                        "&c今日经验商店未开放&7。支付 &f{} &7点经验可用 &f/guide shop pay &7解锁今天。",
                        shop.unlockCost(player)));
            }
        }, 20L);
    }
}
