package com.minecraftwork.guide.gui;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.util.PlayerInfo;
import com.minecraftwork.guide.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * SimpleTpa 的传送界面。
 *
 * <p>SimpleTpa 只有指令、没有箱子菜单,所以这个界面由 Guide 自己画:
 * 玩家列表、待处理请求、开关与屏蔽名单都是 Guide 渲染的,
 * 点下去的动作则派发 SimpleTpa 的原指令,冷却与权限仍归它管。</p>
 *
 * <pre>
 *   首页   : 请求传送 | 请求过来 | 广播 | 待处理请求 | 返回上一地点 | 传送设置 | 屏蔽名单
 *   玩家列表: 点玩家发起请求(上一页/下一页翻页)
 *   请求页 : 显示收到的请求,接受 / 拒绝
 *   设置页 : 接受请求开关、自动接受开关
 *   屏蔽页 : 列出已屏蔽玩家,点击取消屏蔽
 * </pre>
 */
public final class TpaMenu {

    private static final int SIZE = 54;

    /** 每页显示的条目数(内容槽位数量)。 */
    private static final int PAGE_SIZE = 28;

    /** 边框槽位;45 / 49 / 53 留给底栏按钮。 */
    private static final int[] BORDER = {
            0, 1, 2, 3, 4, 5, 6, 7, 8,
            9, 17, 18, 26, 27, 35, 36, 44,
            46, 47, 48, 50, 51, 52
    };

    private static final int SLOT_PREV = 45;
    private static final int SLOT_BACK = 49;
    private static final int SLOT_NEXT = 53;

    /** 玩家列表的两种用途。 */
    private enum PickMode {
        /** /tpa —— 我过去。 */
        TO_TARGET,
        /** /tpahere —— 他过来。 */
        HERE
    }

    private final GuidePlugin plugin;

    /**
     * 构建界面期间正在为哪名玩家渲染。
     *
     * <p>界面构建是主线程同步完成的,所以用一个字段把玩家带进 {@link #named} 就够了。
     * 文本按这名玩家自己的语言翻译;为 {@code null} 时回退到服务器默认语言。</p>
     */
    private Player viewer;

    public TpaMenu(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ 首页

    /** 打开传送首页。 */
    public void openHome(Player player) {
        this.viewer = player;
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("tpa.title", "&8传送 · SimpleTpa")));
        holder.attach(inv);
        fillBorder(inv);

        boolean hasIncoming = plugin.tpaHook().incomingCount(player) > 0;

        put(inv, holder, 19, named(new ItemStack(icon("gui.icons.tpa", Material.ENDER_PEARL)),
                "&b请求传送到某人", List.of(
                        "&7向某个玩家发送传送请求,",
                        "&7对方同意后你就会被传送到他身边。",
                        "",
                        "&8对应指令 &f/tpa <玩家>",
                        "",
                        "&e点击选择玩家")),
                () -> openPicker(player, PickMode.TO_TARGET, 0));

        put(inv, holder, 20, named(new ItemStack(icon("gui.icons.tpahere", Material.ENDER_EYE)),
                "&b请求某人过来", List.of(
                        "&7请求某个玩家传送到你身边。",
                        "",
                        "&8对应指令 &f/tpahere <玩家>",
                        "",
                        "&e点击选择玩家")),
                () -> openPicker(player, PickMode.HERE, 0));

        put(inv, holder, 21, named(new ItemStack(icon("gui.icons.tpahereall", Material.BEACON)),
                "&b广播传送请求", List.of(
                        "&7向全服在线玩家发送 &f过来 &7请求,",
                        "&7任何同意的人都会传送到你身边。",
                        "",
                        "&8对应指令 &f/tpahereall",
                        "",
                        "&e点击广播")),
                () -> {
                    player.closeInventory();
                    plugin.tpaHook().requestHereAll(player);
                });

        put(inv, holder, 22, requestItem(player, hasIncoming),
                () -> openRequests(player));

        put(inv, holder, 23, backItem(player),
                () -> {
                    player.closeInventory();
                    plugin.tpaHook().back(player);
                });

        put(inv, holder, 24, settingItem(player),
                () -> openSettings(player));

        put(inv, holder, 25, ignoreItem(player),
                () -> openIgnores(player, 0));

        put(inv, holder, SLOT_BACK, named(new ItemStack(Material.ARROW), "&e返回便民菜单",
                List.of("&7回到便民菜单首页。", "", "&e点击返回")),
                () -> plugin.guideMenu().open(player));

        player.openInventory(inv);
        click(player);
    }

    private ItemStack requestItem(Player player, boolean hasIncoming) {
        int count = plugin.tpaHook().incomingCount(player);
        List<String> lore = new ArrayList<>();
        if (count > 0) {
            lore.add(Text.color(viewer, "&a你有 &f{} &a个待处理请求。", count));
            lore.add("");
            UUID fromTpa = plugin.tpaHook().incomingTpa(player);
            UUID fromHere = plugin.tpaHook().incomingTpaHere(player);
            UUID fromAll = plugin.tpaHook().incomingTpaHereAll(player);
            if (fromTpa != null) {
                lore.add(Text.color(viewer, "&8· &f{} &7想传送到你这里", nameOf(fromTpa)));
            }
            if (fromHere != null) {
                lore.add(Text.color(viewer, "&8· &f{} &7想让你过去", nameOf(fromHere)));
            }
            if (fromAll != null) {
                lore.add(Text.color(viewer, "&8· &f{} &7广播了传送请求", nameOf(fromAll)));
            }
            lore.add("");
            lore.add("&e点击接受或拒绝");
        } else {
            lore.add("&7暂时没有收到传送请求。");
            lore.add("");
            lore.add("&7别人用 &f/tpa &7找你时会出现在这里。");
            lore.add("");
            lore.add("&8点击查看");
        }
        return named(new ItemStack(icon("gui.icons.tpa-request", Material.BELL)),
                hasIncoming ? Text.color(viewer, "&6待处理请求 &c({})", count)
                        : Text.color(viewer, "&b待处理请求"), lore);
    }

    private ItemStack backItem(Player player) {
        boolean has = plugin.tpaHook().hasBackPoint(player);
        List<String> lore = new ArrayList<>();
        if (has) {
            org.bukkit.Location location = plugin.tpaHook().backPoint(player);
            lore.add("&7回到你上一次所在的位置。");
            lore.add("");
            if (location != null && location.getWorld() != null) {
                lore.add(Text.color(viewer, "&7目标世界 &8» &f{}",
                        PlayerInfo.worldName(location.getWorld())));
                lore.add(Text.color(viewer, "&7目标坐标 &8» &f{}", PlayerInfo.block(location)));
            }
            lore.add("");
            lore.add("&8对应指令 &f/back");
            lore.add("");
            lore.add("&e点击返回");
        } else {
            lore.add("&7回到上一次所在的位置。");
            lore.add("");
            lore.add("&c当前没有可返回的地点。");
            lore.add("&7传送或死亡后会记录一个返回点。");
        }
        return named(new ItemStack(icon("gui.icons.tpa-back", Material.COMPASS)),
                has ? "&b返回上一地点" : "&8返回上一地点", lore);
    }

    private ItemStack settingItem(Player player) {
        boolean enabled = plugin.tpaHook().tpaEnabled(player);
        boolean auto = plugin.tpaHook().autoAccept(player);
        List<String> lore = new ArrayList<>();
        lore.add(Text.color(viewer, "&7接受请求 &8» {}",
                enabled ? Text.color(viewer, "&a开启") : Text.color(viewer, "&c关闭")));
        lore.add(Text.color(viewer, "&7自动接受 &8» {}",
                auto ? Text.color(viewer, "&a开启") : Text.color(viewer, "&c关闭")));
        lore.add("");
        lore.add("&7关闭“接受请求”后,别人无法用");
        lore.add("&f/tpa &7打扰你。");
        lore.add("");
        lore.add("&8对应指令 &f/tpatoggle &8/ &f/tpauto");
        lore.add("");
        lore.add("&e点击调整");
        return named(new ItemStack(icon("gui.icons.tpa-setting", Material.LEVER)),
                "&b传送设置", lore);
    }

    private ItemStack ignoreItem(Player player) {
        int count = plugin.tpaHook().ignoredPlayers(player).size();
        List<String> lore = new ArrayList<>();
        if (count > 0) {
            lore.add(Text.color(viewer, "&7你已屏蔽 &f{} &7个玩家。", count));
            lore.add("");
            lore.add("&7被屏蔽的人无法向你发送传送请求。");
            lore.add("");
            lore.add("&e点击查看与解除");
        } else {
            lore.add("&7屏蔽某个玩家的传送请求。");
            lore.add("");
            lore.add("&7当前屏蔽名单为空。");
            lore.add("");
            lore.add("&e点击查看");
        }
        return named(new ItemStack(icon("gui.icons.tpa-ignore", Material.IRON_DOOR)),
                "&b屏蔽名单", lore);
    }

    // ------------------------------------------------------------------ 玩家列表

    /** 在线玩家选择列表。 */
    private void openPicker(Player player, PickMode mode, int page) {
        this.viewer = player;
        List<Player> candidates = new ArrayList<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getUniqueId().equals(player.getUniqueId())) {
                continue;
            }
            // 隐身玩家不暴露在列表里
            if (plugin.tpaHook().isVanished(online)) {
                continue;
            }
            candidates.add(online);
        }
        candidates.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));

        int maxPage = Math.max(0, (candidates.size() - 1) / PAGE_SIZE);
        int current = Math.min(Math.max(page, 0), maxPage);

        String title = mode == PickMode.TO_TARGET
                ? plugin.setting("tpa.pick-title", "&8传送 · 选择目标")
                : plugin.setting("tpa.pick-here-title", "&8传送 · 请谁过来");

        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE, Text.component(player, title));
        holder.attach(inv);
        fillBorder(inv);

        int[] slots = contentSlots();
        int start = current * PAGE_SIZE;
        for (int i = 0; i < PAGE_SIZE && start + i < candidates.size(); i++) {
            Player target = candidates.get(start + i);
            boolean ignored = plugin.tpaHook().ignores(player, target.getUniqueId());
            String action = mode == PickMode.TO_TARGET
                    ? Text.color(viewer, "&e点击请求传送到 &f{}", target.getName())
                    : Text.color(viewer, "&e点击请求 &f{} &e过来", target.getName());
            List<String> lore = new ArrayList<>();
            lore.add(Text.color(viewer, "&7世界 &8» &f{}",
                    PlayerInfo.worldName(target.getWorld())));
            lore.add(Text.color(viewer, "&7坐标 &8» &f{}", PlayerInfo.block(target.getLocation())));
            lore.add(Text.color(viewer, "&7延迟 &8» &f{} &7ms", PlayerInfo.ping(target)));
            if (ignored) {
                lore.add("");
                lore.add("&c该玩家在你的屏蔽名单里。");
                lore.add("&7仍然可以发送,但对方可能不会收到。");
            }
            lore.add("");
            lore.add(action);

            put(inv, holder, slots[i], named(headOf(target), "&b" + target.getName(), lore),
                    () -> {
                        player.closeInventory();
                        if (mode == PickMode.TO_TARGET) {
                            plugin.tpaHook().request(player, target.getName());
                        } else {
                            plugin.tpaHook().requestHere(player, target.getName());
                        }
                    });
        }

        if (candidates.isEmpty()) {
            put(inv, holder, 22, named(new ItemStack(Material.GRAY_DYE), "&7没有可选玩家",
                    List.of("&7当前没有其他在线玩家。")), null);
        }

        put(inv, holder, SLOT_PREV, pageItem("&e上一页", current > 0,
                        Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current + 1, maxPage + 1)),
                () -> openPicker(player, mode, current - 1));

        put(inv, holder, SLOT_NEXT, pageItem("&e下一页", current < maxPage,
                        Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current + 1, maxPage + 1)),
                () -> openPicker(player, mode, current + 1));

        put(inv, holder, SLOT_BACK, named(new ItemStack(Material.ARROW), "&e返回传送菜单",
                List.of("&7回到传送首页。", "", "&e点击返回")),
                () -> openHome(player));

        player.openInventory(inv);
    }

    // ------------------------------------------------------------------ 待处理请求

    /** 收到的传送请求:接受 / 拒绝。 */
    public void openRequests(Player player) {
        this.viewer = player;
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("tpa.request-title", "&8传送 · 待处理请求")));
        holder.attach(inv);
        fillBorder(inv);

        UUID fromTpa = plugin.tpaHook().incomingTpa(player);
        UUID fromHere = plugin.tpaHook().incomingTpaHere(player);
        UUID fromAll = plugin.tpaHook().incomingTpaHereAll(player);

        int slot = 11;
        if (fromTpa != null) {
            put(inv, holder, slot++, named(new ItemStack(Material.ENDER_PEARL),
                    Text.color(viewer, "&b{} &7想传送过来", nameOf(fromTpa)),
                    List.of("&7对方发送了 &f/tpa &7请求,", "&7同意后他会传送到你身边。",
                            "", "&8点下方按钮处理")), null);
        }
        if (fromHere != null) {
            put(inv, holder, slot++, named(new ItemStack(Material.ENDER_EYE),
                    Text.color(viewer, "&b{} &7想让你过去", nameOf(fromHere)),
                    List.of("&7对方发送了 &f/tpahere &7请求,", "&7同意后你会传送到他身边。",
                            "", "&8点下方按钮处理")), null);
        }
        if (fromAll != null) {
            put(inv, holder, slot, named(new ItemStack(Material.BEACON),
                    Text.color(viewer, "&b{} &7广播了请求", nameOf(fromAll)),
                    List.of("&7对方使用 &f/tpahereall &7邀请所有人,", "&7同意后你会传送到他身边。",
                            "", "&8点下方按钮处理")), null);
        }

        boolean any = fromTpa != null || fromHere != null || fromAll != null;

        if (!any) {
            put(inv, holder, 22, named(new ItemStack(Material.GRAY_DYE), "&7没有待处理请求",
                    List.of("&7暂时没有人向你发送传送请求。")), null);
        }

        put(inv, holder, 20, named(new ItemStack(any ? Material.LIME_DYE : Material.GRAY_DYE),
                any ? "&a接受请求" : "&8接受请求",
                any
                        ? List.of("&7同意对方的传送请求。", "", "&8对应指令 &f/tpaccept", "", "&e点击接受")
                        : List.of("&7当前没有可接受的请求。")),
                any ? () -> {
                    player.closeInventory();
                    plugin.tpaHook().accept(player);
                } : null);

        put(inv, holder, 24, named(new ItemStack(any ? Material.RED_DYE : Material.GRAY_DYE),
                any ? "&c拒绝请求" : "&8拒绝请求",
                any
                        ? List.of("&7拒绝对方的传送请求。", "", "&8对应指令 &f/tpdeny", "", "&e点击拒绝")
                        : List.of("&7当前没有可拒绝的请求。")),
                any ? () -> {
                    player.closeInventory();
                    plugin.tpaHook().deny(player);
                } : null);

        put(inv, holder, SLOT_BACK, named(new ItemStack(Material.ARROW), "&e返回传送菜单",
                List.of("&7回到传送首页。", "", "&e点击返回")),
                () -> openHome(player));

        player.openInventory(inv);
    }

    // ------------------------------------------------------------------ 设置

    /** 接受请求 / 自动接受 开关。 */
    public void openSettings(Player player) {
        this.viewer = player;
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("tpa.setting-title", "&8传送 · 设置")));
        holder.attach(inv);
        fillBorder(inv);

        boolean enabled = plugin.tpaHook().tpaEnabled(player);
        boolean auto = plugin.tpaHook().autoAccept(player);

        put(inv, holder, 20, named(new ItemStack(enabled ? Material.LIME_DYE : Material.RED_DYE),
                enabled ? "&a接受请求:开启" : "&c接受请求:关闭",
                List.of("&7控制别人能否用 &f/tpa &7找你。",
                        "",
                        Text.color(viewer, "&7当前状态 &8» {}",
                                enabled ? Text.color(viewer, "&a开启") : Text.color(viewer, "&c关闭")),
                        "",
                        "&8对应指令 &f/tpatoggle",
                        "",
                        enabled ? Text.color(viewer, "&e点击关闭") : Text.color(viewer, "&e点击开启"))),
                () -> {
                    plugin.tpaHook().toggle(player);
                    // 指令执行后状态已变,重新读一次再渲染
                    openSettings(player);
                });

        put(inv, holder, 24, named(new ItemStack(auto ? Material.LIME_DYE : Material.RED_DYE),
                auto ? "&a自动接受:开启" : "&c自动接受:关闭",
                List.of("&7开启后,收到的传送请求会被",
                        "&7自动同意,不再需要手动确认。",
                        "",
                        Text.color(viewer, "&7当前状态 &8» {}",
                                auto ? Text.color(viewer, "&a开启") : Text.color(viewer, "&c关闭")),
                        "",
                        "&8对应指令 &f/tpauto",
                        "",
                        auto ? Text.color(viewer, "&e点击关闭") : Text.color(viewer, "&e点击开启"))),
                () -> {
                    plugin.tpaHook().toggleAuto(player);
                    openSettings(player);
                });

        put(inv, holder, SLOT_BACK, named(new ItemStack(Material.ARROW), "&e返回传送菜单",
                List.of("&7回到传送首页。", "", "&e点击返回")),
                () -> openHome(player));

        player.openInventory(inv);
    }

    // ------------------------------------------------------------------ 屏蔽名单

    /** 已屏蔽玩家列表,点击解除屏蔽。 */
    public void openIgnores(Player player, int page) {
        this.viewer = player;
        List<UUID> ignored = new ArrayList<>(plugin.tpaHook().ignoredPlayers(player));
        ignored.sort(Comparator.comparing(PlayerInfo::nameOf, String.CASE_INSENSITIVE_ORDER));

        int maxPage = Math.max(0, (ignored.size() - 1) / PAGE_SIZE);
        int current = Math.min(Math.max(page, 0), maxPage);

        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("tpa.ignore-title", "&8传送 · 屏蔽名单")));
        holder.attach(inv);
        fillBorder(inv);

        int[] slots = contentSlots();
        int start = current * PAGE_SIZE;
        for (int i = 0; i < PAGE_SIZE && start + i < ignored.size(); i++) {
            UUID id = ignored.get(start + i);
            String name = PlayerInfo.nameOf(id);
            put(inv, holder, slots[i], named(new ItemStack(Material.PLAYER_HEAD), "&b" + name,
                    List.of("&7该玩家的传送请求会被忽略。",
                            "",
                            Text.color(viewer, "&8对应指令 &f/tpaignore {}", name),
                            "",
                            "&e点击解除屏蔽")),
                    () -> {
                        player.closeInventory();
                        plugin.tpaHook().ignore(player, name);
                        plugin.messages().sendRaw(player, plugin.messages().prefix()
                                + Text.color(player, "&a已尝试解除对 &f{} &a的屏蔽。", name));
                    });
        }

        if (ignored.isEmpty()) {
            put(inv, holder, 22, named(new ItemStack(Material.GRAY_DYE), "&7屏蔽名单为空",
                    List.of("&7你没有屏蔽任何玩家。",
                            "",
                            "&7可以用 &f/tpaignore <玩家> &7添加。")), null);
        }

        put(inv, holder, SLOT_PREV, pageItem("&e上一页", current > 0,
                        Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current + 1, maxPage + 1)),
                () -> openIgnores(player, current - 1));

        put(inv, holder, SLOT_NEXT, pageItem("&e下一页", current < maxPage,
                        Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current + 1, maxPage + 1)),
                () -> openIgnores(player, current + 1));

        put(inv, holder, SLOT_BACK, named(new ItemStack(Material.ARROW), "&e返回传送菜单",
                List.of("&7回到传送首页。", "", "&e点击返回")),
                () -> openHome(player));

        player.openInventory(inv);
    }

    // ------------------------------------------------------------------ 辅助

    private static ItemStack headOf(Player player) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = head.getItemMeta();
        if (meta instanceof org.bukkit.inventory.meta.SkullMeta skull) {
            skull.setOwningPlayer(player);
            head.setItemMeta(skull);
        }
        return head;
    }

    private static String nameOf(UUID id) {
        return PlayerInfo.nameOf(id);
    }

    private ItemStack pageItem(String name, boolean enabled, String info) {
        if (!enabled) {
            return named(new ItemStack(Material.GRAY_DYE),
                    Text.color(viewer, "&8{}", plugin.lang().get(viewer, Text.stripColor(name))),
                    List.of(info, "", "&7没有更多了。"));
        }
        return named(new ItemStack(Material.SPECTRAL_ARROW), name,
                List.of(info, "", "&e点击翻页"));
    }

    private void fillBorder(Inventory inv) {
        ItemStack border = named(new ItemStack(icon("gui.icons.filler", Material.GRAY_STAINED_GLASS_PANE)),
                "&r", List.of());
        for (int slot : BORDER) {
            inv.setItem(slot, border);
        }
    }

    private void put(Inventory inv, GuideHolder holder, int slot, ItemStack item, Runnable action) {
        inv.setItem(slot, item);
        if (action != null) {
            holder.action(slot, action);
        }
    }

    private void click(Player player) {
        if (plugin.setting("gui.play-sounds", true)) {
            player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.4F, 1.6F);
        }
    }

    private static int[] contentSlots() {
        return new int[]{
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34,
                37, 38, 39, 40, 41, 42, 43
        };
    }

    private Material icon(String path, Material fallback) {
        Material material = Material.matchMaterial(plugin.setting(path, fallback.name()));
        if (material == null || !material.isItem()) {
            return fallback;
        }
        return material;
    }

    private ItemStack named(ItemStack item, String name, List<String> lore) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.setDisplayName(Text.color(viewer, name));
        meta.setLore(Text.color(viewer, lore));
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }
}
