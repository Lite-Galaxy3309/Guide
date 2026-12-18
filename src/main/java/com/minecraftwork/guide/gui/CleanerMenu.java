package com.minecraftwork.guide.gui;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.hook.CleanerHook;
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
 * 服务器清理与性能界面(集成 EntityCleaner)。
 *
 * <p>EntityCleaner 本身没有箱子菜单,所以这里由 Guide 画一个,动作全部通过
 * {@code /cleaner ...} 转发,权限与冷却仍由 EntityCleaner 判定。</p>
 *
 * <p>版式(6 行 54 格):</p>
 * <pre>
 *   第 1 行: 边框
 *   第 2 行: TPS | MSPT | 内存 | 区块 | 实体 | 在线 | 优化状态
 *   第 3 行: 立即优化 | 释放内存 | 预览 | 自动清理 | 自动优化 | 性能报告 | 重载
 *   第 4 行: 掉落物 | 敌对 | 中立 | 被动 | 载具 | 展示物 | 其他
 *   第 5 行: 分类说明 | 优化详情 | 边框
 *   第 6 行: 返回 | 刷新 | 关闭
 * </pre>
 */
public final class CleanerMenu {

    private static final int SIZE = 54;

    private static final int[] BORDER = {
            0, 1, 2, 3, 4, 5, 6, 7, 8,
            9, 17, 18, 26, 27, 35, 36, 44,
            39, 40, 41, 42, 43,
            46, 47, 48, 50, 51, 52
    };

    // 状态行
    private static final int SLOT_TPS = 10;
    private static final int SLOT_MSPT = 11;
    private static final int SLOT_MEMORY = 12;
    private static final int SLOT_CHUNKS = 13;
    private static final int SLOT_ENTITIES = 14;
    private static final int SLOT_PLAYERS = 15;
    private static final int SLOT_OPT_STATE = 16;

    // 动作行:优化与开关
    private static final int SLOT_OPTIMIZE = 19;
    private static final int SLOT_RELEASE_MEMORY = 20;
    private static final int SLOT_PREVIEW = 21;
    private static final int SLOT_AUTO_CLEAN = 22;
    private static final int SLOT_AUTO_OPTIMIZE = 23;
    private static final int SLOT_PERF_REPORT = 24;
    private static final int SLOT_RELOAD = 25;

    // 分类清理行:7 个分类各占一格
    private static final int SLOT_CLEAR_DROPS = 28;
    private static final int SLOT_CLEAR_HOSTILE = 29;
    private static final int SLOT_CLEAR_NEUTRAL = 30;
    private static final int SLOT_CLEAR_PASSIVE = 31;
    private static final int SLOT_CLEAR_VEHICLE = 32;
    private static final int SLOT_CLEAR_DECOR = 33;
    private static final int SLOT_CLEAR_OTHER = 34;

    // 信息行
    private static final int SLOT_CATEGORIES = 37;
    private static final int SLOT_OPT_DETAIL = 38;

    // 底部
    private static final int SLOT_BACK = 45;
    private static final int SLOT_REFRESH = 49;
    private static final int SLOT_CLOSE = 53;

    private final GuidePlugin plugin;

    /**
     * 构建界面期间正在为哪名玩家渲染。
     *
     * <p>界面构建是主线程同步完成的,所以用一个字段把玩家带进 {@link #named} 就够了,
     * 不用给 17 个 {@code xxxItem(...)} 各加一个 Player 参数。文本按这名玩家
     * 自己的语言翻译;为 {@code null} 时回退到服务器默认语言。</p>
     */
    private Player viewer;

    public CleanerMenu(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    /** 打开界面。 */
    public void open(Player player) {
        CleanerHook hook = plugin.cleanerHook();
        if (!hook.available()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c未安装 &fEntityCleaner &c插件,该功能不可用。"));
            return;
        }
        if (!hook.canUse(player)) {
            plugin.messages().noPermission(player);
            return;
        }
        player.openInventory(build(player));
        if (plugin.setting("settings.play-sounds", true)) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HARP, 0.6F, 1.4F);
        }
    }

    /** 构建界面。 */
    public Inventory build(Player player) {
        this.viewer = player;
        GuideHolder holder = new GuideHolder();
        String title = plugin.setting("cleaner.title", "&8服务器清理与性能");
        Inventory inventory = Bukkit.createInventory(holder, SIZE, Text.component(player, title));
        holder.attach(inventory);

        ItemStack border = simple(Material.matchMaterial(
                plugin.setting("gui.icons.filler", "GRAY_STAINED_GLASS_PANE")), "&r", List.of());
        for (int slot : BORDER) {
            inventory.setItem(slot, border);
        }

        CleanerHook hook = plugin.cleanerHook();
        CleanerHook.Stats stats = hook.stats();

        // ---------------- 状态行
        place(inventory, holder, SLOT_TPS, tpsItem(stats), () -> refresh(player));
        place(inventory, holder, SLOT_MSPT, msptItem(stats), () -> refresh(player));
        place(inventory, holder, SLOT_MEMORY, memoryItem(stats), () -> refresh(player));
        place(inventory, holder, SLOT_CHUNKS, chunksItem(stats), () -> refresh(player));
        place(inventory, holder, SLOT_ENTITIES, entitiesItem(stats), () -> refresh(player));
        place(inventory, holder, SLOT_PLAYERS, playersItem(stats), () -> refresh(player));
        place(inventory, holder, SLOT_OPT_STATE, optimizeStateItem(hook), () -> refresh(player));

        // ---------------- 动作行
        place(inventory, holder, SLOT_OPTIMIZE, optimizeItem(hook), () -> {
            if (!requireOptimize(player)) {
                return;
            }
            player.closeInventory();
            hook.dispatch(player, "optimize");
        });

        place(inventory, holder, SLOT_RELEASE_MEMORY, releaseMemoryItem(hook, player), () -> {
            if (!requireOptimize(player)) {
                return;
            }
            if (!hook.supportsMemoryRelease()) {
                plugin.messages().sendRaw(player, plugin.messages().prefix()
                        + Text.color(player, "&c当前 &fEntityCleaner &c版本不支持内存释放,请更新插件。"));
                return;
            }
            player.closeInventory();
            hook.dispatch(player, "memory");
        });

        place(inventory, holder, SLOT_CLEAR_DROPS, clearItem("&e清理掉落物",
                        Material.ROTTEN_FLESH, "&7清除地上的掉落物与经验球。",
                        "drops", player),
                () -> runClean(player, "drops"));

        place(inventory, holder, SLOT_CLEAR_HOSTILE, clearItem("&c清理敌对生物",
                        Material.IRON_SWORD, "&7清除僵尸、骷髅、苦力怕等。",
                        "hostile", player),
                () -> runClean(player, "hostile"));

        place(inventory, holder, SLOT_CLEAR_NEUTRAL, clearItem("&6清理中立生物",
                        Material.BEEF, "&7清除末影人、蜘蛛、僵尸猪灵等。",
                        "neutral", player),
                () -> runClean(player, "neutral"));

        place(inventory, holder, SLOT_CLEAR_PASSIVE, clearItem("&a清理被动生物",
                        Material.WHEAT, "&7清除牛羊猪鸡等动物(不含村民)。",
                        "passive", player),
                () -> runClean(player, "passive"));

        place(inventory, holder, SLOT_CLEAR_VEHICLE, clearItem("&9清理载具",
                        Material.OAK_BOAT, "&7清除船(含运输船)与矿车。",
                        "vehicle", player),
                () -> runClean(player, "vehicle"));

        place(inventory, holder, SLOT_CLEAR_DECOR, clearItem("&d清理展示物",
                        Material.ITEM_FRAME, "&7清除物品展示框、发光展示框、画、拴绳结、盔甲架。",
                        "decor", player),
                () -> runClean(player, "decor"));

        place(inventory, holder, SLOT_CLEAR_OTHER, clearItem("&7清理其他实体",
                        Material.TNT, "&7清除掉落方块、TNT、烟花、展示实体等其他非生物实体。",
                        "other", player),
                () -> runClean(player, "other"));

        place(inventory, holder, SLOT_PREVIEW, previewItem(player), () -> {
            if (!canClean(player)) {
                plugin.messages().noPermission(player);
                return;
            }
            player.closeInventory();
            hook.dispatch(player, "preview");
        });

        // ---------------- 设置行
        place(inventory, holder, SLOT_AUTO_CLEAN, autoCleanItem(hook, player), () -> {
            if (!canClean(player)) {
                plugin.messages().noPermission(player);
                return;
            }
            hook.dispatch(player, hook.isAutoCleanRunning() ? "timer off" : "timer on");
            refresh(player);
        });

        place(inventory, holder, SLOT_AUTO_OPTIMIZE, autoOptimizeItem(hook, player), () -> {
            if (!requireOptimize(player)) {
                return;
            }
            hook.dispatch(player, hook.isAutoOptimizeRunning() ? "optimize off" : "optimize on");
            refresh(player);
        });

        place(inventory, holder, SLOT_PERF_REPORT, perfReportItem(player), () -> {
            if (!requireOptimize(player)) {
                return;
            }
            player.closeInventory();
            hook.dispatch(player, "perf");
        });

        place(inventory, holder, SLOT_CATEGORIES, categoriesItem(player), () -> {
            if (!canClean(player)) {
                plugin.messages().noPermission(player);
                return;
            }
            player.closeInventory();
            hook.dispatch(player, "cats");
        });

        place(inventory, holder, SLOT_OPT_DETAIL, optimizeDetailItem(player), () -> {
            if (!requireOptimize(player)) {
                return;
            }
            player.closeInventory();
            hook.dispatch(player, "optimize status");
        });

        place(inventory, holder, SLOT_RELOAD, reloadItem(player), () -> {
            if (!player.hasPermission("cleaner.admin") && !player.isOp()) {
                plugin.messages().noPermission(player);
                return;
            }
            hook.dispatch(player, "reload");
            refresh(player);
        });

        // ---------------- 底部
        place(inventory, holder, SLOT_BACK,
                simple(icon("gui.icons.back", Material.ARROW), "&e返回便民菜单", List.of("&7点击返回")),
                () -> plugin.openMenu(player));

        place(inventory, holder, SLOT_REFRESH,
                simple(icon("gui.icons.refresh", Material.SUNFLOWER), "&b刷新数据",
                        List.of("&7重新读取 TPS、内存与区块数量。")),
                () -> refresh(player));

        place(inventory, holder, SLOT_CLOSE,
                simple(icon("gui.icons.close", Material.BARRIER), "&c关闭菜单", List.of("&7点击关闭")),
                player::closeInventory);

        return inventory;
    }

    // ------------------------------------------------------------------ 动作

    private void refresh(Player player) {
        player.openInventory(build(player));
    }

    /** 检查优化权限,并确认 EntityCleaner 版本支持。 */
    private boolean requireOptimize(Player player) {
        CleanerHook hook = plugin.cleanerHook();
        if (!hook.supportsOptimize()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c当前 &fEntityCleaner &c版本不支持资源优化,请更新插件。"));
            return false;
        }
        if (!canOptimize(player)) {
            plugin.messages().noPermission(player);
            return false;
        }
        return true;
    }

    /**
     * 优化类动作的权限。
     *
     * <p>既要能执行 {@code /cleaner}(命令挂在 {@code cleaner.use} 上),
     * 也要有 {@code cleaner.optimize} 子权限,两者缺一不可。</p>
     */
    private boolean canOptimize(Player player) {
        if (player.isOp()) {
            return true;
        }
        return player.hasPermission("cleaner.use") && player.hasPermission("cleaner.optimize");
    }

    private void runClean(Player player, String category) {
        if (!canClean(player)) {
            plugin.messages().noPermission(player);
            return;
        }
        player.closeInventory();
        plugin.cleanerHook().dispatch(player, category);
    }

    /**
     * 清理类动作的权限。
     *
     * <p>EntityCleaner 的 {@code cleaner.clean} / {@code cleaner.mobs} / {@code cleaner.timer}
     * 都是 {@code cleaner.use} 的子权限,而指令本身挂在 {@code cleaner.use} 上,
     * 所以这里按 {@code cleaner.use} 判断,与实际能否执行保持一致。</p>
     */
    private boolean canClean(Player player) {
        return player.hasPermission("cleaner.use")
                || player.hasPermission("cleaner.clean")
                || player.hasPermission("cleaner.mobs")
                || player.isOp();
    }

    // ------------------------------------------------------------------ 状态物品

    private ItemStack tpsItem(CleanerHook.Stats stats) {
        List<String> lore = new ArrayList<>();
        if (stats == null) {
            lore.add("&7读取不到性能数据。");
            lore.add("&8需要带性能监控的 EntityCleaner 版本");
        } else {
            lore.add(Text.color(viewer, "&7最近 1 分钟 &8» {}", stats.tpsText()));
            lore.add(Text.color(viewer, "&7最近 5 分钟 &8» &f{}",
                    String.format("%.2f", stats.tps5m())));
            lore.add(Text.color(viewer, "&7最近 15 分钟 &8» &f{}",
                    String.format("%.2f", stats.tps15m())));
            lore.add("");
            lore.add("&7低于 &f19.0 &7说明服务器有卡顿。");
        }
        return named(new ItemStack(icon("gui.icons.cleaner-tps", Material.CLOCK)), "&b服务器 TPS", lore);
    }

    private ItemStack msptItem(CleanerHook.Stats stats) {
        List<String> lore = new ArrayList<>();
        if (stats == null) {
            lore.add("&7读取不到性能数据。");
        } else {
            lore.add(Text.color(viewer, "&7单 tick 平均耗时 &8» {} &7ms", stats.msptText()));
            lore.add("");
            lore.add("&7低于 &f50ms &7说明 tick 未超时。");
        }
        return named(new ItemStack(icon("gui.icons.cleaner-mspt", Material.REPEATER)), "&bMSPT 耗时", lore);
    }

    private ItemStack memoryItem(CleanerHook.Stats stats) {
        List<String> lore = new ArrayList<>();
        if (stats == null) {
            lore.add("&7读取不到内存数据。");
        } else {
            lore.add(Text.color(viewer, "&7已用内存 &8» {}", stats.memoryText()));
            lore.add("");
            lore.add("&7超过 &f88% &7容易触发频繁 GC。");
            lore.add("&7点下方「释放内存」可尝试回收。");
        }
        return named(new ItemStack(icon("gui.icons.cleaner-memory", Material.PAPER)), "&b内存占用", lore);
    }

    private ItemStack chunksItem(CleanerHook.Stats stats) {
        List<String> lore = new ArrayList<>();
        if (stats == null) {
            lore.add("&7读取不到区块数据。");
        } else {
            lore.add(Text.color(viewer, "&7已加载区块 &8» {}", stats.chunkText()));
            lore.add("");
            lore.add("&7优化会卸载无人附近的空闲区块,");
            lore.add("&7每 tick 只处理少量,避免自身造成卡顿。");
        }
        return named(new ItemStack(icon("gui.icons.cleaner-chunks", Material.GRASS_BLOCK)), "&b已加载区块", lore);
    }

    private ItemStack entitiesItem(CleanerHook.Stats stats) {
        List<String> lore = new ArrayList<>();
        if (stats == null) {
            lore.add("&7读取不到实体数据。");
        } else {
            lore.add(Text.color(viewer, "&7全服实体 &8» {}", stats.entityText()));
            lore.add("");
            lore.add("&7实体过多是卡顿的主因之一,");
            lore.add("&7可用下方的清理按钮处理。");
        }
        return named(new ItemStack(icon("gui.icons.cleaner-entities", Material.ZOMBIE_HEAD)), "&b实体数量", lore);
    }

    private ItemStack playersItem(CleanerHook.Stats stats) {
        List<String> lore = new ArrayList<>();
        int online = Bukkit.getOnlinePlayers().size();
        lore.add(Text.color(viewer, "&7当前在线 &8» &f{} &7人", online));
        if (stats != null) {
            lore.add(Text.color(viewer, "&7快照记录 &8» &f{} &7人", stats.playerCount()));
        }
        return named(new ItemStack(icon("gui.icons.cleaner-players", Material.PLAYER_HEAD)), "&b在线玩家", lore);
    }

    private ItemStack optimizeStateItem(CleanerHook hook) {
        List<String> lore = new ArrayList<>();
        if (!hook.supportsOptimize()) {
            lore.add("&c当前 EntityCleaner 不支持资源优化。");
            lore.add("&7请更新 EntityCleaner 后再使用。");
            return named(new ItemStack(Material.GRAY_DYE),
                    unavailable("优化状态"), lore);
        }
        boolean running = hook.isOptimizing();
        lore.add(Text.color(viewer, "&7当前状态 &8» {}",
                running ? Text.color(viewer, "&a正在优化") : Text.color(viewer, "&7空闲")));
        if (running) {
            lore.add(Text.color(viewer, "&7剩余区块 &8» &f{}", hook.pendingChunks()));
        }
        String last = hook.lastResultSummary();
        if (last != null) {
            lore.add("");
            lore.add(Text.color(viewer, "&7上次结果 &8» &f{}", last));
        }
        return named(new ItemStack(running ? Material.LIME_DYE : Material.LIGHT_GRAY_DYE),
                running ? "&a优化进行中" : "&b优化状态 &8» &7空闲", lore);
    }

    // ------------------------------------------------------------------ 按钮物品

    private ItemStack optimizeItem(CleanerHook hook) {
        List<String> lore = new ArrayList<>();
        lore.add("&7一次性释放服务器资源:");
        lore.add("&8· &7卸载无人附近的空闲区块");
        lore.add("&8· &7合并与清除过期掉落物");
        lore.add("&8· &7清除过期经验球");
        lore.add("&8· &7保存已加载的世界");
        lore.add("&8· &7结束后尝试释放内存");
        lore.add("");
        if (!hook.supportsOptimize()) {
            lore.add("&c当前 EntityCleaner 版本不支持,");
            lore.add("&c请更新插件后再使用。");
            return named(new ItemStack(Material.GRAY_DYE), unavailable("立即优化"), lore);
        }
        if (hook.isOptimizing()) {
            lore.add("&6已有一个优化任务在跑,请稍候。");
        } else {
            lore.add("&e点击立即执行 &8(/cleaner optimize)");
        }
        return named(new ItemStack(icon("gui.icons.cleaner-optimize", Material.NETHER_STAR)),
                "&d立即优化服务器", lore);
    }

    private ItemStack releaseMemoryItem(CleanerHook hook, Player player) {
        List<String> lore = new ArrayList<>();
        lore.add("&7尝试把内存还给系统:");
        lore.add("&8· &7卸载没有玩家的世界");
        lore.add("&8· &7内存偏高时提示 JVM 回收");
        lore.add("");
        lore.add("&8说明:Bukkit 没有直接还内存的 API,");
        lore.add("&8真正有效的是卸载区块 ——");
        lore.add("&8先点「立即优化」效果更明显。");
        lore.add("");
        if (!hook.supportsMemoryRelease()) {
            lore.add("&c当前 EntityCleaner 版本不支持,");
            lore.add("&c请更新插件后再使用。");
            return named(new ItemStack(Material.GRAY_DYE), unavailable("释放内存"), lore);
        }
        if (!canOptimize(player)) {
            lore.add("&c需要权限 &fcleaner.optimize");
            return named(new ItemStack(Material.GRAY_DYE), denied("释放内存"), lore);
        }
        long cooldown = hook.gcCooldownSeconds();
        if (hook.isReleasingMemory()) {
            lore.add("&6正在测量上一次释放的结果…");
        } else if (cooldown > 0L) {
            lore.add(Text.color(viewer, "&eGC 冷却中,剩余 &f{} 秒", cooldown));
            lore.add("&8冷却中仍会卸载无人世界。");
        } else {
            lore.add("&e点击执行 &8(/cleaner memory)");
        }
        return named(new ItemStack(icon("gui.icons.cleaner-release", Material.SLIME_BALL)),
                "&b释放内存", lore);
    }

    private ItemStack clearItem(String name, Material material, String description,
                                String command, Player player) {
        List<String> lore = new ArrayList<>();
        lore.add(description);
        lore.add("");
        if (!canClean(player)) {
            lore.add("&c需要权限 &fcleaner.use");
            return named(new ItemStack(Material.GRAY_DYE), denied(name), lore);
        }
        lore.add(Text.color(viewer, "&e点击执行 &8(/cleaner {})", command));
        return named(new ItemStack(material), name, lore);
    }

    private ItemStack previewItem(Player player) {
        List<String> lore = new ArrayList<>();
        lore.add("&7先看看会清理掉多少实体,");
        lore.add("&7确认无误再真正执行。");
        lore.add("");
        if (!canClean(player)) {
            lore.add("&c需要权限 &fcleaner.use");
            return named(new ItemStack(Material.GRAY_DYE), denied("预览清理数量"), lore);
        }
        lore.add("&e点击执行 &8(/cleaner preview)");
        return named(new ItemStack(icon("gui.icons.cleaner-preview", Material.SPYGLASS)),
                "&b预览清理数量", lore);
    }

    private ItemStack autoCleanItem(CleanerHook hook, Player player) {
        boolean on = hook.isAutoCleanRunning();
        List<String> lore = new ArrayList<>();
        lore.add("&7按固定间隔自动清理实体。");
        lore.add("");
        if (!canClean(player)) {
            lore.add("&c需要权限 &fcleaner.use");
            return named(new ItemStack(Material.GRAY_DYE), denied("自动清理"), lore);
        }
        lore.add(Text.color(viewer, "&7当前状态 &8» {}",
                on ? Text.color(viewer, "&a已开启") : Text.color(viewer, "&c已关闭")));
        lore.add("");
        lore.add(on ? Text.color(viewer, "&e点击关闭") : Text.color(viewer, "&e点击开启"));
        return named(new ItemStack(on ? Material.CLOCK : Material.GRAY_DYE),
                (on ? "&a自动清理 &8» &a开启" : "&7自动清理 &8» &c关闭"), lore);
    }

    private ItemStack autoOptimizeItem(CleanerHook hook, Player player) {
        boolean on = hook.isAutoOptimizeRunning();
        List<String> lore = new ArrayList<>();
        lore.add("&7定时执行资源优化,");
        lore.add("&7并且只在服务器卡顿时才真正动手。");
        lore.add("");
        if (!hook.supportsOptimize()) {
            lore.add("&c当前 EntityCleaner 版本不支持。");
            return named(new ItemStack(Material.GRAY_DYE), unavailable("自动优化"), lore);
        }
        if (!player.hasPermission("cleaner.optimize") && !player.isOp()) {
            lore.add("&c需要权限 &fcleaner.optimize");
            return named(new ItemStack(Material.GRAY_DYE), denied("自动优化"), lore);
        }
        lore.add(Text.color(viewer, "&7当前状态 &8» {}",
                on ? Text.color(viewer, "&a已开启") : Text.color(viewer, "&c已关闭")));
        lore.add("");
        lore.add(on ? Text.color(viewer, "&e点击关闭") : Text.color(viewer, "&e点击开启"));
        return named(new ItemStack(on ? Material.LIME_DYE : Material.GRAY_DYE),
                (on ? "&a自动优化 &8» &a开启" : "&7自动优化 &8» &c关闭"), lore);
    }

    private ItemStack perfReportItem(Player player) {
        List<String> lore = new ArrayList<>();
        lore.add("&7在聊天栏打印 TPS、内存、");
        lore.add("&7区块与实体的详细报告。");
        lore.add("");
        if (!canOptimize(player)) {
            lore.add("&c需要权限 &fcleaner.optimize");
            return named(new ItemStack(Material.GRAY_DYE), denied("性能报告"), lore);
        }
        lore.add("&e点击执行 &8(/cleaner perf)");
        return named(new ItemStack(icon("gui.icons.cleaner-report", Material.BOOK)),
                "&b性能报告", lore);
    }

    private ItemStack categoriesItem(Player player) {
        List<String> lore = new ArrayList<>();
        lore.add("&7查看所有可清理的实体分类,");
        lore.add("&7以及每一类包含什么。");
        lore.add("");
        if (!canClean(player)) {
            lore.add("&c需要权限 &fcleaner.use");
            return named(new ItemStack(Material.GRAY_DYE), denied("清理分类说明"), lore);
        }
        lore.add("&e点击执行 &8(/cleaner cats)");
        return named(new ItemStack(icon("gui.icons.cleaner-categories", Material.CHEST)),
                "&b清理分类说明", lore);
    }

    private ItemStack optimizeDetailItem(Player player) {
        List<String> lore = new ArrayList<>();
        lore.add("&7查看优化子系统的完整配置:");
        lore.add("&8· &7功能开关与自动优化状态");
        lore.add("&8· &7触发条件(TPS / 内存阈值)");
        lore.add("&8· &7区块保留范围与每 tick 处理量");
        lore.add("&8· &7掉落物合并半径与过期时间");
        lore.add("");
        if (!canOptimize(player)) {
            lore.add("&c需要权限 &fcleaner.optimize");
            return named(new ItemStack(Material.GRAY_DYE), denied("优化详情"), lore);
        }
        lore.add("&e点击执行 &8(/cleaner optimize status)");
        return named(new ItemStack(icon("gui.icons.cleaner-detail", Material.COMPARATOR)),
                "&b优化详情", lore);
    }

    private ItemStack reloadItem(Player player) {
        List<String> lore = new ArrayList<>();
        lore.add("&7重新读取 EntityCleaner 的 config.yml。");
        lore.add("&7修改优化参数后需要执行一次。");
        lore.add("");
        if (!player.hasPermission("cleaner.admin") && !player.isOp()) {
            lore.add("&c需要权限 &fcleaner.admin");
            return named(new ItemStack(Material.GRAY_DYE), denied("重载配置"), lore);
        }
        lore.add("&e点击执行 &8(/cleaner reload)");
        return named(new ItemStack(icon("gui.icons.cleaner-reload", Material.HOPPER)),
                "&b重载清理配置", lore);
    }

    // ------------------------------------------------------------------ 组件

    private void place(Inventory inventory, GuideHolder holder, int slot, ItemStack item, Runnable action) {
        if (item == null) {
            return;
        }
        inventory.setItem(slot, item);
        holder.action(slot, action);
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

    private ItemStack simple(Material material, String name, List<String> lore) {
        return named(new ItemStack(material), name, lore);
    }

    /** 「名字 &8(无权限)」这类后缀,名字本身单独翻译。 */
    private String denied(String name) {
        return Text.color(viewer, "&7{} &8(无权限)", plugin.lang().get(viewer, Text.stripColor(name)));
    }

    /** 「名字 &8(不可用)」这类后缀。 */
    private String unavailable(String name) {
        return Text.color(viewer, "&7{} &8(不可用)", plugin.lang().get(viewer, Text.stripColor(name)));
    }
}
