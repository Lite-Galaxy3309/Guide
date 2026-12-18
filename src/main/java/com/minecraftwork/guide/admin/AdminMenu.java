package com.minecraftwork.guide.admin;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.gui.GuideHolder;
import com.minecraftwork.guide.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.Configuration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 管理员区域:Guide 各项机制的实时编辑器。
 *
 * <p>这里不是几个写死的开关,而是一张<b>配置项清单</b>:每一项都对应
 * {@code config.yml} 里的一个真实键,改了立刻写盘并重载。</p>
 *
 * <p><b>操作</b>:</p>
 * <ul>
 *   <li>左键 —— 开关取反 / 数值 +1 档</li>
 *   <li>右键 —— 数值 -1 档(开关同样取反)</li>
 *   <li>Shift + 左键 —— 恢复内置默认值</li>
 * </ul>
 *
 * <p>只有 {@code guide.admin}(默认 OP)能进;普通玩家点入口只会看到「您无相关权限」。</p>
 */
public final class AdminMenu {

    private static final int SIZE = 54;

    /** 内容槽位,每页 28 项。 */
    private static final int[] CONTENT = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private static final int SLOT_BACK = 45;
    private static final int SLOT_RELOAD = 47;
    private static final int SLOT_PREV = 48;
    private static final int SLOT_INFO = 49;
    private static final int SLOT_NEXT = 50;
    private static final int SLOT_CLOSE = 53;

    private static final int[] BORDER = {
            0, 1, 2, 3, 4, 5, 6, 7, 8,
            9, 17, 18, 26, 27, 35, 36, 44,
            46, 51, 52
    };

    /** 配置项类型。 */
    private enum Kind { BOOL, INT, DOUBLE }

    /**
     * 配置项来自哪个插件。
     *
     * <p>{@code null} = Guide 自己的 {@code config.yml};
     * {@link #SKYLANDS} = SkyLands 插件的 {@code config.yml}。</p>
     *
     * <p>外部配置走 Bukkit 公开的 {@link JavaPlugin#getConfig()} / {@code saveConfig()},
     * 所以 Guide 不需要在编译期依赖 SkyLands,也没装时只是这一组显示为不可用。</p>
     */
    private static final String SKYLANDS = "skylands";

    /**
     * 一个可编辑的配置项。
     *
     * @param source 所属插件配置,null = Guide 自己
     * @param path   config.yml 里的完整键路径
     * @param kind   类型
     * @param icon   图标
     * @param label  名称(中文,走词典)
     * @param min    数值下限
     * @param max    数值上限
     * @param step   每次点击的步长
     * @param def    内置默认值(Shift+左键复位用)
     */
    private record Setting(String source, String path, Kind kind, Material icon, String label,
                           double min, double max, double step, double def) {
    }

    /** 全部可调项。顺序就是界面顺序。 */
    private static final List<Setting> SETTINGS = build();

    private static List<Setting> build() {
        List<Setting> list = new ArrayList<>();

        // ---------------- 铃铛与基础设置
        list.add(bool("settings.auto-give-on-join", Material.BELL, "首次进服自动发铃铛", true));
        list.add(intOf("settings.auto-give-delay-ticks", Material.CLOCK, "自动发铃铛延迟(tick)", 0, 200, 20, 20));
        list.add(bool("settings.keep-on-death", Material.TOTEM_OF_UNDYING, "死亡后保留铃铛", true));
        list.add(bool("settings.protect-from-containers", Material.CHEST, "铃铛禁止放进容器", true));
        list.add(bool("settings.play-sounds", Material.NOTE_BLOCK, "界面音效", true));
        list.add(bool("settings.allow-others-bell", Material.PLAYER_HEAD, "允许给别人发铃铛", false));
        list.add(bool("settings.announce-coords", Material.COMPASS, "广播坐标查询", false));

        // ---------------- 界面
        list.add(bool("gui.enabled", Material.CHEST, "便民菜单可用", true));
        list.add(bool("gui.play-sounds", Material.JUKEBOX, "菜单音效", true));
        list.add(bool("gui.require-op-for-serverinfo", Material.KNOWLEDGE_BOOK, "ServerInfo 仅管理员", true));

        // ---------------- 便携道具
        list.add(bool("portable.enabled", Material.SHULKER_BOX, "便携道具总开关", true));
        list.add(bool("portable.recipes-enabled", Material.CRAFTING_TABLE, "便携道具配方", true));
        list.add(bool("portable.backpack-name-required", Material.NAME_TAG, "背包首次必须命名", true));
        list.add(intOf("portable.backpack-name-max-length", Material.NAME_TAG, "背包名字长度上限", 4, 64, 4, 24));

        // ---------------- 配方解锁
        list.add(bool("recipe-unlock.enabled", Material.EXPERIENCE_BOTTLE, "配方解锁门槛", true));
        list.add(intOf("recipe-unlock.cost-levels", Material.EXPERIENCE_BOTTLE, "解锁花费等级", 0, 100, 5, 30));
        list.add(bool("recipe-unlock.sounds.enabled", Material.NOTE_BLOCK, "解锁音效", true));

        // ---------------- 商店:权限与开放
        list.add(intOf("shop.license.levels", Material.NAME_TAG, "商店权限价格(级)", 0, 1000, 10, 150));
        list.add(doubleOf("shop.daily.open-chance", Material.CLOCK, "每日开门概率", 0.0D, 1.0D, 0.05D, 0.15D));
        list.add(intOf("shop.daily.daily-limit-min", Material.CLOCK, "每日限购下限", 0, 100, 1, 5));
        list.add(intOf("shop.daily.daily-limit-max", Material.CLOCK, "每日限购上限", 0, 100, 1, 10));
        list.add(intOf("shop.daily.unlock-cost", Material.EMERALD, "解锁当天基础价(点)", 0, 1000000, 1000, 10000));
        list.add(doubleOf("shop.daily.unlock-cost-multiplier", Material.EMERALD, "解锁费用每日倍率", 1.0D, 2.0D, 0.05D, 1.15D));
        list.add(intOf("shop.daily.unlock-cost-max", Material.EMERALD, "解锁费用上限(点)", 0, 10000000, 10000, 200000));

        // ---------------- 商店:价格
        list.add(doubleOf("shop.increase-percent", Material.GOLD_INGOT, "单件每次涨价百分比", 0.0D, 100.0D, 1.0D, 10.0D));
        list.add(doubleOf("shop.max-multiplier", Material.GOLD_INGOT, "单件涨价倍数上限", 1.0D, 10.0D, 0.5D, 3.0D));
        list.add(intOf("shop.reset-hours", Material.CLOCK, "价格重置间隔(小时)", 1, 168, 1, 24));
        list.add(intOf("shop.inflation.purchases-per-step", Material.HOPPER, "通胀触发兑换次数", 1, 1000, 10, 50));
        list.add(doubleOf("shop.inflation.per-purchase-percent", Material.HOPPER, "通胀每档百分比", 0.0D, 10.0D, 0.5D, 1.0D));
        list.add(doubleOf("shop.inflation.max-percent", Material.HOPPER, "通胀封顶百分比", 0.0D, 100.0D, 5.0D, 30.0D));
        list.add(bool("shop.admin-creative-free", Material.DIAMOND, "管理员创造免费", true));
        list.add(bool("shop.admin-survival-half", Material.DIAMOND, "管理员生存半价", true));

        // ---------------- 商店:每日任务
        list.add(bool("shop.quests.enabled", Material.WRITABLE_BOOK, "商店每日任务", true));
        list.add(bool("shop.quests.require-all", Material.WRITABLE_BOOK, "必须完成全部任务", true));
        list.add(intOf("shop.quests.mine-blocks-min", Material.IRON_PICKAXE, "挖掘任务下限", 0, 5000, 32, 128));
        list.add(intOf("shop.quests.mine-blocks-max", Material.IRON_PICKAXE, "挖掘任务上限", 0, 10000, 32, 512));
        list.add(intOf("shop.quests.travel-blocks-min", Material.LEATHER_BOOTS, "行进任务下限", 0, 20000, 200, 800));
        list.add(intOf("shop.quests.travel-blocks-max", Material.LEATHER_BOOTS, "行进任务上限", 0, 50000, 200, 4000));
        list.add(intOf("shop.quests.kill-mobs-min", Material.IRON_SWORD, "击杀任务下限", 0, 200, 5, 15));
        list.add(intOf("shop.quests.kill-mobs-max", Material.IRON_SWORD, "击杀任务上限", 0, 1000, 5, 60));
        list.add(doubleOf("shop.quests.discount-per-quest", Material.EMERALD, "每项任务折扣百分比", 0.0D, 100.0D, 5.0D, 10.0D));
        list.add(doubleOf("shop.quests.discount-max-percent", Material.EMERALD, "任务折扣封顶百分比", 0.0D, 100.0D, 5.0D, 30.0D));
        list.add(intOf("shop.quests.special-requires-quests", Material.NETHER_STAR, "特供需要的任务数", 0, 3, 1, 3));
        list.add(doubleOf("shop.quests.special-discount-percent", Material.NETHER_STAR, "特供折扣百分比", 0.0D, 100.0D, 5.0D, 50.0D));

        // ---------------- 商店:进度门
        list.add(doubleOf("shop.origins.NETHER.biome-hours", Material.NETHERRACK, "下界物品群系时长(小时)", 0.0D, 24.0D, 0.5D, 2.0D));
        list.add(doubleOf("shop.origins.END.biome-hours", Material.END_STONE, "末地物品群系时长(小时)", 0.0D, 24.0D, 0.5D, 2.0D));
        list.add(doubleOf("shop.origins.OCEAN.biome-hours", Material.PRISMARINE, "海洋物品群系时长(小时)", 0.0D, 24.0D, 0.5D, 3.0D));
        list.add(doubleOf("shop.origins.DEEP_DARK.biome-hours", Material.SCULK, "深暗物品群系时长(小时)", 0.0D, 24.0D, 0.5D, 1.0D));

        // ---------------- 知识
        list.add(intOf("knowledge.lines-per-page", Material.BOOK, "每页行数", 3, 20, 1, 8));
        list.add(intOf("knowledge.wrap-width", Material.BOOK, "正文折行宽度", 16, 80, 2, 42));

        // ---------------- 特殊机制
        list.add(bool("furnace.rotten-flesh-leather", Material.FURNACE, "腐肉烧成皮革", true));

        // ---------------- 梦境世界(这些写的是 SkyLands 的 config.yml,不是 Guide 自己的)
        // 注意:出生高度/虚空线这几项自多世界改造后是「每个世界各一套」的,
        // 这里只暴露天域世界的;alpha / infdev 两个世界的同名项请改 plugins/SkyLands/config.yml。
        list.add(skyBool("enabled", Material.END_STONE, "梦境 · 总开关", true));
        list.add(skyDouble("chance", Material.ENDER_EYE, "梦境 · 睡觉传送概率(%)", 0.0D, 100.0D, 1.0D, 15.0D));
        list.add(skyBool("disable-mob-spawning", Material.ZOMBIE_HEAD, "梦境 · 禁止刷怪", true));
        list.add(skyBool("sleep.require-overworld", Material.RED_BED, "梦境 · 只在主世界睡觉算数", true));
        list.add(skyBool("sleep.skip-if-in-dream", Material.PHANTOM_MEMBRANE, "梦境 · 已在里面不重复送", true));
        list.add(skyInt("worlds.skylands.spawn-y", Material.LADDER, "天域世界 · 出生高度(0=自动)", 0, 127, 1, 0));
        list.add(skyInt("worlds.skylands.fallback-y", Material.SCAFFOLDING, "天域世界 · 备用平台高度", 0, 127, 1, 100));
        list.add(skyInt("worlds.skylands.spawn-platform-radius", Material.GRASS_BLOCK, "天域世界 · 出生平台半径", 0, 16, 1, 3));
        list.add(skyInt("worlds.skylands.void-y", Material.BARRIER, "天域世界 · 虚空线(掉下去送回)", 0, 127, 1, 0));

        return List.copyOf(list);
    }

    private static Setting bool(String path, Material icon, String label, boolean def) {
        return new Setting(null, path, Kind.BOOL, icon, label, 0, 1, 1, def ? 1 : 0);
    }

    private static Setting intOf(String path, Material icon, String label,
                                 double min, double max, double step, double def) {
        return new Setting(null, path, Kind.INT, icon, label, min, max, step, def);
    }

    private static Setting doubleOf(String path, Material icon, String label,
                                    double min, double max, double step, double def) {
        return new Setting(null, path, Kind.DOUBLE, icon, label, min, max, step, def);
    }

    private static Setting skyBool(String path, Material icon, String label, boolean def) {
        return new Setting(SKYLANDS, path, Kind.BOOL, icon, label, 0, 1, 1, def ? 1 : 0);
    }

    private static Setting skyInt(String path, Material icon, String label,
                                  double min, double max, double step, double def) {
        return new Setting(SKYLANDS, path, Kind.INT, icon, label, min, max, step, def);
    }

    private static Setting skyDouble(String path, Material icon, String label,
                                     double min, double max, double step, double def) {
        return new Setting(SKYLANDS, path, Kind.DOUBLE, icon, label, min, max, step, def);
    }

    private final GuidePlugin plugin;

    public AdminMenu(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    /* --------------------------------------------------------------- 配置来源 */

    /** SkyLands 插件实例;没装返回 null。 */
    private JavaPlugin skyLands() {
        Plugin found = Bukkit.getPluginManager().getPlugin("SkyLands");
        return found instanceof JavaPlugin ? (JavaPlugin) found : null;
    }

    /**
     * 某一项所属的配置文件。
     *
     * @return 对应的 Configuration;SkyLands 没装时返回 null
     */
    private Configuration configOf(Setting setting) {
        if (SKYLANDS.equals(setting.source())) {
            JavaPlugin sky = skyLands();
            return sky == null ? null : sky.getConfig();
        }
        return plugin.getConfig();
    }

    /** 把某一项落盘(Guide 和 SkyLands 的配置要分别保存)。 */
    private void save(Setting setting) {
        if (SKYLANDS.equals(setting.source())) {
            JavaPlugin sky = skyLands();
            if (sky != null) {
                sky.saveConfig();
            }
            return;
        }
        plugin.saveConfig();
    }

    /** 界面上显示的配置项全名,比如 {@code skylands:chance}。 */
    private static String qualifiedPath(Setting setting) {
        return setting.source() == null ? setting.path() : setting.source() + ":" + setting.path();
    }

    /** 是否管理员。 */
    public static boolean isAdmin(Player player) {
        return player != null && player.hasPermission("guide.admin");
    }

    /** 打开管理员区域;非管理员直接拒绝。 */
    public void open(Player player) {
        open(player, 0);
    }

    public void open(Player player, int page) {
        if (!isAdmin(player)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c您无相关权限。"));
            return;
        }
        player.openInventory(build(player, page));
        if (plugin.setting("settings.play-sounds", true)) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.6F, 1.2F);
        }
    }

    private Inventory build(Player player, int page) {
        GuideHolder holder = new GuideHolder();
        Inventory inventory = Bukkit.createInventory(holder, SIZE,
                Text.component(player, plugin.setting("admin.title", "&8管理员区域")));
        holder.attach(inventory);

        ItemStack border = simple(player, Material.GRAY_STAINED_GLASS_PANE, "&r", List.of());
        for (int slot : BORDER) {
            inventory.setItem(slot, border);
        }

        int pages = Math.max(1, (SETTINGS.size() + CONTENT.length - 1) / CONTENT.length);
        int current = Math.max(0, Math.min(page, pages - 1));
        int start = current * CONTENT.length;

        for (int index = 0; index < CONTENT.length && start + index < SETTINGS.size(); index++) {
            Setting setting = SETTINGS.get(start + index);
            int slot = CONTENT[index];
            inventory.setItem(slot, icon(player, setting));
            // 左键加 / 切换,右键减;Shift 归到左键,靠 player.isSneaking() 判断复位
            holder.action(slot, org.bukkit.event.inventory.ClickType.LEFT,
                    () -> adjust(player, setting, current, true));
            holder.action(slot, org.bukkit.event.inventory.ClickType.RIGHT,
                    () -> adjust(player, setting, current, false));
        }

        inventory.setItem(SLOT_INFO, simple(player, Material.NETHER_STAR, "&b管理员区域", List.of(
                "&7这里的每一项都对应 &fconfig.yml &7的一个真实配置,",
                "&7改完立即写盘并重载。",
                "&8· 天域那一组写的是 SkyLands 的 config.yml",
                "",
                "&a左键 &7开关取反 / 数值 +1 档",
                "&c右键 &7数值 -1 档",
                "&eShift + 左键 &7恢复默认值",
                "",
                Text.color(player, "&8共 &f{} &8项,第 &f{} &8/ &f{} &8页", SETTINGS.size(), current + 1, pages))));
        holder.action(SLOT_INFO, () -> {
        });

        inventory.setItem(SLOT_BACK, simple(player, Material.ARROW, "&e返回便民菜单",
                List.of("&7回到便民菜单首页。")));
        holder.action(SLOT_BACK, () -> plugin.openMenu(player));

        inventory.setItem(SLOT_RELOAD, simple(player, Material.HOPPER, "&e重载全部配置",
                List.of("&7等同于 &f/guide reload&7,",
                        "&7会重读 config.yml、经验商店、知识库与教程。")));
        holder.action(SLOT_RELOAD, () -> {
            plugin.reloadEverything();
            plugin.messages().send(player, "reloaded");
            open(player, current);
        });

        if (pages > 1) {
            if (current > 0) {
                inventory.setItem(SLOT_PREV, simple(player, Material.SPECTRAL_ARROW, "&e上一页",
                        List.of(Text.color(player, "&7第 &f{} &7/ &f{} &7页", current + 1, pages))));
                holder.action(SLOT_PREV, () -> open(player, current - 1));
            }
            if (current < pages - 1) {
                inventory.setItem(SLOT_NEXT, simple(player, Material.SPECTRAL_ARROW, "&e下一页",
                        List.of(Text.color(player, "&7第 &f{} &7/ &f{} &7页", current + 1, pages))));
                holder.action(SLOT_NEXT, () -> open(player, current + 1));
            }
        }

        inventory.setItem(SLOT_CLOSE, simple(player, Material.BARRIER, "&c关闭菜单",
                List.of("&7点击关闭")));
        holder.action(SLOT_CLOSE, player::closeInventory);

        return inventory;
    }

    /* ------------------------------------------------------------------ 调值 */

    /**
     * 调整一项配置。
     *
     * @param up   左键(开取反 / 加)为 true,右键为 false
     */
    private void adjust(Player player, Setting setting, int page, boolean up) {
        boolean reset = player.isSneaking() && up;
        String path = setting.path();
        Configuration config = configOf(setting);

        if (config == null) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&cSkyLands 未安装,这一项改不了。"));
            return;
        }

        switch (setting.kind()) {
            case BOOL -> config.set(path, reset
                    ? setting.def() > 0
                    : !config.getBoolean(path, setting.def() > 0));
            case INT -> {
                if (reset) {
                    config.set(path, (int) setting.def());
                } else {
                    int now = config.getInt(path, (int) setting.def());
                    long next = Math.round(now + (up ? setting.step() : -setting.step()));
                    config.set(path, (int) clamp(next, setting));
                }
            }
            case DOUBLE -> {
                if (reset) {
                    config.set(path, round(setting.def()));
                } else {
                    double now = config.getDouble(path, setting.def());
                    double next = now + (up ? setting.step() : -setting.step());
                    config.set(path, round(clamp(next, setting)));
                }
            }
            default -> {
            }
        }

        save(setting);
        applySideEffects(setting);
        // 重载一次,让命中缓存的部分(比如每页行数、商店目录)也跟上
        plugin.reloadEverything();

        if (plugin.setting("settings.play-sounds", true)) {
            player.playSound(player.getLocation(), up
                    ? Sound.BLOCK_NOTE_BLOCK_HAT : Sound.BLOCK_NOTE_BLOCK_BASS, 0.6F, 1.6F);
        }
        open(player, page);
    }

    private static double clamp(double value, Setting setting) {
        return Math.max(setting.min(), Math.min(setting.max(), value));
    }

    /** 保留两位小数,免得 0.1 + 0.05 变成 0.15000000000000002。 */
    private static double round(double value) {
        return Math.round(value * 100.0D) / 100.0D;
    }

    /** 有些机制改完配置后还要重新注册注册表里的东西。 */
    private void applySideEffects(Setting setting) {
        if (SKYLANDS.equals(setting.source())) {
            // SkyLands 每次都是从自己的 config 现读,改完立刻生效,不需要通知它。
            // 只有换世界名 / 换生成器 id 才要重启(地形已经生成在那儿了)。
            return;
        }
        String path = setting.path();
        if (path.startsWith("furnace.")) {
            plugin.furnace().apply();
        }
        if ("portable.recipes-enabled".equals(path)) {
            if (plugin.getConfig().getBoolean(path, true)) {
                plugin.portable().registerRecipes();
            } else {
                plugin.portable().unregisterRecipes();
            }
        }
    }

    /* ------------------------------------------------------------------ 绘制 */

    private ItemStack icon(Player player, Setting setting) {
        Configuration config = configOf(setting);

        // SkyLands 没装:这一组照样列出来,但明确显示为不可用
        if (config == null) {
            return simple(player, Material.STRUCTURE_VOID,
                    "&c" + Text.stripColor(plugin.lang().get(player, setting.label())),
                    List.of("&7这一项属于 &fSkyLands &7插件。",
                            "&7当前服务器没有安装 SkyLands,",
                            "&7所以这里不可用。"));
        }

        boolean on = true;
        String value;
        String hint;

        switch (setting.kind()) {
            case BOOL -> {
                on = config.getBoolean(setting.path(), setting.def() > 0);
                value = on ? "&a已开启" : "&c已关闭";
                hint = "&8左/右键 切换";
            }
            case INT -> {
                int now = config.getInt(setting.path(), (int) setting.def());
                value = "&f" + now;
                hint = Text.color(player, "&8步长 &f{} &8(范围 &f{} ~ {}&8)",
                        (int) setting.step(), (int) setting.min(), (int) setting.max());
                on = now != (int) setting.def();
            }
            default -> {
                double now = config.getDouble(setting.path(), setting.def());
                value = "&f" + round(now);
                hint = Text.color(player, "&8步长 &f{} &8(范围 &f{} ~ {}&8)",
                        round(setting.step()), round(setting.min()), round(setting.max()));
                on = Math.abs(now - setting.def()) > 0.0001D;
            }
        }

        List<String> lore = new ArrayList<>();
        lore.add(hint);
        lore.add(Text.color(player, "&7当前: {}", value));
        lore.add(Text.color(player, "&7默认: &8{}", plainValue(setting)));
        lore.add("");
        lore.add("&a左键 &7加 / 切换");
        lore.add("&c右键 &7减");
        lore.add("&eShift+左键 &7恢复默认");
        lore.add("");
        lore.add(Text.color(player, "&8配置项: &7{}", qualifiedPath(setting)));

        String name = Text.stripColor(plugin.lang().get(player, setting.label()));
        Material material = setting.kind() == Kind.BOOL && !on ? Material.GRAY_DYE : setting.icon();
        return simple(player, material, "&b" + name, lore);
    }

    private String plainValue(Setting setting) {
        return switch (setting.kind()) {
            case BOOL -> setting.def() > 0 ? "&a已开启" : "&c已关闭";
            case INT -> String.valueOf((int) setting.def());
            case DOUBLE -> String.valueOf(round(setting.def()));
        };
    }

    private ItemStack simple(Player player, Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material);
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

    /** 某条配置当前的可读值,给外部(比如教程)展示用。 */
    public String describe(String path) {
        for (Setting setting : SETTINGS) {
            // 只描述 Guide 自己的配置;外部插件的同名键不要串味
            if (setting.source() == null && setting.path().equals(path)) {
                Configuration config = configOf(setting);
                if (config == null) {
                    return "";
                }
                return switch (setting.kind()) {
                    case BOOL -> config.getBoolean(path, setting.def() > 0) ? "on" : "off";
                    case INT -> String.valueOf(config.getInt(path, (int) setting.def()));
                    case DOUBLE -> String.format(Locale.ROOT, "%.2f",
                            config.getDouble(path, setting.def()));
                };
            }
        }
        return "";
    }
}
