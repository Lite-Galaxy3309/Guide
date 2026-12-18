package com.minecraftwork.guide.tutorial;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.gui.GuideHolder;
import com.minecraftwork.guide.util.Lang;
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
import java.util.List;

/**
 * 使用教程区的两级界面:分类首页 → 分类下的条目 → 聊天栏阅读。
 *
 * <p>说明文字走 {@link Lang} 词典(按玩家语言),教程正文来自
 * {@link TutorialCatalog}(yml 里自带 zh / en 两段),所以两种语言都完整。</p>
 */
public final class TutorialMenu {

    private static final int SIZE = 54;

    /** 首页分类槽位,最多 14 个分类。 */
    private static final int[] CATEGORY_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25
    };

    /** 分类页条目槽位,每页 21 条。 */
    private static final int[] TOPIC_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };

    private static final int BORDER_SLOTS_CENTER = 4;

    private final GuidePlugin plugin;

    public TutorialMenu(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    private TutorialCatalog catalog() {
        return plugin.tutorial();
    }

    /* ------------------------------------------------------------------ 首页 */

    /** 教程首页:按分类列出入口。 */
    public void openHome(Player player) {
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("tutorial.title", "&8使用教程")));
        holder.attach(inv);
        border(player, inv, holder);

        List<TutorialCatalog.Category> categories = catalog().categories();
        for (int index = 0; index < categories.size() && index < CATEGORY_SLOTS.length; index++) {
            TutorialCatalog.Category category = categories.get(index);
            if (category == null) {
                continue;
            }
            String name = localized(player, category.zhName(), category.enName());
            String summary = localized(player, category.zhSummary(), category.enSummary());
            int count = catalog().countOf(category.id());

            List<String> lore = new ArrayList<>();
            lore.add("&7" + summary);
            lore.add("");
            lore.add(Text.color(player, "&7共 &f{} &7篇", count));
            lore.add("");
            lore.add("&e点击查看");

            int slot = CATEGORY_SLOTS[index];
            put(inv, holder, slot, icon(player, category.icon(), "&b" + name, lore),
                    () -> openCategory(player, category.id(), 0));
        }

        put(inv, holder, 49, icon(player, Material.WRITABLE_BOOK, "&e使用教程", List.of(
                        "&7按主题分类的使用教程。",
                        "",
                        Text.color(player, "&7共 &f{} &7个分类、&f{} &7个条目", categories.size(), catalog().total()),
                        "",
                        "&7正文在聊天栏逐页阅读,",
                        "&7点条目开始阅读。")),
                null);

        put(inv, holder, 45, icon(player, Material.ARROW, "&e返回便民菜单",
                List.of("&7回到便民菜单首页。")),
                () -> plugin.openMenu(player));
        put(inv, holder, 53, icon(player, Material.BARRIER, "&c关闭菜单",
                List.of("&7点击关闭")),
                player::closeInventory);

        player.openInventory(inv);
        click(player);
    }

    /* ------------------------------------------------------------------ 分类页 */

    /** 某个分类下的条目,分页显示。 */
    public void openCategory(Player player, String categoryId, int page) {
        TutorialCatalog.Category category = catalog().category(categoryId);
        List<TutorialCatalog.Topic> topics = catalog().topicsOf(categoryId);
        if (category == null) {
            openHome(player);
            return;
        }

        int pages = Math.max(1, (topics.size() + TOPIC_SLOTS.length - 1) / TOPIC_SLOTS.length);
        int current = Math.max(0, Math.min(page, pages - 1));

        GuideHolder holder = new GuideHolder();
        String title = categoryTitle(player, category);
        Inventory inv = Bukkit.createInventory(holder, SIZE, Text.component(player, title));
        holder.attach(inv);
        border(player, inv, holder);

        int start = current * TOPIC_SLOTS.length;
        for (int index = 0; index < TOPIC_SLOTS.length && start + index < topics.size(); index++) {
            TutorialCatalog.Topic topic = topics.get(start + index);
            String name = localized(player, topic.zhTitle(), topic.enTitle());
            int lineCount = linesFor(player, topic).size();

            List<String> lore = new ArrayList<>();
            lore.add(Text.color(player, "&7共 &f{} &7行正文", lineCount));
            lore.add("");
            lore.add("&e点击在聊天栏阅读");

            put(inv, holder, TOPIC_SLOTS[index], icon(player, topic.icon(), "&b" + name, lore),
                    () -> read(player, topic));
        }

        if (topics.isEmpty()) {
            put(inv, holder, 22, icon(player, Material.GRAY_DYE, "&7这个分类还没有条目", List.of()),
                    null);
        }

        put(inv, holder, 45, icon(player, Material.ARROW, "&e返回教程首页",
                List.of("&7回到教程分类列表。")),
                () -> openHome(player));

        put(inv, holder, 49, icon(player, Material.PAPER, "&e" + localized(
                        player, category.zhName(), category.enName()),
                List.of(
                        "&7" + localized(player, category.zhSummary(), category.enSummary()),
                        "",
                        Text.color(player, "&7共 &f{} &7篇", topics.size()))),
                null);

        if (pages > 1) {
            put(inv, holder, 48, icon(player, Material.SPECTRAL_ARROW, "&e上一页",
                            List.of(Text.color(player, "&7第 &f{} &7/ &f{} &7页", current + 1, pages))),
                    current > 0 ? () -> openCategory(player, categoryId, current - 1) : null);
            put(inv, holder, 50, icon(player, Material.SPECTRAL_ARROW, "&e下一页",
                            List.of(Text.color(player, "&7第 &f{} &7/ &f{} &7页", current + 1, pages))),
                    current < pages - 1 ? () -> openCategory(player, categoryId, current + 1) : null);
        }

        put(inv, holder, 53, icon(player, Material.BARRIER, "&c关闭菜单",
                List.of("&7点击关闭")),
                player::closeInventory);

        player.openInventory(inv);
    }

    /* ------------------------------------------------------------------ 阅读 */

    /** 把一条教程送进聊天栏分页阅读。 */
    private void read(Player player, TutorialCatalog.Topic topic) {
        player.closeInventory();
        plugin.pager().start(player, localized(player, topic.zhTitle(), topic.enTitle()),
                linesFor(player, topic));
    }

    /**
     * 按玩家语言取正文。
     *
     * <p>双语模式下先放整段英文、再放整段中文——正文太长,
     * 逐行拼 {@code English / 中文} 会完全没法读。</p>
     */
    private List<String> linesFor(Player player, TutorialCatalog.Topic topic) {
        String mode = plugin.lang().languageOf(player);
        if (Lang.ZH.equals(mode)) {
            return topic.zhLines();
        }
        if (Lang.EN.equals(mode)) {
            return topic.enLines();
        }
        List<String> out = new ArrayList<>(topic.enLines());
        out.add("");
        out.add("&8&m--------&r &b中文 &8&m--------");
        out.addAll(topic.zhLines());
        return out;
    }

    /** 标题:纯英文模式给英文,纯中文模式给中文,双语给「英文 / 中文」。 */
    private String localized(Player player, String zh, String en) {
        String mode = plugin.lang().languageOf(player);
        if (Lang.ZH.equals(mode)) {
            return zh;
        }
        if (Lang.EN.equals(mode)) {
            return en;
        }
        return en.equals(zh) ? zh : en + " / " + zh;
    }

    /** 分类页标题:配置模板里 {category} 换成已本地化的分类名。 */
    private String categoryTitle(Player player, TutorialCatalog.Category category) {
        String template = plugin.setting("tutorial.category-title", "&8使用教程 · {category}");
        String head = plugin.lang().get(player, template);
        return Text.replace(head, "category",
                localized(player, category.zhName(), category.enName()));
    }

    /* ------------------------------------------------------------------ 组件 */

    private void border(Player player, Inventory inv, GuideHolder holder) {
        Material material = Material.matchMaterial(
                plugin.setting("gui.icons.filler", "GRAY_STAINED_GLASS_PANE"));
        ItemStack pane = icon(player, material == null ? Material.GRAY_STAINED_GLASS_PANE : material,
                "&r", List.of());
        int[] border = {
                0, 1, 2, 3, 4, 5, 6, 7, 8,
                9, 17, 18, 26, 27, 35, 36, 44,
                46, 47, 51, 52
        };
        for (int slot : border) {
            inv.setItem(slot, pane);
        }
        inv.setItem(BORDER_SLOTS_CENTER, pane);
        holder.attach(inv);
    }

    private ItemStack icon(Player player, Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material == null ? Material.PAPER : material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.setDisplayName(Text.color(player, name));
        if (lore != null && !lore.isEmpty()) {
            meta.setLore(Text.color(player, lore));
        }
        meta.addItemFlags(ItemFlag.values());
        stack.setItemMeta(meta);
        return stack;
    }

    private void put(Inventory inv, GuideHolder holder, int slot, ItemStack item, Runnable action) {
        if (item == null) {
            return;
        }
        inv.setItem(slot, item);
        if (action != null) {
            holder.action(slot, action);
        }
    }

    private void click(Player player) {
        if (plugin.setting("settings.play-sounds", true)) {
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.6F, 1.4F);
        }
    }
}
