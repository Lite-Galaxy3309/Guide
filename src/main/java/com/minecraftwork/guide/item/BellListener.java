package com.minecraftwork.guide.item;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 便民铃铛的行为监听。
 *
 * <ul>
 *   <li>手持铃铛右键 → 打开便民菜单</li>
 *   <li>进服时若背包没有铃铛 → 自动补发</li>
 *   <li>死亡时按配置保留铃铛 → 从掉落物里剔除,重生后补发</li>
 *   <li>禁止把铃铛放进容器(箱子/漏斗等) → 防止被顺走</li>
 * </ul>
 */
public final class BellListener implements Listener {

    private final GuidePlugin plugin;

    public BellListener(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ 右键打开

    /**
     * 手持铃铛右键打开菜单。
     *
     * <p><b>这里刻意不加 {@code ignoreCancelled = true}。</b>对着空气右键时,
     * 事件常常已经被别的插件(领地/保护类插件)取消掉了,而铃铛只是打开一个只读菜单、
     * 不会改动世界,所以即使事件已被取消也应该照常打开。加上那个开关会导致
     * "对着空气右键没反应、对着方块右键却能用"这种诡异现象。</p>
     *
     * <p>副手也一并支持:主手没拿铃铛时再看副手,避免玩家把铃铛放副手后
     * 主手拿着别的物品导致完全没反应。</p>
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        // getHand() 在某些实现下可能为 null,此时按主手处理
        EquipmentSlot hand = event.getHand();
        if (hand != null && hand != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();

        // 主手优先,主手没有铃铛时再看副手
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!plugin.bellItem().isGuideBell(item)) {
            item = player.getInventory().getItemInOffHand();
            if (!plugin.bellItem().isGuideBell(item)) {
                return;
            }
        }

        // 铃铛是我们的,先取消原版交互(放方块/摇铃等)
        event.setCancelled(true);

        // 归属校验
        if (!plugin.bellItem().belongsTo(item, player)) {
            plugin.messages().send(player, "bell-belongs-to-other");
            if (plugin.setting("settings.play-sounds", true)) {
                player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.5F, 1.8F);
            }
            return;
        }

        if (!player.hasPermission("guide.menu")) {
            plugin.messages().noPermission(player);
            return;
        }
        if (!plugin.menuEnabled()) {
            plugin.messages().send(player, "gui-disabled");
            return;
        }

        // 打开菜单(延迟一 tick,避免与交互事件的背包状态冲突)
        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.openMenu(player));
    }

    // ------------------------------------------------------------------ 老铃铛自愈

    /**
     * 打开背包时修复老铃铛的文字。
     *
     * <p>早期构建生成的铃铛,名字与说明里存的是字面量 {@code &7}。物品 NBT 不会
     * 随插件更新自动变化,所以玩家一打开背包(也就是他准备悬停查看的那一刻)
     * 就顺手修一遍,让旧铃铛看起来和新的一样。</p>
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        plugin.bellItem().refreshDisplay(player);
    }

    // ------------------------------------------------------------------ 进服补发

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission("guide.bell")) {
            return;
        }
        int delay = Math.max(1, plugin.setting("settings.auto-give-delay-ticks", 20));
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            // 无论是否开启自动补发,都先修复老铃铛里的颜色代码
            plugin.bellItem().refreshDisplay(player);

            if (!plugin.setting("settings.auto-give-on-join", true)) {
                return;
            }
            if (plugin.bellItem().hasBell(player)) {
                return;
            }
            plugin.bellItem().give(player, false);
            plugin.messages().send(player, "bell-restored");
        }, delay);
    }

    // ------------------------------------------------------------------ 死亡保留

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        if (!plugin.setting("settings.keep-on-death", true)) {
            return;
        }
        Player player = event.getEntity();
        List<ItemStack> drops = event.getDrops();
        boolean removed = false;
        for (int i = drops.size() - 1; i >= 0; i--) {
            if (plugin.bellItem().belongsTo(drops.get(i), player)) {
                drops.remove(i);
                removed = true;
            }
        }
        // 记录一下,重生时补发
        if (removed) {
            pendingRespawn.add(player.getUniqueId());
        }
    }

    /** 等待重生补发的玩家。 */
    private final List<java.util.UUID> pendingRespawn = new ArrayList<>();

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (!pendingRespawn.remove(player.getUniqueId())) {
            return;
        }
        if (!player.hasPermission("guide.bell")) {
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && !plugin.bellItem().hasBell(player)) {
                plugin.bellItem().give(player, false);
            }
        }, 5L);
    }

    // ------------------------------------------------------------------ 防放进容器

    /**
     * 禁止把铃铛"放进"容器。
     *
     * <p><b>只拦放进,不拦拿出。</b>旧实现拦的是"点在容器格子上"这个动作本身,
     * 结果反了 —— 放进去不拦,拿出来被拦,铃铛一旦进箱子就永远拿不回来。
     * 现在按 {@link org.bukkit.event.inventory.InventoryAction} 判断铃铛的
     * <b>去向</b>:只有流向容器时才取消,拿取/双击收集等一律放行。</p>
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!plugin.setting("settings.protect-from-containers", true)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        Inventory clicked = event.getClickedInventory();
        if (clicked == null || isPlayerOwnView(top)) {
            // 玩家自己的背包/工作台界面,不涉及外部容器
            return;
        }
        boolean clickedTop = clicked.equals(top);
        ItemStack current = event.getCurrentItem();
        ItemStack cursor = event.getCursor();

        switch (event.getAction()) {
            // Shift 点击:从背包移进容器 -> 拦;从容器移回背包 -> 放行
            case MOVE_TO_OTHER_INVENTORY -> {
                if (!clickedTop && plugin.bellItem().isGuideBell(current)) {
                    blockContainerMove(event, player);
                }
            }
            // 用光标把铃铛放进容器格子
            case PLACE_ALL, PLACE_ONE, PLACE_SOME, SWAP_WITH_CURSOR -> {
                if (clickedTop && plugin.bellItem().isGuideBell(cursor)) {
                    blockContainerMove(event, player);
                }
            }
            // 数字键 / F 键交换:把热键栏或副手的铃铛换进容器
            case HOTBAR_SWAP, HOTBAR_MOVE_AND_READD -> {
                if (!clickedTop) {
                    break;
                }
                int button = event.getHotbarButton();
                if (button >= 0) {
                    ItemStack hotbar = player.getInventory().getItem(button);
                    if (plugin.bellItem().isGuideBell(hotbar)) {
                        blockContainerMove(event, player);
                    }
                } else if (plugin.bellItem().isGuideBell(cursor)) {
                    blockContainerMove(event, player);
                }
            }
            // 其余动作(拿取、双击收集等)都放行,保证铃铛能拿回来
            default -> {
            }
        }
    }

    /** 取消这次移动并提示玩家。 */
    private void blockContainerMove(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        plugin.messages().send(player, "bell-protected");
    }

    /** 顶部容器是不是玩家自己的背包/工作台界面。 */
    private static boolean isPlayerOwnView(Inventory top) {
        return top.getType() == InventoryType.CRAFTING
                || top.getType() == InventoryType.WORKBENCH
                || top.getType() == InventoryType.PLAYER;
    }

    /** 用鼠标拖拽把铃铛拖进容器时也要拦。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!plugin.setting("settings.protect-from-containers", true)) {
            return;
        }
        if (!plugin.bellItem().isGuideBell(event.getOldCursor())) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        if (isPlayerOwnView(top)) {
            return;
        }
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < top.getSize()) {
                event.setCancelled(true);
                if (event.getWhoClicked() instanceof Player player) {
                    plugin.messages().send(player, "bell-protected");
                }
                return;
            }
        }
    }

    /** 禁止漏斗等把铃铛抽走。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(InventoryMoveItemEvent event) {
        if (!plugin.setting("settings.protect-from-containers", true)) {
            return;
        }
        if (plugin.bellItem().isGuideBell(event.getItem())) {
            event.setCancelled(true);
        }
    }
}
