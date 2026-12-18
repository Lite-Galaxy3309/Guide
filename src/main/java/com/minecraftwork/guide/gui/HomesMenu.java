package com.minecraftwork.guide.gui;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.hook.SimpleHomesHook;
import com.minecraftwork.guide.util.PlayerInfo;
import com.minecraftwork.guide.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * SimpleHomes 的家园界面。
 *
 * <p>SimpleHomes 没有箱子菜单,这个列表由 Guide 渲染:
 * 家园数据从它的 {@code Cache} 反射读取,传送/删除则派发它的原指令,
 * 因此家园上限、黑名单方块、传送延迟与安全检测仍然生效。</p>
 *
 * <pre>
 *   列表: 每个家园一个物品, 左键传送 / 右键删除
 *   底部: 上一页 | 设置家园 | 返回 | 下一页
 * </pre>
 */
public final class HomesMenu {

    private static final int SIZE = 54;
    private static final int PAGE_SIZE = 28;

    /** 边框槽位;45 / 47 / 49 / 53 留给底栏按钮。 */
    private static final int[] BORDER = {
            0, 1, 2, 3, 4, 5, 6, 7, 8,
            9, 17, 18, 26, 27, 35, 36, 44,
            46, 48, 50, 51, 52
    };

    private static final int SLOT_PREV = 45;
    private static final int SLOT_SET = 47;
    private static final int SLOT_BACK = 49;
    private static final int SLOT_NEXT = 53;

    private final GuidePlugin plugin;

    public HomesMenu(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    /** 打开家园列表。 */
    public void openList(Player player, int page) {
        SimpleHomesHook hook = plugin.homesHook();
        List<SimpleHomesHook.HomeView> homes = hook.homes(player);

        int maxPage = Math.max(0, (homes.size() - 1) / PAGE_SIZE);
        int current = Math.min(Math.max(page, 0), maxPage);

        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player,
                        plugin.setting("homes.title", "&8我的家园 · SimpleHomes")));
        holder.attach(inv);
        fillBorder(inv, player);

        int[] slots = contentSlots();
        int start = current * PAGE_SIZE;
        for (int i = 0; i < PAGE_SIZE && start + i < homes.size(); i++) {
            SimpleHomesHook.HomeView home = homes.get(start + i);
            Location location = home.location();

            List<String> lore = new ArrayList<>();
            lore.add(Text.color(player, "&7世界 &8» &f{}",
                    PlayerInfo.worldName(location.getWorld())));
            lore.add(Text.color(player, "&7坐标 &8» &f{}", PlayerInfo.block(location)));
            lore.add(Text.color(player, "&7朝向 &8» &f{}", PlayerInfo.facing(location)));
            lore.add("");
            lore.add(Text.color(player, "&e左键 &7传送到这里"));
            lore.add(Text.color(player, "&c右键 &7删除这个家园"));

            put(inv, holder, slots[i],
                    named(new ItemStack(Material.RED_BED), "&b" + home.name(), lore, player),
                    // 左键传送
                    ClickType.LEFT, () -> {
                        player.closeInventory();
                        hook.teleport(player, home.name());
                    },
                    // 右键 / Shift 左键删除
                    ClickType.RIGHT, () -> {
                        player.closeInventory();
                        hook.deleteHome(player, home.name());
                    });
        }

        if (homes.isEmpty()) {
            put(inv, holder, 22, named(new ItemStack(Material.GRAY_DYE),
                    Text.color(player, "&7还没有家园"),
                    List.of(Text.color(player, "&7你还没有设置任何家园。"),
                            "",
                            Text.color(player, "&7点下方 &f设置家园 &7把当前位置"),
                            Text.color(player, "&7存成一个家园。"),
                            "",
                            Text.color(player, "&8对应指令 &f/sethome")), player), null);
        }

        put(inv, holder, SLOT_SET,
                setHomeItem(player, homes.size(), hook.maxHomes(player)),
                () -> {
                    player.closeInventory();
                    String name = hook.suggestName(player);
                    hook.setHome(player, name);
                });

        put(inv, holder, SLOT_PREV,
                pageItem(player, Text.color(player, "&e上一页"), current > 0,
                        Text.color(player, "&7第 &f{} &7/ &f{} &7页",
                                current + 1, maxPage + 1)),
                () -> openList(player, current - 1));

        put(inv, holder, SLOT_NEXT,
                pageItem(player, Text.color(player, "&e下一页"), current < maxPage,
                        Text.color(player, "&7第 &f{} &7/ &f{} &7页",
                                current + 1, maxPage + 1)),
                () -> openList(player, current + 1));

        put(inv, holder, SLOT_BACK, named(new ItemStack(Material.ARROW),
                        Text.color(player, "&e返回便民菜单"),
                        List.of(Text.color(player, "&7回到便民菜单首页。"),
                                "",
                                Text.color(player, "&e点击返回")), player),
                () -> plugin.guideMenu().open(player));

        player.openInventory(inv);
        click(player);
    }

    /** "设置家园"按钮:显示当前数量与上限。 */
    private ItemStack setHomeItem(Player player, int count, int max) {
        List<String> lore = new ArrayList<>();
        lore.add(Text.color(player, "&7把你现在站的位置存成一个家园。"));
        lore.add("");
        String quota;
        if (max < 0) {
            quota = Text.color(player, "&7已用 &f{} &7个 &8(无上限)", count);
        } else {
            quota = Text.color(player, "&7已用 &f{} &7/ &f{} &7个", count, max);
        }
        lore.add(quota);
        lore.add("");
        lore.add(Text.color(player, "&7家园名会自动取一个没被占用的,"));
        lore.add(Text.color(player, "&7例如 &fhome&7、&fhome2&7。"));
        lore.add("");
        lore.add(Text.color(player, "&8对应指令 &f/sethome [名字]"));
        lore.add("");
        if (max >= 0 && count >= max) {
            lore.add(Text.color(player, "&c家园数量已达上限。"));
            return named(new ItemStack(Material.GRAY_DYE),
                    Text.color(player, "&8设置家园"), lore, player);
        }
        lore.add(Text.color(player, "&e点击设置家园"));
        return named(new ItemStack(icon("gui.icons.homes-set", Material.WHITE_BED)),
                Text.color(player, "&b设置家园"), lore, player);
    }

    /** 读配置里的图标材质;无效或不是物品时回退。 */
    private Material icon(String path, Material fallback) {
        Material material = Material.matchMaterial(plugin.setting(path, fallback.name()));
        if (material == null || !material.isItem()) {
            return fallback;
        }
        return material;
    }

    private ItemStack pageItem(Player player, String name, boolean enabled, String info) {
        if (!enabled) {
            return named(new ItemStack(Material.GRAY_DYE), "&8" + Text.stripColor(name),
                    List.of(info, "", Text.color(player, "&7没有更多了。")), player);
        }
        return named(new ItemStack(Material.SPECTRAL_ARROW), name,
                List.of(info, "", Text.color(player, "&e点击翻页")), player);
    }

    // ------------------------------------------------------------------ 辅助

    private void fillBorder(Inventory inv, Player player) {
        ItemStack border = named(new ItemStack(
                        icon("gui.icons.filler", Material.GRAY_STAINED_GLASS_PANE)),
                "&r", List.of(), player);
        for (int slot : BORDER) {
            inv.setItem(slot, border);
        }
    }

    /** 登记一个物品,并分别绑定左键与右键动作。 */
    private void put(Inventory inv, GuideHolder holder, int slot, ItemStack item,
                     ClickType leftType, Runnable leftAction,
                     ClickType rightType, Runnable rightAction) {
        inv.setItem(slot, item);
        holder.action(slot, leftType, leftAction);
        holder.action(slot, rightType, rightAction);
    }

    private void put(Inventory inv, GuideHolder holder, int slot, ItemStack item, Runnable action) {
        inv.setItem(slot, item);
        if (action != null) {
            holder.action(slot, action);
        }
    }

    private void click(Player player) {
        if (plugin.setting("gui.play-sounds", true)) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.5F, 1.7F);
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

    /** 设置物品名字与 lore,并按 {@code to} 的语言渲染。 */
    private static ItemStack named(ItemStack item, String name, List<String> lore, Player to) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.setDisplayName(Text.color(to, name));
        meta.setLore(Text.color(to, lore));
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }
}
