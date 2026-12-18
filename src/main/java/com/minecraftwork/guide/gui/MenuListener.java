package com.minecraftwork.guide.gui;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;

/**
 * 便民菜单的点击处理。
 *
 * <p>菜单里的任何物品都不允许被拿走(含 Shift 点击、数字键换位、拖拽),
 * 只有登记的按钮会生效。</p>
 */
public final class MenuListener implements Listener {

    private final GuidePlugin plugin;

    public MenuListener(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof GuideHolder holder)) {
            return;
        }
        // 一律取消,防止物品被带出菜单
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= top.getSize()) {
            // 点的是自己的背包,忽略
            return;
        }
        // 带上鼠标键:家园列表等界面用左键/右键区分不同动作
        Runnable action = holder.action(slot, event.getClick());
        if (action == null) {
            return;
        }
        if (plugin.setting("gui.play-sounds", true)) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6F, 1.5F);
        }
        try {
            action.run();
        } catch (Throwable throwable) {
            plugin.getLogger().warning("处理便民菜单点击时出错: " + throwable);
            throwable.printStackTrace();
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof GuideHolder) {
            event.setCancelled(true);
        }
    }
}
