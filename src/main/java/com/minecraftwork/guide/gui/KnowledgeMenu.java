package com.minecraftwork.guide.gui;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.knowledge.ChatPager;
import com.minecraftwork.guide.knowledge.Element;
import com.minecraftwork.guide.knowledge.GameEntry;
import com.minecraftwork.guide.knowledge.GeographyEntry;
import com.minecraftwork.guide.knowledge.HistoryEntry;
import com.minecraftwork.guide.knowledge.MathTopic;
import com.minecraftwork.guide.knowledge.PeriodicLayout;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 知识分区的全部界面。
 *
 * <p>结构:</p>
 * <pre>
 *   知识分区首页
 *     ├─ 元素周期表
 *     │    ├─ 第 1 屏(1-5 周期 · 1-9 族)   ┐
 *     │    ├─ 第 2 屏(1-5 周期 · 10-18 族)  ├─ 点击元素 → 元素详情(属性 + 故事)
 *     │    ├─ 第 3 屏(6-7 周期)             │
 *     │    └─ 第 4 屏(镧系 / 锕系)          ┘
 *     └─ 世界历史
 *          ├─ 中国历史(按时代分组 → 条目列表 → 正文聊天分页)
 *          └─ 世界历史(同上)
 * </pre>
 */
public final class KnowledgeMenu {

    private static final int SIZE = 54;

    private static final int[] BORDER = {
            0, 1, 2, 3, 4, 5, 6, 7, 8,
            9, 17, 18, 26, 27, 35, 36, 44,
            45, 46, 47, 48, 49, 50, 51, 52, 53
    };

    private final GuidePlugin plugin;

    /** 构建界面期间正在为哪名玩家渲染。翻译按这名玩家的语言走,为 null 时回退服务器默认语言。 */
    private Player viewer;

    public KnowledgeMenu(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    // ================================================================== 首页

    /** 知识分区首页:游戏知识与现实知识两个大分区。 */
    public void openHome(Player player) {
        this.viewer = player;
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("knowledge.title", "&8知识分区")));
        holder.attach(inv);
        fillBorder(inv);

        int minecraft = plugin.knowledge().minecraftTopics().size();
        int blueArchive = plugin.knowledge().baEntries().size();
        int reality = plugin.knowledge().elements().size()
                + plugin.knowledge().mathTopics().size()
                + plugin.knowledge().geographyTopics().size()
                + plugin.knowledge().chinaHistory().size()
                + plugin.knowledge().worldHistory().size();

        put(inv, holder, 20, named(new ItemStack(Material.GRASS_BLOCK), "&a游戏知识", List.of(
                        "&7游戏里的攻略与设定资料。",
                        "",
                        Text.color(viewer, "&7Minecraft &8» &f{} &7条", minecraft),
                        Text.color(viewer, "&7蔚蓝档案 &8» &f{} &7条", blueArchive),
                        "",
                        "&7包含:",
                        "&8· Minecraft 攻略与基础信息",
                        "&8· 蔚蓝档案 世界观 / 学院 / 剧情 / 角色",
                        "",
                        "&e点击进入")),
                () -> openGameHome(player));

        put(inv, holder, 24, named(new ItemStack(Material.BOOKSHELF), "&b现实知识", List.of(
                        "&7现实世界的知识与公式。",
                        "",
                        Text.color(viewer, "&7共收录 &f{} &7条内容", reality),
                        "",
                        "&7包含:",
                        "&8· 元素周期表(118 种元素)",
                        "&8· 数学公式与经典题型",
                        "&8· 地理基础知识与公式",
                        "&8· 中国历史与世界历史",
                        "",
                        "&e点击进入")),
                () -> openRealityHome(player));

        put(inv, holder, 22, infoItem(Material.NETHER_STAR, "&e知识分区", List.of(
                "&7这里分成两个大类:",
                "",
                "&a游戏知识 &8—— &7攻略、设定、剧情、角色",
                "&b现实知识 &8—— &7化学、数学、地理、历史",
                "",
                "&7所有正文都可以在聊天栏逐页阅读,",
                "&7也可以用指令直接查询。")), null);

        put(inv, holder, 49, named(new ItemStack(Material.ARROW), "&e返回便民菜单",
                List.of("&7回到便民菜单首页")),
                () -> plugin.openMenu(player));

        player.openInventory(inv);
        click(player);
    }

    // ================================================================== 游戏知识

    /** 游戏知识首页。 */
    public void openGameHome(Player player) {
        this.viewer = player;
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("knowledge.game-title", "&8游戏知识")));
        holder.attach(inv);
        fillBorder(inv);

        boolean hasMinecraft = plugin.knowledge().hasMinecraft();
        boolean hasBlueArchive = plugin.knowledge().hasBlueArchive();

        put(inv, holder, 20, hasMinecraft
                        ? named(new ItemStack(Material.GRASS_BLOCK), "&aMinecraft 攻略", List.of(
                        "&7从第一天活下来到通关末地,",
                        "&7系统整理的基础信息与攻略。",
                        "",
                        Text.color(viewer, "&7共 &f{} &7个专题,", plugin.knowledge().minecraftTopics().size()),
                        Text.color(viewer, "&7分为 &f{} &7个分类。", plugin.knowledge().minecraftCategories().size()),
                        "",
                        "&7每个专题都有要点清单与详细讲解,",
                        "&7可以在聊天栏逐页阅读。",
                        "",
                        "&e点击进入"))
                        : disabled(Material.GRAY_DYE, "&7Minecraft 攻略", "&7攻略数据未载入"),
                () -> openMinecraftHome(player));

        put(inv, holder, 24, hasBlueArchive
                        ? named(new ItemStack(Material.WRITTEN_BOOK), "&d蔚蓝档案 资料", List.of(
                        "&7《蔚蓝档案》的世界观、术语、",
                        "&7学院、剧情与角色资料。",
                        "",
                        Text.color(viewer, "&7共 &f{} &7条资料,", plugin.knowledge().baEntries().size()),
                        Text.color(viewer, "&7分为 &f{} &7个板块。", plugin.knowledge().baCategories().size()),
                        "",
                        "&7角色资料按学院收录,",
                        "&7剧情资料带有剧透提示。",
                        "",
                        "&e点击进入"))
                        : disabled(Material.GRAY_DYE, "&7蔚蓝档案 资料", "&7资料未载入"),
                () -> openBaHome(player));

        put(inv, holder, 49, named(new ItemStack(Material.ARROW), "&e返回知识分区",
                List.of("&7回到知识分区首页")), () -> openHome(player));

        player.openInventory(inv);
        click(player);
    }

    // ================================================================== 现实知识

    /** 现实知识首页。 */
    public void openRealityHome(Player player) {
        this.viewer = player;
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("knowledge.reality-title", "&8现实知识")));
        holder.attach(inv);
        fillBorder(inv);

        boolean hasElements = plugin.knowledge().hasElements();
        boolean hasHistory = plugin.knowledge().hasHistory();
        boolean hasMath = plugin.knowledge().hasMath();
        boolean hasGeography = plugin.knowledge().hasGeography();

        put(inv, holder, 19, hasElements
                        ? named(new ItemStack(Material.BREWING_STAND), "&b元素周期表", List.of(
                        "&7现实排布的化学元素周期表。",
                        "",
                        Text.color(viewer, "&7收录 &f{} &7种元素,", plugin.knowledge().elements().size()),
                        "&7按真实的族与周期排列。",
                        "",
                        "&7点进任意元素,可以查看:",
                        "&8· 原子序数、相对原子质量",
                        "&8· 电子排布、电负性",
                        "&8· 熔点、沸点、密度",
                        "&8· 发现者与发现年份",
                        "&8· 它背后的故事",
                        "",
                        "&e点击进入"))
                        : disabled(Material.GRAY_DYE, "&7元素周期表", "&7知识数据未载入"),
                () -> openPeriodic(player, PeriodicLayout.Page.MAIN_LEFT, 0));

        put(inv, holder, 21, hasMath
                        ? named(new ItemStack(Material.ENCHANTED_BOOK), "&a数学公式与题型", List.of(
                        "&7从小学到高中的公式合集,",
                        "&7每个知识点都附带经典题型。",
                        "",
                        "&7小学 &8· &7初中 &8· &7高中 三段",
                        Text.color(viewer, "&7共 &f{} &7个知识点", plugin.knowledge().mathTopics().size()),
                        "",
                        "&7每个知识点包含:",
                        "&8· 公式清单(带序号)",
                        "&8· 经典题型与解法要点",
                        "",
                        "&e点击进入"))
                        : disabled(Material.GRAY_DYE, "&7数学公式与题型", "&7知识数据未载入"),
                () -> openMathHome(player));

        put(inv, holder, 23, hasGeography
                        ? named(new ItemStack(Material.FILLED_MAP), "&e地理知识", List.of(
                        "&7初中到高中的地理基础知识,",
                        "&7以及全部可计算的公式。",
                        "",
                        "&7初中 &8· &7高中 两段",
                        Text.color(viewer, "&7共 &f{} &7个知识点", plugin.knowledge().geographyTopics().size()),
                        "",
                        "&7每个知识点包含:",
                        "&8· 核心基础知识",
                        "&8· 公式与判读规则",
                        "",
                        "&e点击进入"))
                        : disabled(Material.GRAY_DYE, "&7地理知识", "&7知识数据未载入"),
                () -> openGeographyHome(player));

        put(inv, holder, 25, hasHistory
                        ? named(new ItemStack(Material.WRITTEN_BOOK), "&b世界历史", List.of(
                        "&7从文明起源到当代世界的通史。",
                        "",
                        Text.color(viewer, "&7中国历史 &8» &f{} &7个专题", plugin.knowledge().chinaHistory().size()),
                        Text.color(viewer, "&7世界历史 &8» &f{} &7个专题", plugin.knowledge().worldHistory().size()),
                        "",
                        "&7每个专题都有详细正文,",
                        "&7可逐页阅读。",
                        "",
                        "&e点击进入"))
                        : disabled(Material.GRAY_DYE, "&7世界历史", "&7知识数据未载入"),
                () -> openHistoryHome(player));

        put(inv, holder, 49, named(new ItemStack(Material.ARROW), "&e返回知识分区",
                List.of("&7回到知识分区首页")),
                () -> openHome(player));

        player.openInventory(inv);
        click(player);
    }

    // ================================================================== 周期表

    /** 打开周期表的某一屏。 */
    public void openPeriodic(Player player, PeriodicLayout.Page page, int ignoredPage) {
        this.viewer = player;
        if (!plugin.knowledge().hasElements()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c元素数据未载入。"));
            return;
        }
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, "&8元素周期表 &7· &f{}", page.label()));
        holder.attach(inv);
        fillBorder(inv);

        // 逐行铺元素,保持真实的族/周期位置
        List<PeriodicLayout.Placed> placed = PeriodicLayout.elementsOn(page, plugin.knowledge().elements());
        Set<Integer> elementSlots = new HashSet<>();
        for (PeriodicLayout.Placed item : placed) {
            int slot = item.slot();
            if (slot < 0 || slot >= PeriodicLayout.ELEMENT_SLOTS) {
                continue;
            }
            Element element = item.element();
            inv.setItem(slot, elementIcon(element));
            holder.action(slot, () -> openElement(player, element.number()));
            elementSlots.add(slot);
        }

        // 镧系/锕系的占位提示(现实表里第 6、7 周期第 3 族的位置)
        // 这两个位置本来就是 f 区元素腾出来的,布局保证没有元素占用;
        // 但不能用 getItem()==null 判断 —— 边框那一步已经铺过灰色玻璃板了。
        for (int slot = 0; slot < PeriodicLayout.ELEMENT_SLOTS; slot++) {
            if (PeriodicLayout.isFBlockPlaceholder(page, slot) && !elementSlots.contains(slot)) {
                inv.setItem(slot, named(new ItemStack(Material.BOOKSHELF), "&5镧系 / 锕系",
                        List.of("&7共 30 种元素(57-71、89-103),", "&7在现实周期表中单独列出。",
                                "", "&e点击查看镧系 / 锕系")));
                holder.action(slot, () -> openPeriodic(player, PeriodicLayout.Page.F_BLOCK, 0));
            }
        }

        // 底部导航行(45-53):元素只用到 0-44,这一行是干净的
        PeriodicLayout.Page previous = page.previous();
        PeriodicLayout.Page next = page.next();
        if (previous != null) {
            put(inv, holder, 45, navItem("&e← 上一屏", previous.label()),
                    () -> openPeriodic(player, previous, 0));
        }
        if (next != null) {
            put(inv, holder, 53, navItem("&e下一屏 →", next.label()),
                    () -> openPeriodic(player, next, 0));
        }
        // 四个屏的快捷跳转,方便来回对照
        PeriodicLayout.Page[] all = PeriodicLayout.Page.values();
        int[] jumpSlots = {47, 48, 49, 50};
        for (int i = 0; i < all.length && i < jumpSlots.length; i++) {
            PeriodicLayout.Page target = all[i];
            boolean here = target == page;
            put(inv, holder, jumpSlots[i], named(
                            new ItemStack(here ? Material.LIME_DYE : Material.GRAY_DYE),
                            Text.color(viewer, (here ? "&a" : "&7") + "第 {} 屏", i + 1),
                            List.of("&7" + target.label(),
                                    here ? "&a当前所在" : "&e点击跳转")),
                    here ? null : () -> openPeriodic(player, target, 0));
        }
        put(inv, holder, 46, legendItem(), null);
        put(inv, holder, 51, named(new ItemStack(Material.ARROW), "&e返回现实知识",
                List.of("&7回到现实知识首页")), () -> openRealityHome(player));
        put(inv, holder, 52, named(new ItemStack(Material.BARRIER), "&c关闭",
                List.of("&7关闭菜单")), player::closeInventory);

        player.openInventory(inv);
        click(player);
    }

    /** 单个元素的详情:属性 + 故事(故事在聊天栏分页)。 */
    public void openElement(Player player, int number) {
        this.viewer = player;
        Element element = plugin.knowledge().byNumber(number);
        if (element == null) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c找不到该元素。"));
            return;
        }
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, "&8元素 &7· &f{} {}", element.nameZh(), element.symbol()));
        holder.attach(inv);
        fillBorder(inv);

        // 中央大图标:用元素符号当名字
        put(inv, holder, 4, elementDetailIcon(element), null);

        String color = element.color();
        put(inv, holder, 19, infoItem(Material.PAPER, "&b基本信息", List.of(
                Text.color(viewer, "&7原子序数 &8» &f{}", element.number()),
                Text.color(viewer, "&7元素符号 &8» {}", color + element.symbol()),
                Text.color(viewer, "&7中文名 &8» &f{}", element.nameZh()),
                Text.color(viewer, "&7英文名 &8» &f{}", element.nameEn()),
                Text.color(viewer, "&7分类 &8» {}", color + element.category()))), null);

        put(inv, holder, 20, infoItem(Material.COMPASS, "&b周期表位置", List.of(
                Text.color(viewer, "&7周期 &8» &f第 {} 周期", element.period()),
                Text.color(viewer, "&7族 &8» &f{}", groupText(element)),
                Text.color(viewer, "&7相对原子质量 &8» &f{}", element.mass()))), null);

        put(inv, holder, 21, infoItem(Material.REDSTONE, "&b原子结构", List.of(
                Text.color(viewer, "&7电子排布 &8» &f{}", element.config()),
                Text.color(viewer, "&7电负性 &8» &f{}", element.electronegativity()))), null);

        put(inv, holder, 22, infoItem(Material.BLAZE_POWDER, "&b物理性质", List.of(
                Text.color(viewer, "&7熔点 &8» &f{}", element.melting()),
                Text.color(viewer, "&7沸点 &8» &f{}", element.boiling()),
                Text.color(viewer, "&7密度 &8» &f{}", element.density()))), null);

        put(inv, holder, 23, infoItem(Material.NAME_TAG, "&b发现历程", List.of(
                Text.color(viewer, "&7发现年份 &8» &f{}", element.discoveredYear()),
                Text.color(viewer, "&7发现者 &8» &f{}", element.discoverer()))), null);

        // 故事按钮
        List<String> storyLore = new ArrayList<>();
        storyLore.add("&7点击在聊天栏阅读这个元素");
        storyLore.add(Text.color(viewer, "&7背后的故事(约 {} 字)。", element.story().length()));
        storyLore.add("");
        for (String preview : preview(element)) {
            storyLore.add(Text.color(viewer, "&8{}", plugin.lang().get(viewer, preview)));
        }
        storyLore.add("");
        storyLore.add("&e点击阅读全文");
        put(inv, holder, 31, infoItem(Material.WRITTEN_BOOK, "&b背后的故事", storyLore),
                () -> {
                    player.closeInventory();
                    startReading(player,
                            plugin.lang().get(viewer, "{} {} 的故事", element.nameZh(), element.symbol()),
                            element.storyParagraphs());
                });

        put(inv, holder, 48, named(new ItemStack(Material.ARROW), "&e返回周期表",
                List.of("&7回到元素周期表")), () -> openPeriodic(player, PeriodicLayout.Page.MAIN_LEFT, 0));
        put(inv, holder, 50, named(new ItemStack(Material.BARRIER), "&c关闭",
                List.of("&7关闭菜单")), player::closeInventory);

        player.openInventory(inv);
        click(player);
    }

    // ================================================================== 历史

    /** 历史分区首页:中国史 / 世界史。 */
    public void openHistoryHome(Player player) {
        this.viewer = player;
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("knowledge.history-title", "&8世界历史")));
        holder.attach(inv);
        fillBorder(inv);

        put(inv, holder, 20, named(new ItemStack(Material.RED_BANNER), "&c中国历史", List.of(
                "&7从夏商周到近现代的通史。",
                "",
                Text.color(viewer, "&7共 &f{} &7个专题,", plugin.knowledge().chinaHistory().size()),
                "&7按时代分为:",
                "&8· 先秦 &8· 秦汉 &8· 魏晋南北朝",
                "&8· 隋唐 &8· 宋辽夏金元",
                "&8· 明清 &8· 近现代",
                "",
                "&e点击进入")),
                () -> openHistoryList(player, true, null, 0));

        put(inv, holder, 24, named(new ItemStack(Material.GLOBE_BANNER_PATTERN), "&b世界历史", List.of(
                "&7从两河流域到当代世界的通史。",
                "",
                Text.color(viewer, "&7共 &f{} &7个专题,", plugin.knowledge().worldHistory().size()),
                "&7按时代分为:",
                "&8· 古代文明 &8· 古典时代 &8· 中世纪",
                "&8· 文艺复兴与大航海",
                "&8· 近代革命 &8· 工业时代",
                "&8· 世界大战 &8· 当代世界",
                "",
                "&e点击进入")),
                () -> openHistoryList(player, false, null, 0));

        put(inv, holder, 49, named(new ItemStack(Material.ARROW), "&e返回现实知识",
                List.of("&7回到现实知识首页")), () -> openRealityHome(player));

        player.openInventory(inv);
        click(player);
    }

    /**
     * 历史条目列表(按时代分组)。
     *
     * @param china true 表示中国史
     * @param era   选中的时代;null 表示显示全部
     * @param page  页码
     */
    public void openHistoryList(Player player, boolean china, String era, int page) {
        this.viewer = player;
        List<HistoryEntry> all = china
                ? plugin.knowledge().chinaHistory()
                : plugin.knowledge().worldHistory();

        List<HistoryEntry> shown = new ArrayList<>();
        for (HistoryEntry entry : all) {
            if (era == null || era.equals(entry.era())) {
                shown.add(entry);
            }
        }

        int perPage = 28;
        int maxPage = Math.max(1, (int) Math.ceil(shown.size() / (double) perPage));
        int current = Math.max(0, Math.min(page, maxPage - 1));

        GuideHolder holder = new GuideHolder();
        String title = era == null
                ? plugin.lang().get(player, china ? "&8中国历史" : "&8世界历史")
                : plugin.lang().get(player, china ? "&8中国历史 &7· &f{}" : "&8世界历史 &7· &f{}", era);
        Inventory inv = Bukkit.createInventory(holder, SIZE, Text.component(player, title));
        holder.attach(inv);
        fillBorder(inv);

        int[] content = contentSlots();
        int from = current * perPage;
        for (int i = 0; i < perPage; i++) {
            int index = from + i;
            if (index >= shown.size()) {
                break;
            }
            HistoryEntry entry = shown.get(index);
            inv.setItem(content[i], historyIcon(entry));
            holder.action(content[i], () -> openHistoryDetail(player, entry.id(), china, era, current));
        }

        // 底栏:翻页 / 筛选 / 返回 / 关闭
        if (current > 0) {
            put(inv, holder, 45, named(new ItemStack(Material.SPECTRAL_ARROW), "&e上一页",
                    List.of(Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current, maxPage))),
                    () -> openHistoryList(player, china, era, current - 1));
        }
        put(inv, holder, 48, named(new ItemStack(Material.ARROW), "&e返回",
                List.of("&7回到历史分区")), () -> openHistoryHome(player));

        put(inv, holder, 49, named(new ItemStack(Material.HOPPER), "&b按时代筛选",
                List.of(Text.color(viewer, "&7当前 &8» &f{}", era == null ? plugin.lang().get(viewer, "全部时代") : era),
                        Text.color(viewer, "&7共 &f{} &7个专题,", all.size()),
                        Text.color(viewer, "&7当前显示 &f{} &7个。", shown.size()),
                        "",
                        "&e点击选择时代")),
                () -> openEraPicker(player, china, current));

        put(inv, holder, 50, named(new ItemStack(Material.BARRIER), "&c关闭",
                List.of("&7关闭菜单")), player::closeInventory);

        if (current + 1 < maxPage) {
            put(inv, holder, 53, named(new ItemStack(Material.SPECTRAL_ARROW), "&e下一页",
                    List.of(Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current + 2, maxPage))),
                    () -> openHistoryList(player, china, era, current + 1));
        }

        player.openInventory(inv);
        click(player);
    }

    /** 时代筛选菜单。 */
    public void openEraPicker(Player player, boolean china, int returnPage) {
        this.viewer = player;
        List<String> eras = china ? CHINA_ERAS : WORLD_ERAS;
        List<HistoryEntry> all = china
                ? plugin.knowledge().chinaHistory()
                : plugin.knowledge().worldHistory();

        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, "&8选择时代 &7· {}",
                        plugin.lang().get(player, china ? "中国历史" : "世界历史")));
        holder.attach(inv);
        fillBorder(inv);

        // 全部
        put(inv, holder, 4, named(new ItemStack(Material.NETHER_STAR), "&b全部时代",
                List.of(Text.color(viewer, "&7显示全部 &f{} &7个专题", all.size()), "", "&e点击查看")),
                () -> openHistoryList(player, china, null, 0));

        int[] slots = contentSlots();
        for (int i = 0; i < eras.size() && i < slots.length; i++) {
            String value = eras.get(i);
            long count = all.stream().filter(entry -> value.equals(entry.era())).count();
            put(inv, holder, slots[i], named(new ItemStack(Material.BOOK), "&b" + value,
                    List.of(Text.color(viewer, "&7共 &f{} &7个专题", count), "", "&e点击查看")),
                    () -> openHistoryList(player, china, value, 0));
        }

        put(inv, holder, 49, named(new ItemStack(Material.ARROW), "&e返回列表",
                List.of("&7回到条目列表")),
                () -> openHistoryList(player, china, null, returnPage));

        player.openInventory(inv);
        click(player);
    }

    /** 历史条目详情:在聊天栏分页显示正文。 */
    public void openHistoryDetail(Player player, String id, boolean china, String era, int returnPage) {
        this.viewer = player;
        HistoryEntry entry = plugin.knowledge().historyById(id);
        if (entry == null) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c找不到该条目。"));
            return;
        }
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, "&8{}", entry.title()));
        holder.attach(inv);
        fillBorder(inv);

        put(inv, holder, 4, named(new ItemStack(Material.WRITTEN_BOOK), "&b" + entry.title(), List.of(
                Text.color(viewer, "&7时代 &8» &f{}", entry.era()),
                Text.color(viewer, "&7年代 &8» &f{}", entry.years()),
                "",
                "&7" + entry.summary())), null);

        put(inv, holder, 20, infoItem(Material.PAPER, "&b内容概览", List.of(
                Text.color(viewer, "&7正文长度 &8» &f{} &7字", entry.body().length()),
                Text.color(viewer, "&7预计阅读 &8» &f约 {} &7分钟", entry.readingMinutes()),
                Text.color(viewer, "&7段落数 &8» &f{}", entry.bodyParagraphs().size()))), null);

        put(inv, holder, 22, infoItem(Material.BOOK, "&b分段阅读", buildParagraphLore(entry)), null);

        put(inv, holder, 24, infoItem(Material.EXPERIENCE_BOTTLE, "&b完整阅读", List.of(
                "&7在聊天栏从头开始阅读全文,",
                "&7可以用按钮翻页。",
                "",
                "&e点击开始阅读")),
                () -> {
                    player.closeInventory();
                    startReading(player, entry.title(), entry.bodyParagraphs());
                });

        put(inv, holder, 48, named(new ItemStack(Material.ARROW), "&e返回列表",
                List.of("&7回到条目列表")),
                () -> openHistoryList(player, china, era, returnPage));
        put(inv, holder, 50, named(new ItemStack(Material.BARRIER), "&c关闭",
                List.of("&7关闭菜单")), player::closeInventory);

        player.openInventory(inv);
        click(player);
    }

    // ================================================================== 数学

    /** 数学分区首页:按学段选择。 */
    public void openMathHome(Player player) {
        this.viewer = player;
        List<MathTopic> all = plugin.knowledge().mathTopics();
        if (all.isEmpty()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c数学数据未载入。"));
            return;
        }
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("knowledge.math-title", "&8数学公式与题型")));
        holder.attach(inv);
        fillBorder(inv);

        // 三个学段
        String[][] stages = {
                {"小学", "&a", "数与运算、图形、量与计量、典型应用题"},
                {"初中", "&e", "数与式、方程不等式、函数、几何、统计概率"},
                {"高中", "&c", "集合函数、三角数列、不等式、立几解几、导数"}
        };
        int[] slots = {20, 22, 24};
        for (int i = 0; i < stages.length; i++) {
            String stage = stages[i][0];
            String color = stages[i][1];
            String desc = plugin.lang().get(viewer, stages[i][2]);
            List<MathTopic> ofStage = plugin.knowledge().mathByStage(stage);
            int formulas = 0;
            int problems = 0;
            for (MathTopic topic : ofStage) {
                formulas += topic.formulaCount();
                problems += topic.problemCount();
            }

            List<String> lore = new ArrayList<>();
            for (String line : wrapPlain(desc, 22)) {
                lore.add("&7" + line);
            }
            lore.add("");
            lore.add(Text.color(viewer, "&7知识点 &8» &f{} &7节", ofStage.size()));
            lore.add(Text.color(viewer, "&7公式 &8» &f{} &7条", formulas));
            lore.add(Text.color(viewer, "&7经典题型 &8» &f{} &7条", problems));
            lore.add("");
            lore.add("&e点击进入");

            put(inv, holder, slots[i],
                    named(new ItemStack(Material.BOOK),
                            color + Text.color(viewer, "{} 数学", stage), lore),
                    () -> openMathList(player, stage, null, 0));
        }

        put(inv, holder, 49, named(new ItemStack(Material.ARROW), "&e返回现实知识",
                List.of("&7回到现实知识首页")), () -> openRealityHome(player));

        player.openInventory(inv);
        click(player);
    }

    /**
     * 数学知识点列表。
     *
     * @param stage 学段
     * @param topic 选中的主题;null 表示全部
     * @param page  页码
     */
    public void openMathList(Player player, String stage, String topic, int page) {
        this.viewer = player;
        List<MathTopic> all = plugin.knowledge().mathByStage(stage);
        List<MathTopic> shown = new ArrayList<>();
        for (MathTopic item : all) {
            if (topic == null || topic.equals(item.topic())) {
                shown.add(item);
            }
        }

        int perPage = 28;
        int maxPage = Math.max(1, (int) Math.ceil(shown.size() / (double) perPage));
        int current = Math.max(0, Math.min(page, maxPage - 1));

        GuideHolder holder = new GuideHolder();
        String title = topic == null
                ? plugin.lang().get(player, "&8{}数学", stage)
                : plugin.lang().get(player, "&8{}数学 &7· &f{}", stage, topic);
        Inventory inv = Bukkit.createInventory(holder, SIZE, Text.component(player, title));
        holder.attach(inv);
        fillBorder(inv);

        int[] content = contentSlots();
        int from = current * perPage;
        for (int i = 0; i < perPage; i++) {
            int index = from + i;
            if (index >= shown.size()) {
                break;
            }
            MathTopic item = shown.get(index);
            inv.setItem(content[i], mathIcon(item));
            holder.action(content[i], () -> openMathDetail(player, item.id(), stage, topic, current));
        }

        if (current > 0) {
            put(inv, holder, 45, named(new ItemStack(Material.SPECTRAL_ARROW), "&e上一页",
                    List.of(Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current, maxPage))),
                    () -> openMathList(player, stage, topic, current - 1));
        }
        put(inv, holder, 48, named(new ItemStack(Material.ARROW), "&e返回",
                List.of("&7回到数学分区")), () -> openMathHome(player));
        put(inv, holder, 49, named(new ItemStack(Material.HOPPER), "&b按主题筛选",
                List.of(Text.color(viewer, "&7当前 &8» &f{}", topic == null ? plugin.lang().get(viewer, "全部主题") : topic),
                        Text.color(viewer, "&7共 &f{} &7节,", all.size()),
                        Text.color(viewer, "&7当前显示 &f{} &7节。", shown.size()),
                        "",
                        "&e点击选择主题")),
                () -> openMathTopicPicker(player, stage, current));
        put(inv, holder, 50, named(new ItemStack(Material.BARRIER), "&c关闭",
                List.of("&7关闭菜单")), player::closeInventory);
        if (current + 1 < maxPage) {
            put(inv, holder, 53, named(new ItemStack(Material.SPECTRAL_ARROW), "&e下一页",
                    List.of(Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current + 2, maxPage))),
                    () -> openMathList(player, stage, topic, current + 1));
        }

        player.openInventory(inv);
        click(player);
    }

    /** 数学主题筛选菜单。 */
    public void openMathTopicPicker(Player player, String stage, int returnPage) {
        this.viewer = player;
        List<MathTopic> all = plugin.knowledge().mathByStage(stage);

        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, "&8选择主题 &7· {}数学", stage));
        holder.attach(inv);
        fillBorder(inv);

        put(inv, holder, 4, named(new ItemStack(Material.NETHER_STAR), "&b全部主题",
                List.of(Text.color(viewer, "&7显示全部 &f{} &7节", all.size()), "", "&e点击查看")),
                () -> openMathList(player, stage, null, 0));

        // 按出现顺序收集主题,保持和课本一致
        List<String> topics = new ArrayList<>();
        for (MathTopic item : all) {
            if (!topics.contains(item.topic())) {
                topics.add(item.topic());
            }
        }

        int[] slots = contentSlots();
        for (int i = 0; i < topics.size() && i < slots.length; i++) {
            String value = topics.get(i);
            long count = all.stream().filter(item -> value.equals(item.topic())).count();
            put(inv, holder, slots[i], named(new ItemStack(Material.BOOK), "&b" + value,
                    List.of(Text.color(viewer, "&7共 &f{} &7节", count), "", "&e点击查看")),
                    () -> openMathList(player, stage, value, 0));
        }

        put(inv, holder, 49, named(new ItemStack(Material.ARROW), "&e返回列表",
                List.of("&7回到知识点列表")),
                () -> openMathList(player, stage, null, returnPage));

        player.openInventory(inv);
        click(player);
    }

    /** 数学知识点详情:公式 + 经典题型。 */
    public void openMathDetail(Player player, String id, String stage, String topic, int returnPage) {
        this.viewer = player;
        MathTopic item = plugin.knowledge().mathById(id);
        if (item == null) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c找不到该知识点。"));
            return;
        }
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE, Text.component(player, "&8{}", item.title()));
        holder.attach(inv);
        fillBorder(inv);

        put(inv, holder, 4, named(new ItemStack(Material.ENCHANTED_BOOK), "&a" + item.title(), List.of(
                "&7" + item.stage() + " &8· &f" + item.topic(),
                "",
                "&7" + item.summary(),
                "",
                Text.color(viewer, "&7公式 &8» &f{} &7条", item.formulaCount()),
                Text.color(viewer, "&7经典题型 &8» &f{} &7条", item.problemCount()))), null);

        // 公式预览
        List<String> formulaLore = new ArrayList<>();
        formulaLore.add(Text.color(viewer, "&7共 {} 条公式:", item.formulaCount()));
        formulaLore.add("");
        int shownFormulas = 0;
        for (String formula : item.formulas()) {
            if (shownFormulas >= 12) {
                formulaLore.add(Text.color(viewer, "&8…还有 {} 条", item.formulaCount() - shownFormulas));
                break;
            }
            for (String line : wrapPlain(formula, 30)) {
                formulaLore.add("&f" + line);
            }
            shownFormulas++;
        }
        formulaLore.add("");
        formulaLore.add("&e点击阅读全部公式");
        put(inv, holder, 20, infoItem(Material.PAPER, "&b公式清单", formulaLore),
                () -> {
                    player.closeInventory();
                    startReadingRaw(player, plugin.lang().get(viewer, "{} · 公式", item.title()),
                            wrapPlainList(item.formulaLines()));
                });

        // 题型预览
        List<String> problemLore = new ArrayList<>();
        problemLore.add(Text.color(viewer, "&7共 {} 类经典题型:", item.problemCount()));
        problemLore.add("");
        int shownProblems = 0;
        for (String problem : item.problems()) {
            if (shownProblems >= 4) {
                problemLore.add(Text.color(viewer, "&8…还有 {} 类", item.problemCount() - shownProblems));
                break;
            }
            for (String line : wrapPlain(problem, 30)) {
                problemLore.add("&7" + line);
            }
            problemLore.add("");
            shownProblems++;
        }
        problemLore.add("&e点击阅读全部题型");
        put(inv, holder, 22, infoItem(Material.WRITABLE_BOOK, "&b经典题型", problemLore),
                () -> {
                    player.closeInventory();
                    startReadingRaw(player, plugin.lang().get(viewer, "{} · 经典题型", item.title()),
                            wrapPlainList(item.problemLines()));
                });

        // 一起读
        put(inv, holder, 24, infoItem(Material.EXPERIENCE_BOTTLE, "&b完整阅读", List.of(
                "&7先公式,后题型,",
                "&7在聊天栏一次读完。",
                "",
                "&e点击开始阅读")),
                () -> {
                    player.closeInventory();
                    List<String> all = new ArrayList<>();
                    all.add(plugin.lang().get(viewer, "【公式】"));
                    all.addAll(item.formulaLines());
                    all.add("");
                    all.add(plugin.lang().get(viewer, "【经典题型】"));
                    all.addAll(item.problemLines());
                    startReadingRaw(player, item.title(), wrapPlainList(all));
                });

        put(inv, holder, 48, named(new ItemStack(Material.ARROW), "&e返回列表",
                List.of("&7回到知识点列表")),
                () -> openMathList(player, stage, topic, returnPage));
        put(inv, holder, 50, named(new ItemStack(Material.BARRIER), "&c关闭",
                List.of("&7关闭菜单")), player::closeInventory);

        player.openInventory(inv);
        click(player);
    }

    // ================================================================== 地理

    /** 地理分区首页:按学段选择。 */
    public void openGeographyHome(Player player) {
        this.viewer = player;
        List<GeographyEntry> all = plugin.knowledge().geographyTopics();
        if (all.isEmpty()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c地理数据未载入。"));
            return;
        }
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("knowledge.geography-title", "&8地理知识")));
        holder.attach(inv);
        fillBorder(inv);

        String[][] stages = {
                {"初中", "&a", "地球与地图、世界地理、中国地理"},
                {"高中", "&e", "自然地理、人文地理、区域发展"}
        };
        int[] slots = {21, 23};
        for (int i = 0; i < stages.length; i++) {
            String stage = stages[i][0];
            String color = stages[i][1];
            String desc = plugin.lang().get(viewer, stages[i][2]);
            List<GeographyEntry> ofStage = plugin.knowledge().geographyByStage(stage);
            int points = 0;
            int formulas = 0;
            for (GeographyEntry entry : ofStage) {
                points += entry.pointCount();
                formulas += entry.formulaCount();
            }

            List<String> lore = new ArrayList<>();
            for (String line : wrapPlain(desc, 22)) {
                lore.add("&7" + line);
            }
            lore.add("");
            lore.add(Text.color(viewer, "&7知识点 &8» &f{} &7节", ofStage.size()));
            lore.add(Text.color(viewer, "&7基础知识 &8» &f{} &7条", points));
            lore.add(Text.color(viewer, "&7公式与规则 &8» &f{} &7条", formulas));
            lore.add("");
            lore.add("&e点击进入");

            put(inv, holder, slots[i],
                    named(new ItemStack(Material.FILLED_MAP),
                            color + Text.color(viewer, "{}地理", stage), lore),
                    () -> openGeographyList(player, stage, null, 0));
        }

        put(inv, holder, 49, named(new ItemStack(Material.ARROW), "&e返回现实知识",
                List.of("&7回到现实知识首页")), () -> openRealityHome(player));

        player.openInventory(inv);
        click(player);
    }

    /** 地理知识点列表。 */
    public void openGeographyList(Player player, String stage, String topic, int page) {
        this.viewer = player;
        List<GeographyEntry> all = plugin.knowledge().geographyByStage(stage);
        List<GeographyEntry> shown = new ArrayList<>();
        for (GeographyEntry entry : all) {
            if (topic == null || topic.equals(entry.topic())) {
                shown.add(entry);
            }
        }

        int perPage = 28;
        int maxPage = Math.max(1, (int) Math.ceil(shown.size() / (double) perPage));
        int current = Math.max(0, Math.min(page, maxPage - 1));

        GuideHolder holder = new GuideHolder();
        String title = topic == null
                ? plugin.lang().get(player, "&8{}地理", stage)
                : plugin.lang().get(player, "&8{}地理 &7· &f{}", stage, topic);
        Inventory inv = Bukkit.createInventory(holder, SIZE, Text.component(player, title));
        holder.attach(inv);
        fillBorder(inv);

        int[] content = contentSlots();
        int from = current * perPage;
        for (int i = 0; i < perPage; i++) {
            int index = from + i;
            if (index >= shown.size()) {
                break;
            }
            GeographyEntry entry = shown.get(index);
            inv.setItem(content[i], geographyIcon(entry));
            holder.action(content[i],
                    () -> openGeographyDetail(player, entry.id(), stage, topic, current));
        }

        if (current > 0) {
            put(inv, holder, 45, named(new ItemStack(Material.SPECTRAL_ARROW), "&e上一页",
                    List.of(Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current, maxPage))),
                    () -> openGeographyList(player, stage, topic, current - 1));
        }
        put(inv, holder, 48, named(new ItemStack(Material.ARROW), "&e返回",
                List.of("&7回到地理分区")), () -> openGeographyHome(player));
        put(inv, holder, 49, named(new ItemStack(Material.HOPPER), "&b按主题筛选",
                List.of(Text.color(viewer, "&7当前 &8» &f{}", topic == null ? plugin.lang().get(viewer, "全部主题") : topic),
                        Text.color(viewer, "&7共 &f{} &7节,", all.size()),
                        Text.color(viewer, "&7当前显示 &f{} &7节。", shown.size()),
                        "",
                        "&e点击选择主题")),
                () -> openGeographyTopicPicker(player, stage, current));
        put(inv, holder, 50, named(new ItemStack(Material.BARRIER), "&c关闭",
                List.of("&7关闭菜单")), player::closeInventory);
        if (current + 1 < maxPage) {
            put(inv, holder, 53, named(new ItemStack(Material.SPECTRAL_ARROW), "&e下一页",
                    List.of(Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current + 2, maxPage))),
                    () -> openGeographyList(player, stage, topic, current + 1));
        }

        player.openInventory(inv);
        click(player);
    }

    /** 地理主题筛选菜单。 */
    public void openGeographyTopicPicker(Player player, String stage, int returnPage) {
        this.viewer = player;
        List<GeographyEntry> all = plugin.knowledge().geographyByStage(stage);

        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, "&8选择主题 &7· {}地理", stage));
        holder.attach(inv);
        fillBorder(inv);

        put(inv, holder, 4, named(new ItemStack(Material.NETHER_STAR), "&b全部主题",
                List.of(Text.color(viewer, "&7显示全部 &f{} &7节", all.size()), "", "&e点击查看")),
                () -> openGeographyList(player, stage, null, 0));

        List<String> topics = new ArrayList<>();
        for (GeographyEntry entry : all) {
            if (!topics.contains(entry.topic())) {
                topics.add(entry.topic());
            }
        }

        int[] slots = contentSlots();
        for (int i = 0; i < topics.size() && i < slots.length; i++) {
            String value = topics.get(i);
            long count = all.stream().filter(entry -> value.equals(entry.topic())).count();
            put(inv, holder, slots[i], named(new ItemStack(Material.MAP), "&b" + value,
                    List.of(Text.color(viewer, "&7共 &f{} &7节", count), "", "&e点击查看")),
                    () -> openGeographyList(player, stage, value, 0));
        }

        put(inv, holder, 49, named(new ItemStack(Material.ARROW), "&e返回列表",
                List.of("&7回到知识点列表")),
                () -> openGeographyList(player, stage, null, returnPage));

        player.openInventory(inv);
        click(player);
    }

    /** 地理知识点详情:基础知识 + 公式。 */
    public void openGeographyDetail(Player player, String id, String stage, String topic, int returnPage) {
        this.viewer = player;
        GeographyEntry entry = plugin.knowledge().geographyById(id);
        if (entry == null) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c找不到该知识点。"));
            return;
        }
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE, Text.component(player, "&8{}", entry.title()));
        holder.attach(inv);
        fillBorder(inv);

        put(inv, holder, 4, named(new ItemStack(Material.FILLED_MAP), "&e" + entry.title(), List.of(
                "&7" + entry.stage() + " &8· &f" + entry.topic(),
                "",
                "&7" + entry.summary(),
                "",
                Text.color(viewer, "&7基础知识 &8» &f{} &7条", entry.pointCount()),
                Text.color(viewer, "&7公式与规则 &8» &f{} &7条", entry.formulaCount()))), null);

        // 知识点预览
        List<String> pointLore = new ArrayList<>();
        pointLore.add(Text.color(viewer, "&7共 {} 条基础知识:", entry.pointCount()));
        pointLore.add("");
        int shownPoints = 0;
        for (String point : entry.points()) {
            if (shownPoints >= 6) {
                pointLore.add(Text.color(viewer, "&8…还有 {} 条", entry.pointCount() - shownPoints));
                break;
            }
            for (String line : wrapPlain(point, 30)) {
                pointLore.add("&7" + line);
            }
            shownPoints++;
        }
        pointLore.add("");
        pointLore.add("&e点击阅读全部基础知识");
        put(inv, holder, 20, infoItem(Material.PAPER, "&b基础知识", pointLore),
                () -> {
                    player.closeInventory();
                    startReadingRaw(player, plugin.lang().get(viewer, "{} · 基础知识", entry.title()),
                            wrapPlainList(entry.pointLines()));
                });

        // 公式预览
        List<String> formulaLore = new ArrayList<>();
        formulaLore.add(Text.color(viewer, "&7共 {} 条:", entry.formulaCount()));
        formulaLore.add("");
        int shownFormulas = 0;
        for (String formula : entry.formulas()) {
            if (shownFormulas >= 8) {
                formulaLore.add(Text.color(viewer, "&8…还有 {} 条", entry.formulaCount() - shownFormulas));
                break;
            }
            for (String line : wrapPlain(formula, 30)) {
                formulaLore.add("&f" + line);
            }
            shownFormulas++;
        }
        formulaLore.add("");
        formulaLore.add("&e点击阅读全部公式");
        put(inv, holder, 22, infoItem(Material.KNOWLEDGE_BOOK, "&b公式与判读规则", formulaLore),
                () -> {
                    player.closeInventory();
                    startReadingRaw(player, plugin.lang().get(viewer, "{} · 公式与规则", entry.title()),
                            wrapPlainList(entry.formulaLines()));
                });

        put(inv, holder, 24, infoItem(Material.EXPERIENCE_BOTTLE, "&b完整阅读", List.of(
                "&7先基础知识,后公式,",
                "&7在聊天栏一次读完。",
                "",
                "&e点击开始阅读")),
                () -> {
                    player.closeInventory();
                    List<String> all = new ArrayList<>();
                    all.add(plugin.lang().get(viewer, "【基础知识】"));
                    all.addAll(entry.pointLines());
                    all.add("");
                    all.add(plugin.lang().get(viewer, "【公式与判读规则】"));
                    all.addAll(entry.formulaLines());
                    startReadingRaw(player, entry.title(), wrapPlainList(all));
                });

        put(inv, holder, 48, named(new ItemStack(Material.ARROW), "&e返回列表",
                List.of("&7回到知识点列表")),
                () -> openGeographyList(player, stage, topic, returnPage));
        put(inv, holder, 50, named(new ItemStack(Material.BARRIER), "&c关闭",
                List.of("&7关闭菜单")), player::closeInventory);

        player.openInventory(inv);
        click(player);
    }

    // ================================================================== Minecraft 攻略

    /** Minecraft 攻略首页:按分类挑选。 */
    public void openMinecraftHome(Player player) {
        this.viewer = player;
        List<GameEntry> all = plugin.knowledge().minecraftTopics();
        if (all.isEmpty()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&cMinecraft 攻略数据未载入。"));
            return;
        }
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("knowledge.minecraft-title", "&8Minecraft 攻略")));
        holder.attach(inv);
        fillBorder(inv);

        List<String> categories = plugin.knowledge().minecraftCategories();
        int[] content = contentSlots();
        for (int i = 0; i < categories.size() && i < content.length; i++) {
            String category = categories.get(i);
            List<GameEntry> ofCategory = plugin.knowledge().minecraftByCategory(category);

            List<String> lore = new ArrayList<>();
            lore.add(Text.color(viewer, "&7共 &f{} &7个专题", ofCategory.size()));
            lore.add("");
            int shown = 0;
            for (GameEntry entry : ofCategory) {
                if (shown >= 5) {
                    lore.add("&8…");
                    break;
                }
                lore.add("&8· &7" + entry.title());
                shown++;
            }
            lore.add("");
            lore.add("&e点击查看该分类");

            put(inv, holder, content[i],
                    named(new ItemStack(minecraftCategoryIcon(category)), "&a" + category, lore),
                    () -> openMinecraftList(player, category, 0));
        }

        put(inv, holder, 4, named(new ItemStack(Material.NETHER_STAR), "&b全部专题", List.of(
                "&7不分分类,按数据顺序显示",
                Text.color(viewer, "&7全部 &f{} &7个专题。", all.size()),
                "",
                "&e点击查看")),
                () -> openMinecraftList(player, null, 0));

        put(inv, holder, 49, named(new ItemStack(Material.ARROW), "&e返回游戏知识",
                List.of("&7回到游戏知识首页")), () -> openGameHome(player));

        player.openInventory(inv);
        click(player);
    }

    /**
     * Minecraft 攻略专题列表。
     *
     * @param category 选中的分类;null 表示全部
     * @param page     页码
     */
    public void openMinecraftList(Player player, String category, int page) {
        this.viewer = player;
        List<GameEntry> shown = plugin.knowledge().minecraftByCategory(category);

        int perPage = 28;
        int maxPage = Math.max(1, (int) Math.ceil(shown.size() / (double) perPage));
        int current = Math.max(0, Math.min(page, maxPage - 1));

        GuideHolder holder = new GuideHolder();
        String title = category == null
                ? plugin.lang().get(player, "&8Minecraft 攻略 &7· &f全部")
                : plugin.lang().get(player, "&8Minecraft 攻略 &7· &f{}", category);
        Inventory inv = Bukkit.createInventory(holder, SIZE, Text.component(player, title));
        holder.attach(inv);
        fillBorder(inv);

        int[] content = contentSlots();
        int from = current * perPage;
        for (int i = 0; i < perPage; i++) {
            int index = from + i;
            if (index >= shown.size()) {
                break;
            }
            GameEntry entry = shown.get(index);
            inv.setItem(content[i], minecraftIcon(entry));
            holder.action(content[i], () -> openMinecraftDetail(player, entry.id(), category, current));
        }

        if (current > 0) {
            put(inv, holder, 45, named(new ItemStack(Material.SPECTRAL_ARROW), "&e上一页",
                    List.of(Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current, maxPage))),
                    () -> openMinecraftList(player, category, current - 1));
        }
        put(inv, holder, 48, named(new ItemStack(Material.ARROW), "&e返回",
                List.of("&7回到分类选择")), () -> openMinecraftHome(player));
        put(inv, holder, 49, named(new ItemStack(Material.HOPPER), "&b按分类筛选",
                List.of(Text.color(viewer, "&7当前 &8» &f{}", category == null ? plugin.lang().get(viewer, "全部") : category),
                        Text.color(viewer, "&7共 &f{} &7个专题。", shown.size()),
                        "",
                        "&e点击选择分类")),
                () -> openMinecraftHome(player));
        put(inv, holder, 50, named(new ItemStack(Material.BARRIER), "&c关闭",
                List.of("&7关闭菜单")), player::closeInventory);
        if (current + 1 < maxPage) {
            put(inv, holder, 53, named(new ItemStack(Material.SPECTRAL_ARROW), "&e下一页",
                    List.of(Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current + 2, maxPage))),
                    () -> openMinecraftList(player, category, current + 1));
        }

        player.openInventory(inv);
        click(player);
    }

    /** Minecraft 攻略专题详情。 */
    public void openMinecraftDetail(Player player, String id, String category, int returnPage) {
        this.viewer = player;
        GameEntry entry = plugin.knowledge().minecraftById(id);
        if (entry == null) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c找不到该专题。"));
            return;
        }
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE, Text.component(player, "&8{}", entry.title()));
        holder.attach(inv);
        fillBorder(inv);

        put(inv, holder, 4, named(new ItemStack(minecraftCategoryIcon(entry.category())),
                "&a" + entry.title(), List.of(
                Text.color(viewer, "&7分类 &8» &f{}", entry.category()),
                "",
                "&7" + entry.summary(),
                "",
                Text.color(viewer, "&7要点 &8» &f{} &7条", entry.factCount()),
                Text.color(viewer, "&8正文 {} 字 · 约 {} 分钟", entry.bodyLength(), entry.readingMinutes()))), null);

        // 要点清单预览
        List<String> factLore = new ArrayList<>();
        factLore.add(Text.color(viewer, "&7共 {} 条要点:", entry.factCount()));
        factLore.add("");
        int shownFacts = 0;
        for (String fact : entry.facts()) {
            if (shownFacts >= 8) {
                factLore.add(Text.color(viewer, "&8…还有 {} 条", entry.factCount() - shownFacts));
                break;
            }
            for (String line : wrapPlain(fact, 30)) {
                factLore.add("&f" + line);
            }
            shownFacts++;
        }
        factLore.add("");
        factLore.add("&e点击阅读全部要点");
        put(inv, holder, 20, infoItem(Material.PAPER, "&b要点清单", factLore),
                () -> {
                    player.closeInventory();
                    startReadingRaw(player, plugin.lang().get(viewer, "{} · 要点", entry.title()),
                            wrapPlainList(entry.factLines()));
                });

        // 正文预览
        List<String> bodyLore = new ArrayList<>();
        List<String> paragraphs = entry.bodyParagraphs();
        bodyLore.add(Text.color(viewer, "&7共 {} 段正文:", paragraphs.size()));
        bodyLore.add("");
        int shownParagraphs = 0;
        for (String paragraph : paragraphs) {
            if (shownParagraphs >= 3) {
                bodyLore.add("&8…");
                break;
            }
            String head = paragraph.length() > 30 ? paragraph.substring(0, 30) + "…" : paragraph;
            for (String line : wrapPlain(head, 30)) {
                bodyLore.add("&7" + line);
            }
            bodyLore.add("");
            shownParagraphs++;
        }
        bodyLore.add("&e点击阅读完整讲解");
        put(inv, holder, 22, infoItem(Material.WRITTEN_BOOK, "&b详细讲解", bodyLore),
                () -> {
                    player.closeInventory();
                    startReading(player, entry.title(), paragraphs);
                });

        put(inv, holder, 24, infoItem(Material.EXPERIENCE_BOTTLE, "&b完整阅读", List.of(
                "&7先要点,后正文,",
                "&7在聊天栏一次读完。",
                "",
                "&e点击开始阅读")),
                () -> {
                    player.closeInventory();
                    List<String> all = new ArrayList<>();
                    all.add(plugin.lang().get(viewer, "【要点清单】"));
                    all.addAll(entry.factLines());
                    all.add("");
                    all.add(plugin.lang().get(viewer, "【详细讲解】"));
                    all.addAll(entry.bodyParagraphs());
                    startReadingRaw(player, entry.title(), wrapPlainList(all));
                });

        put(inv, holder, 48, named(new ItemStack(Material.ARROW), "&e返回列表",
                List.of("&7回到专题列表")),
                () -> openMinecraftList(player, category, returnPage));
        put(inv, holder, 50, named(new ItemStack(Material.BARRIER), "&c关闭",
                List.of("&7关闭菜单")), player::closeInventory);

        player.openInventory(inv);
        click(player);
    }

    /** 按分类挑一个 Minecraft 攻略图标。 */
    private static Material minecraftCategoryIcon(String category) {
        if (category == null) {
            return Material.BOOK;
        }
        return switch (category) {
            case "基础" -> Material.CRAFTING_TABLE;
            case "生存" -> Material.BREAD;
            case "农业" -> Material.WHEAT;
            case "矿物冶炼" -> Material.IRON_PICKAXE;
            case "装备" -> Material.DIAMOND_CHESTPLATE;
            case "建筑" -> Material.BRICKS;
            case "红石" -> Material.REDSTONE;
            case "附魔酿造" -> Material.ENCHANTING_TABLE;
            case "下界" -> Material.BLAZE_POWDER;
            case "末地" -> Material.ENDER_EYE;
            case "生物" -> Material.SPIDER_EYE;
            case "战斗" -> Material.IRON_SWORD;
            case "村民交易" -> Material.EMERALD;
            case "指令" -> Material.COMMAND_BLOCK;
            case "世界探索" -> Material.COMPASS;
            default -> Material.BOOK;
        };
    }

    /** Minecraft 攻略条目图标。 */
    private ItemStack minecraftIcon(GameEntry entry) {
        List<String> lore = new ArrayList<>();
        lore.add("&7" + entry.category());
        lore.add("");
        for (String line : wrapPlain(entry.summary(), 26)) {
            lore.add("&7" + line);
        }
        lore.add("");
        lore.add(Text.color(viewer, "&7要点 &8» &f{} &7条", entry.factCount()));
        lore.add(Text.color(viewer, "&8正文 {} 字 · 约 {} 分钟", entry.bodyLength(), entry.readingMinutes()));
        lore.add("");
        lore.add("&e点击查看详情");
        return named(new ItemStack(minecraftCategoryIcon(entry.category())),
                "&a" + entry.title(), lore);
    }

    // ================================================================== 蔚蓝档案

    /** 蔚蓝档案资料首页:按板块挑选。 */
    public void openBaHome(Player player) {
        this.viewer = player;
        List<GameEntry> all = plugin.knowledge().baEntries();
        if (all.isEmpty()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c蔚蓝档案资料未载入。"));
            return;
        }
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("knowledge.bluearchive-title", "&8蔚蓝档案 资料")));
        holder.attach(inv);
        fillBorder(inv);

        List<String> categories = orderedBaCategories();
        int[] content = contentSlots();
        for (int i = 0; i < categories.size() && i < content.length; i++) {
            String category = categories.get(i);
            List<GameEntry> ofCategory = plugin.knowledge().baByCategory(category);

            List<String> lore = new ArrayList<>();
            lore.add(Text.color(viewer, "&7共 &f{} &7条资料", ofCategory.size()));
            lore.add("");
            int shown = 0;
            for (GameEntry entry : ofCategory) {
                if (shown >= 5) {
                    lore.add("&8…");
                    break;
                }
                lore.add("&8· &7" + entry.title());
                shown++;
            }
            lore.add("");
            lore.add("&e点击查看该板块");

            put(inv, holder, content[i],
                    named(new ItemStack(baCategoryIcon(category)), "&d" + category, lore),
                    () -> openBaList(player, category, 0));
        }

        put(inv, holder, 4, named(new ItemStack(Material.NETHER_STAR), "&b全部资料", List.of(
                "&7不分板块,显示全部",
                Text.color(viewer, "&f{} &7条资料。", all.size()),
                "",
                "&e点击查看")),
                () -> openBaList(player, null, 0));

        put(inv, holder, 49, named(new ItemStack(Material.ARROW), "&e返回游戏知识",
                List.of("&7回到游戏知识首页")), () -> openGameHome(player));

        player.openInventory(inv);
        click(player);
    }

    /**
     * 蔚蓝档案资料列表。
     *
     * @param category 选中的板块;null 表示全部
     * @param page     页码
     */
    public void openBaList(Player player, String category, int page) {
        this.viewer = player;
        List<GameEntry> shown = plugin.knowledge().baByCategory(category);

        int perPage = 28;
        int maxPage = Math.max(1, (int) Math.ceil(shown.size() / (double) perPage));
        int current = Math.max(0, Math.min(page, maxPage - 1));

        GuideHolder holder = new GuideHolder();
        String title = category == null
                ? plugin.lang().get(player, "&8蔚蓝档案 &7· &f全部")
                : plugin.lang().get(player, "&8蔚蓝档案 &7· &f{}", category);
        Inventory inv = Bukkit.createInventory(holder, SIZE, Text.component(player, title));
        holder.attach(inv);
        fillBorder(inv);

        int[] content = contentSlots();
        int from = current * perPage;
        for (int i = 0; i < perPage; i++) {
            int index = from + i;
            if (index >= shown.size()) {
                break;
            }
            GameEntry entry = shown.get(index);
            inv.setItem(content[i], baIcon(entry));
            holder.action(content[i], () -> openBaDetail(player, entry.id(), category, current));
        }

        if (current > 0) {
            put(inv, holder, 45, named(new ItemStack(Material.SPECTRAL_ARROW), "&e上一页",
                    List.of(Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current, maxPage))),
                    () -> openBaList(player, category, current - 1));
        }
        put(inv, holder, 48, named(new ItemStack(Material.ARROW), "&e返回",
                List.of("&7回到板块选择")), () -> openBaHome(player));
        put(inv, holder, 49, named(new ItemStack(Material.HOPPER), "&b按板块筛选",
                List.of(Text.color(viewer, "&7当前 &8» &f{}", category == null ? plugin.lang().get(viewer, "全部") : category),
                        Text.color(viewer, "&7共 &f{} &7条资料。", shown.size()),
                        "",
                        "&e点击选择板块")),
                () -> openBaHome(player));
        put(inv, holder, 50, named(new ItemStack(Material.BARRIER), "&c关闭",
                List.of("&7关闭菜单")), player::closeInventory);
        if (current + 1 < maxPage) {
            put(inv, holder, 53, named(new ItemStack(Material.SPECTRAL_ARROW), "&e下一页",
                    List.of(Text.color(viewer, "&7第 &f{} &7/ &f{} &7页", current + 2, maxPage))),
                    () -> openBaList(player, category, current + 1));
        }

        player.openInventory(inv);
        click(player);
    }

    /** 蔚蓝档案资料详情。 */
    public void openBaDetail(Player player, String id, String category, int returnPage) {
        this.viewer = player;
        GameEntry entry = plugin.knowledge().baById(id);
        if (entry == null) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c找不到该条目。"));
            return;
        }
        GuideHolder holder = new GuideHolder();
        Inventory inv = Bukkit.createInventory(holder, SIZE, Text.component(player, "&8{}", entry.title()));
        holder.attach(inv);
        fillBorder(inv);

        List<String> headLore = new ArrayList<>();
        if (!entry.subtitle().isBlank()) {
            headLore.add("&7" + entry.subtitle());
        }
        headLore.add(Text.color(viewer, "&7板块 &8» &f{}", entry.category()));
        headLore.add("");
        for (String line : wrapPlain(entry.summary(), 30)) {
            headLore.add("&7" + line);
        }
        headLore.add("");
        headLore.add(Text.color(viewer, "&7资料 &8» &f{} &7条", entry.factCount()));
        headLore.add(Text.color(viewer, "&8正文 {} 字 · 约 {} 分钟", entry.bodyLength(), entry.readingMinutes()));
        put(inv, holder, 4, named(new ItemStack(baCategoryIcon(entry.category())),
                "&d" + entry.title(), headLore), null);

        // 资料要点
        List<String> factLore = new ArrayList<>();
        factLore.add(Text.color(viewer, "&7共 {} 条资料:", entry.factCount()));
        factLore.add("");
        int shownFacts = 0;
        for (String fact : entry.facts()) {
            if (shownFacts >= 8) {
                factLore.add(Text.color(viewer, "&8…还有 {} 条", entry.factCount() - shownFacts));
                break;
            }
            for (String line : wrapPlain(fact, 30)) {
                factLore.add("&f" + line);
            }
            shownFacts++;
        }
        factLore.add("");
        factLore.add("&e点击阅读全部资料");
        put(inv, holder, 20, infoItem(Material.PAPER, "&b资料要点", factLore),
                () -> {
                    player.closeInventory();
                    startReadingRaw(player, plugin.lang().get(viewer, "{} · 资料", entry.title()),
                            wrapPlainList(entry.factLines()));
                });

        // 详细正文
        List<String> bodyLore = new ArrayList<>();
        List<String> paragraphs = entry.bodyParagraphs();
        bodyLore.add(Text.color(viewer, "&7共 {} 段正文:", paragraphs.size()));
        bodyLore.add("");
        int shownParagraphs = 0;
        for (String paragraph : paragraphs) {
            if (shownParagraphs >= 3) {
                bodyLore.add("&8…");
                break;
            }
            String head = paragraph.length() > 30 ? paragraph.substring(0, 30) + "…" : paragraph;
            for (String line : wrapPlain(head, 30)) {
                bodyLore.add("&7" + line);
            }
            bodyLore.add("");
            shownParagraphs++;
        }
        bodyLore.add("&e点击阅读完整内容");
        put(inv, holder, 22, infoItem(Material.WRITTEN_BOOK, "&b详细内容", bodyLore),
                () -> {
                    player.closeInventory();
                    startReading(player, entry.title(), paragraphs);
                });

        put(inv, holder, 24, infoItem(Material.EXPERIENCE_BOTTLE, "&b完整阅读", List.of(
                "&7先资料要点,后正文,",
                "&7在聊天栏一次读完。",
                "",
                "&e点击开始阅读")),
                () -> {
                    player.closeInventory();
                    List<String> all = new ArrayList<>();
                    all.add(plugin.lang().get(viewer, "【资料要点】"));
                    all.addAll(entry.factLines());
                    all.add("");
                    all.add(plugin.lang().get(viewer, "【详细内容】"));
                    all.addAll(entry.bodyParagraphs());
                    startReadingRaw(player, entry.title(), wrapPlainList(all));
                });

        put(inv, holder, 48, named(new ItemStack(Material.ARROW), "&e返回列表",
                List.of("&7回到资料列表")),
                () -> openBaList(player, category, returnPage));
        put(inv, holder, 50, named(new ItemStack(Material.BARRIER), "&c关闭",
                List.of("&7关闭菜单")), player::closeInventory);

        player.openInventory(inv);
        click(player);
    }

    /** 蔚蓝档案板块排序:先固定的几个,再把数据里多出来的接在后面。 */
    private List<String> orderedBaCategories() {
        List<String> out = new ArrayList<>();
        for (String preferred : BA_CATEGORY_ORDER) {
            if (!plugin.knowledge().baByCategory(preferred).isEmpty()) {
                out.add(preferred);
            }
        }
        for (String category : plugin.knowledge().baCategories()) {
            if (!out.contains(category)) {
                out.add(category);
            }
        }
        return out;
    }

    /** 按板块挑一个蔚蓝档案图标。 */
    private static Material baCategoryIcon(String category) {
        if (category == null) {
            return Material.BOOK;
        }
        return switch (category) {
            case "世界观" -> Material.KNOWLEDGE_BOOK;
            case "术语" -> Material.NAME_TAG;
            case "组织" -> Material.SHIELD;
            case "学院" -> Material.BELL;
            case "主线剧情" -> Material.WRITTEN_BOOK;
            case "活动剧情" -> Material.BOOK;
            case "角色" -> Material.PLAYER_HEAD;
            default -> Material.BOOK;
        };
    }

    /** 蔚蓝档案条目图标。 */
    private ItemStack baIcon(GameEntry entry) {
        List<String> lore = new ArrayList<>();
        if (!entry.subtitle().isBlank()) {
            lore.add("&7" + entry.subtitle());
        }
        lore.add("&7" + entry.category());
        lore.add("");
        for (String line : wrapPlain(entry.summary(), 26)) {
            lore.add("&7" + line);
        }
        lore.add("");
        lore.add(Text.color(viewer, "&7资料 &8» &f{} &7条", entry.factCount()));
        lore.add(Text.color(viewer, "&8正文 {} 字 · 约 {} 分钟", entry.bodyLength(), entry.readingMinutes()));
        lore.add("");
        lore.add("&e点击查看详情");
        return named(new ItemStack(baCategoryIcon(entry.category())),
                "&d" + entry.title(), lore);
    }

    /** 蔚蓝档案板块固定排序。 */
    private static final List<String> BA_CATEGORY_ORDER = List.of(
            "世界观", "术语", "组织", "学院", "主线剧情", "活动剧情", "角色");

    // ================================================================== 组件

    /** 按配置宽度折行并开始分页阅读。 */
    private void startReading(Player player, String title, List<String> paragraphs) {
        int width = plugin.setting("knowledge.wrap-width", 42);
        plugin.pager().start(player, title, ChatPager.wrap(paragraphs, Math.max(20, width)));
    }

    /**
     * 已经手工折过行的内容,直接分页显示,不再二次折行。
     *
     * <p>公式和题型都是短行,如果交给自动折行,相邻的短行会被合并成一行,
     * 序号和排版就乱了,所以这里原样送进分页器。</p>
     */
    private void startReadingRaw(Player player, String title, List<String> lines) {
        plugin.pager().start(player, title, lines);
    }

    /**
     * 把每条内容按固定宽度折行,并补上颜色代码。
     *
     * <p>空字符串保留为空行,用于分隔公式与题型两段。</p>
     */
    private static List<String> wrapPlainList(List<String> lines) {
        List<String> out = new ArrayList<>();
        for (String line : lines) {
            if (line == null || line.isEmpty()) {
                out.add("");
                continue;
            }
            for (String piece : wrapPlain(line, 38)) {
                out.add("&f" + piece);
            }
        }
        return out;
    }

    /** 数学知识点图标。 */
    private ItemStack mathIcon(MathTopic item) {
        List<String> lore = new ArrayList<>();
        lore.add("&7" + item.stage() + " &8· &f" + item.topic());
        lore.add("");
        for (String line : wrapPlain(item.summary(), 26)) {
            lore.add("&7" + line);
        }
        lore.add("");
        lore.add(Text.color(viewer, "&7公式 &8» &f{} &7条", item.formulaCount()));
        lore.add(Text.color(viewer, "&7经典题型 &8» &f{} &7条", item.problemCount()));
        lore.add("");
        lore.add("&e点击查看公式与题型");
        return named(new ItemStack(Material.BOOK), "&a" + item.title(), lore);
    }

    /** 地理知识点图标。 */
    private ItemStack geographyIcon(GeographyEntry entry) {
        List<String> lore = new ArrayList<>();
        lore.add("&7" + entry.stage() + " &8· &f" + entry.topic());
        lore.add("");
        for (String line : wrapPlain(entry.summary(), 26)) {
            lore.add("&7" + line);
        }
        lore.add("");
        lore.add(Text.color(viewer, "&7基础知识 &8» &f{} &7条", entry.pointCount()));
        lore.add(Text.color(viewer, "&7公式与规则 &8» &f{} &7条", entry.formulaCount()));
        lore.add("");
        lore.add("&e点击查看详情");
        return named(new ItemStack(Material.PAPER), "&e" + entry.title(), lore);
    }

    /** 元素在周期表里的格子图标。 */
    private ItemStack elementIcon(Element element) {
        String color = element.color();
        List<String> lore = new ArrayList<>();
        lore.add("&7" + element.nameEn());
        lore.add("");
        lore.add(Text.color(viewer, "&7原子序数 &8» &f{}", element.number()));
        lore.add(Text.color(viewer, "&7相对原子质量 &8» &f{}", element.mass()));
        lore.add(Text.color(viewer, "&7分类 &8» {}", color + element.category()));
        lore.add(Text.color(viewer, "&7周期 &8» &f{} &7族 &8» &f{}", element.period(), groupText(element)));
        lore.add("");
        lore.add("&e点击查看详情与故事");

        // 用元素符号的谐音/特征挑个图标材质,让周期表看着不那么单调
        return named(new ItemStack(iconFor(element)), color + element.symbol() + " &f" + element.nameZh(), lore);
    }

    /** 元素详情页顶部的大图标。 */
    private ItemStack elementDetailIcon(Element element) {
        String color = element.color();
        List<String> lore = new ArrayList<>();
        lore.add("&7" + element.nameEn());
        lore.add("");
        lore.add(Text.color(viewer, "&7原子序数 &8» &f{}", element.number()));
        lore.add(Text.color(viewer, "&7元素符号 &8» {}", color + element.symbol()));
        lore.add(Text.color(viewer, "&7分类 &8» {}", color + element.category()));
        lore.add(Text.color(viewer, "&7周期 &8» &f{} &7族 &8» &f{}", element.period(), groupText(element)));
        lore.add(Text.color(viewer, "&7相对原子质量 &8» &f{}", element.mass()));
        lore.add("");
        lore.add(Text.color(viewer, "&7电子排布 &8» &f{}", element.config()));
        lore.add(Text.color(viewer, "&7电负性 &8» &f{}", element.electronegativity()));
        lore.add("");
        lore.add(Text.color(viewer, "&7熔点 &8» &f{}", element.melting()));
        lore.add(Text.color(viewer, "&7沸点 &8» &f{}", element.boiling()));
        lore.add(Text.color(viewer, "&7密度 &8» &f{}", element.density()));
        lore.add("");
        lore.add(Text.color(viewer, "&7发现于 &8» &f{}", element.discoveredYear()));
        lore.add(Text.color(viewer, "&7发现者 &8» &f{}", element.discoverer()));
        return named(new ItemStack(iconFor(element)), color + element.symbol() + " &f" + element.nameZh(), lore);
    }

    /** 按元素分类挑一个视觉上说得过去的图标。 */
    private Material iconFor(Element element) {
        String category = element.category() == null ? "" : element.category();
        return switch (category) {
            case "稀有气体" -> Material.GLASS_BOTTLE;
            case "卤素" -> Material.BREWING_STAND;
            case "碱金属" -> Material.BLAZE_ROD;
            case "碱土金属" -> Material.BONE_MEAL;
            case "过渡金属" -> Material.IRON_INGOT;
            case "后过渡金属" -> Material.COPPER_INGOT;
            case "类金属" -> Material.FLINT;
            case "镧系" -> Material.AMETHYST_SHARD;
            case "锕系" -> Material.GLOWSTONE_DUST;
            default -> Material.SUGAR;
        };
    }

    /** 族号文本,镧系锕系特殊说明。 */
    private String groupText(Element element) {
        if (PeriodicLayout.isLanthanide(element.number())) {
            return plugin.lang().get(viewer, "镧系");
        }
        if (PeriodicLayout.isActinide(element.number())) {
            return plugin.lang().get(viewer, "锕系");
        }
        return plugin.lang().get(viewer, "第 {} 族", element.group());
    }

    /** 故事前几句,用于详情页预览。 */
    private static List<String> preview(Element element) {
        List<String> paragraphs = element.storyParagraphs();
        if (paragraphs.isEmpty()) {
            return List.of("暂无故事内容");
        }
        String first = paragraphs.get(0);
        List<String> out = new ArrayList<>();
        int width = 26;
        for (int i = 0; i < first.length() && out.size() < 3; i += width) {
            out.add(first.substring(i, Math.min(i + width, first.length())));
        }
        return out;
    }

    /** 历史条目图标。 */
    private ItemStack historyIcon(HistoryEntry entry) {
        List<String> lore = new ArrayList<>();
        lore.add("&7" + entry.era() + " &8· &f" + entry.years());
        lore.add("");
        // summary 按宽度折行
        for (String line : wrapPlain(entry.summary(), 26)) {
            lore.add("&7" + line);
        }
        lore.add("");
        lore.add(Text.color(viewer, "&8正文 {} 字 · 约 {} 分钟", entry.body().length(), entry.readingMinutes()));
        lore.add("");
        lore.add("&e点击查看详情");
        return named(new ItemStack(Material.PAPER), "&b" + entry.title(), lore);
    }

    /** 详情页的段落索引说明。 */
    private List<String> buildParagraphLore(HistoryEntry entry) {
        List<String> lore = new ArrayList<>();
        lore.add(Text.color(viewer, "&7共 {} 个段落:", entry.bodyParagraphs().size()));
        lore.add("");
        int index = 1;
        for (String paragraph : entry.bodyParagraphs()) {
            String head = paragraph.length() > 18 ? paragraph.substring(0, 18) + "…" : paragraph;
            lore.add("&8" + index + ". &7" + head);
            index++;
            if (index > 6) {
                lore.add("&8…");
                break;
            }
        }
        return lore;
    }

    /** 分类图例。 */
    private ItemStack legendItem() {
        return named(new ItemStack(Material.KNOWLEDGE_BOOK), "&b颜色图例", List.of(
                "&c碱金属 &7· &6碱土金属 &7· &e过渡金属",
                "&a后过渡金属 &7· &2类金属 &7· &b非金属",
                "&d卤素 &7· &9稀有气体",
                "&5镧系 &7· &4锕系",
                "",
                "&7元素符号的颜色对应它的分类。"));
    }

    private ItemStack navItem(String name, String target) {
        return named(new ItemStack(Material.SPECTRAL_ARROW), name,
                List.of(Text.color(viewer, "&7前往 &f{}", target), "", "&e点击切换"));
    }

    private ItemStack infoItem(Material material, String name, List<String> lore) {
        return named(new ItemStack(material), name, lore);
    }

    private ItemStack disabled(Material material, String name, String reason) {
        return named(new ItemStack(material), name, List.of(reason));
    }

    // ---------------------------------------------------------------- 公共

    /** 内容槽位(避开边框与底栏)。 */
    private static int[] contentSlots() {
        return new int[]{
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34,
                37, 38, 39, 40, 41, 42, 43
        };
    }

    private void fillBorder(Inventory inv) {
        ItemStack border = named(new ItemStack(Material.matchMaterial(
                plugin.setting("gui.icons.filler", "GRAY_STAINED_GLASS_PANE"))), "&r", List.of());
        for (int slot : BORDER) {
            inv.setItem(slot, border);
        }
        // 知识库正文约 27 万字,没有翻译计划。英文模式下在这里明说一句,
        // 免得玩家以为条目名和正文是显示成了中文的 bug。
        // 用左上角槽位 0:23 个知识页里没有任何一页占用它。
        if (com.minecraftwork.guide.util.Lang.EN.equals(plugin.lang().languageOf(viewer))) {
            inv.setItem(0, named(new ItemStack(Material.WRITABLE_BOOK), "&eKnowledge is in Chinese", List.of(
                    "&7The knowledge entries are written in Chinese,",
                    "&7so their titles and body text stay Chinese",
                    "&7even in English mode (about 270,000 characters).",
                    "",
                    "&7Menus, labels and buttons still follow",
                    "&7your own language.")));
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
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.5F, 1.6F);
        }
    }

    /** 按宽度折行(纯文本,不带颜色)。 */
    private static List<String> wrapPlain(String text, int width) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return out;
        }
        for (int i = 0; i < text.length(); i += width) {
            out.add(text.substring(i, Math.min(i + width, text.length())));
        }
        return out;
    }

    /** 中国历史时代分组。 */
    private static final List<String> CHINA_ERAS = List.of(
            "先秦", "秦汉", "魏晋南北朝", "隋唐", "宋辽夏金元", "明清", "近现代");

    /** 世界历史时代分组。 */
    private static final List<String> WORLD_ERAS = List.of(
            "古代文明", "古典时代", "中世纪", "文艺复兴与大航海",
            "近代革命", "工业时代", "世界大战", "当代世界");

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
