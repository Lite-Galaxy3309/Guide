package com.minecraftwork.guide.gui;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.hook.PluginHook;
import com.minecraftwork.guide.util.PlayerInfo;
import com.minecraftwork.guide.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * 便民菜单的构建与打开。
 *
 * <p>版式(6 行 54 格):</p>
 * <pre>
 *   第 1 行: 边框
 *   第 2 行: 个人信息 | 我的坐标 | ServerInfo | CraftGuide | 传送 | 家园 | 知识分区
 *   第 3 行: 领取铃铛 | 使用帮助 | 清理与性能
 *   第 4 行:                关闭
 *   其余  : 边框填充
 * </pre>
 *
 * <p>坐标与个人信息直接读取玩家实时数据,每次打开/刷新都会重新计算。</p>
 */
public final class GuideMenu {

    private static final int SIZE = 54;

    /** 边框槽位。 */
    private static final int[] BORDER = {
            0, 1, 2, 3, 4, 5, 6, 7, 8,
            9, 17, 18, 26, 27, 35, 36, 44,
            45, 46, 47, 48, 49, 50, 51, 52, 53
    };

    // 内容槽位
    private static final int SLOT_PROFILE = 10;
    private static final int SLOT_COORDS = 11;
    private static final int SLOT_SERVER = 12;
    private static final int SLOT_RECIPES = 13;
    private static final int SLOT_TPA = 14;
    private static final int SLOT_HOMES = 15;
    private static final int SLOT_KNOWLEDGE = 16;
    private static final int SLOT_CLEANER = 21;
    private static final int SLOT_LOCATOR = 22;
    private static final int SLOT_SHOP = 23;
    private static final int SLOT_UNLOCK = 24;
    private static final int SLOT_TUTORIAL = 25;
    private static final int SLOT_ADMIN = 34;
    private static final int SLOT_BELL = 19;
    private static final int SLOT_HELP = 20;

    private final GuidePlugin plugin;

    public GuideMenu(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    /** 打开便民菜单。 */
    public void open(Player player) {
        if (!plugin.menuEnabled()) {
            plugin.messages().send(player, "gui-disabled");
            return;
        }
        if (!player.hasPermission("guide.menu")) {
            plugin.messages().noPermission(player);
            return;
        }
        player.openInventory(build(player));
        if (plugin.setting("settings.play-sounds", true)) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.6F, 1.8F);
        }
    }

    /** 构建菜单界面。 */
    public Inventory build(Player player) {
        GuideHolder holder = new GuideHolder();
        String title = plugin.setting("gui.title", "&8便民菜单");
        Inventory inventory = Bukkit.createInventory(holder, SIZE, Text.component(player, title));
        holder.attach(inventory);

        // 边框
        ItemStack border = simple(player, Material.matchMaterial(
                plugin.setting("gui.icons.filler", "GRAY_STAINED_GLASS_PANE")), "&r", List.of());
        for (int slot : BORDER) {
            inventory.setItem(slot, border);
        }

        place(inventory, holder, SLOT_PROFILE, profileItem(player),
                () -> plugin.openMenu(player));

        place(inventory, holder, SLOT_COORDS, coordsItem(player),
                () -> {
                    player.closeInventory();
                    sendCoords(player);
                });

        place(inventory, holder, SLOT_SERVER, serverItem(player),
                () -> tryOpen(player, plugin.serverInfoHook()));

        place(inventory, holder, SLOT_RECIPES, recipesItem(player),
                () -> tryOpen(player, plugin.craftGuideHook()));

        place(inventory, holder, SLOT_TPA, tpaItem(player),
                () -> tryOpen(player, plugin.tpaHook()));

        place(inventory, holder, SLOT_HOMES, homesItem(player),
                () -> tryOpen(player, plugin.homesHook()));

        place(inventory, holder, SLOT_BELL, bellItem(player),
                () -> {
                    if (!player.hasPermission("guide.bell")) {
                        plugin.messages().noPermission(player);
                        return;
                    }
                    if (plugin.bellItem().hasBell(player)) {
                        plugin.messages().send(player, "bell-exists");
                        return;
                    }
                    plugin.bellItem().give(player, false);
                    plugin.messages().send(player, "bell-given");
                    player.closeInventory();
                });

        place(inventory, holder, SLOT_KNOWLEDGE, knowledgeItem(player),
                () -> {
                    if (!player.hasPermission("guide.knowledge")) {
                        plugin.messages().noPermission(player);
                        return;
                    }
                    plugin.openKnowledge(player);
                });

        place(inventory, holder, SLOT_HELP, helpItem(player),
                () -> {
                    player.closeInventory();
                    sendHelp(player);
                });

        place(inventory, holder, SLOT_CLEANER, cleanerItem(player),
                () -> tryOpen(player, plugin.cleanerHook()));

        place(inventory, holder, SLOT_LOCATOR, locatorItem(player),
                () -> tryOpen(player, plugin.structureLocatorHook()));

        place(inventory, holder, SLOT_SHOP, shopItem(player),
                () -> {
                    if (!player.hasPermission("guide.shop")) {
                        plugin.messages().noPermission(player);
                        return;
                    }
                    player.closeInventory();
                    plugin.shopMenu().openCategories(player);
                });

        place(inventory, holder, SLOT_UNLOCK, unlockItem(player),
                () -> {
                    player.closeInventory();
                    new com.minecraftwork.guide.portable.PortableUnlockMenu(plugin).open(player);
                });

        place(inventory, holder, SLOT_TUTORIAL, tutorialItem(player),
                () -> {
                    if (!player.hasPermission("guide.tutorial")) {
                        plugin.messages().noPermission(player);
                        return;
                    }
                    player.closeInventory();
                    plugin.openTutorial(player);
                });

        place(inventory, holder, SLOT_ADMIN, adminItem(player),
                () -> {
                    if (!com.minecraftwork.guide.admin.AdminMenu.isAdmin(player)) {
                        plugin.messages().sendRaw(player, plugin.messages().prefix()
                                + Text.color(player, "&c您无相关权限。"));
                        return;
                    }
                    player.closeInventory();
                    plugin.openAdmin(player);
                });

        place(inventory, holder, 40,
                simple(player, icon("gui.icons.close", Material.BARRIER), "&c关闭菜单",
                        List.of("&7点击关闭")),
                player::closeInventory);

        return inventory;
    }

    private void place(Inventory inventory, GuideHolder holder, int slot, ItemStack item, Runnable action) {
        if (item == null) {
            return;
        }
        inventory.setItem(slot, item);
        holder.action(slot, action);
    }

    // ------------------------------------------------------------------ 各按钮

    /** 个人信息:头像 + 血量、饥饿、等级、模式、延迟、在线时长等。 */
    private ItemStack profileItem(Player player) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta rawMeta = head.getItemMeta();
        if (rawMeta instanceof SkullMeta skullMeta) {
            skullMeta.setOwningPlayer(player);
            head.setItemMeta(skullMeta);
        }

        List<String> lore = new ArrayList<>();
        lore.add("&7这是你的个人信息。");
        lore.add("");
        lore.add(plugin.messages().format(player, "profile-uuid", "uuid", player.getUniqueId()));
        lore.add(plugin.messages().format(player, "profile-group", "group", PlayerInfo.permissionGroup(player)));
        lore.add(plugin.messages().format(player, "profile-gamemode", "gamemode", PlayerInfo.gameMode(player)));
        lore.add(plugin.messages().format(player, "profile-status", "status", PlayerInfo.status(player)));
        lore.add("");
        lore.add(plugin.messages().format(player, "profile-health",
                "health", PlayerInfo.health(player), "max", PlayerInfo.maxHealth(player)));
        lore.add(plugin.messages().format(player, "profile-food", "food", player.getFoodLevel()));
        lore.add(plugin.messages().format(player, "profile-level",
                "level", player.getLevel(),
                "exp", String.format(java.util.Locale.ROOT, "%.1f", player.getExp() * 100.0F) + "%"));
        lore.add("");
        lore.add(plugin.messages().format(player, "profile-ping", "ping", PlayerInfo.ping(player)));
        lore.add(plugin.messages().format(player, "profile-playtime", "playtime", PlayerInfo.playtime(player)));
        lore.add(plugin.messages().format(player, "profile-first-played", "first", PlayerInfo.firstPlayed(player)));
        lore.add(plugin.messages().format(player, "profile-last-played", "last", PlayerInfo.lastPlayed(player)));
        String balance = PlayerInfo.balance(player);
        if (!"未安装经济插件".equals(balance)) {
            lore.add(plugin.messages().format(player, "profile-balance", "balance", balance));
        }

        return named(player, head, "&b" + player.getName(), lore);
    }

    /** 坐标:世界、精确坐标、方块、区块、朝向、生物群系、距出生点距离。 */
    private ItemStack coordsItem(Player player) {
        Location location = player.getLocation();
        List<String> lore = new ArrayList<>();
        lore.add("&7你的实时位置信息。");
        lore.add("");
        lore.add(plugin.messages().format(player, "coords-line-world", "world", PlayerInfo.worldName(location.getWorld())));
        lore.add(plugin.messages().format(player, "coords-line-xyz", "x", fmt(location.getX()),
                "y", fmt(location.getY()), "z", fmt(location.getZ())));
        lore.add(plugin.messages().format(player, "coords-line-block", "x", location.getBlockX(),
                "y", location.getBlockY(), "z", location.getBlockZ()));
        lore.add(plugin.messages().format(player, "coords-line-chunk", "x", location.getBlockX() >> 4,
                "z", location.getBlockZ() >> 4));
        lore.add(plugin.messages().format(player, "coords-line-yaw",
                "facing", PlayerInfo.facing(location),
                "yaw", fmt(location.getYaw()),
                "pitch", fmt(location.getPitch())));
        lore.add(plugin.messages().format(player, "coords-line-biome", "biome", PlayerInfo.biome(location)));
        lore.add(plugin.messages().format(player, "coords-line-distance",
                "distance", PlayerInfo.spawnDistance(location)));
        lore.add("");
        lore.add("&e点击在聊天栏显示(可点击复制)");

        return named(player, new ItemStack(icon("gui.icons.coords", Material.COMPASS)),
                "&b我的坐标", lore);
    }

    /** ServerInfo 入口。 */
    private ItemStack serverItem(Player player) {
        PluginHook hook = plugin.serverInfoHook();
        Material material = icon("gui.icons.server", Material.KNOWLEDGE_BOOK);
        List<String> lore = new ArrayList<>();

        boolean usable = hook.available() && hook.canUse(player);
        if (usable) {
            lore.add("&7查看服务器状态、TPS、内存、");
            lore.add("&7硬件、世界、玩家与插件信息。");
            lore.add("");
            lore.add("&7打开的是 &fServerInfo &7的箱子菜单,");
            lore.add("&7可逐级查看详细内容。");
            lore.add("");
            lore.add("&e点击打开");
        } else {
            material = Material.GRAY_DYE;
            lore.add("&7服务器信息查询。");
            lore.add("");
            lore.add(hook.unavailableReason(player));
            lore.add("");
            lore.add("&c暂不可用");
        }
        return named(player, new ItemStack(material), "&b服务器信息", lore);
    }

    /** CraftGuide 入口。 */
    private ItemStack recipesItem(Player player) {
        PluginHook hook = plugin.craftGuideHook();
        Material material = icon("gui.icons.recipes", Material.CRAFTING_TABLE);
        List<String> lore = new ArrayList<>();

        boolean usable = hook.available() && hook.canUse(player);
        if (usable) {
            lore.add("&7浏览全部可合成物品的配方,");
            lore.add("&7支持按名称搜索。");
            lore.add("");
            lore.add("&7打开的是 &fCraftGuide &7的箱子菜单,");
            lore.add("&7点击物品即可查看摆放方式。");
            lore.add("");
            lore.add("&e点击打开");
        } else {
            material = Material.GRAY_DYE;
            lore.add("&7合成配方查询。");
            lore.add("");
            lore.add(hook.unavailableReason(player));
            lore.add("");
            lore.add("&c暂不可用");
        }
        return named(player, new ItemStack(material), "&b合成配方查询", lore);
    }

    /** 传送入口(集成 SimpleTpa)。 */
    private ItemStack tpaItem(Player player) {
        PluginHook hook = plugin.tpaHook();
        Material material = icon("gui.icons.tpa", Material.ENDER_PEARL);
        List<String> lore = new ArrayList<>();

        boolean usable = hook.available() && hook.canUse(player);
        if (usable) {
            int pending = plugin.tpaHook().incomingCount(player);
            lore.add("&7请求传送到别人身边、");
            lore.add("&7邀请别人过来、返回上一地点。");
            lore.add("");
            if (pending > 0) {
                lore.add(Text.color(player, "&6有 &f{} &6个待处理请求。", pending));
            } else {
                lore.add("&7当前没有待处理请求。");
            }
            boolean enabled = plugin.tpaHook().tpaEnabled(player);
            lore.add("&7接受请求 &8» " + (enabled ? Text.color(player, "&a开启")
                    : Text.color(player, "&c关闭")));
            lore.add("");
            lore.add("&8对应 &f/tpa &8· &f/tpahere &8· &f/back");
            lore.add("");
            lore.add("&e点击打开");
        } else {
            material = Material.GRAY_DYE;
            lore.add("&7玩家传送与请求管理。");
            lore.add("");
            lore.add(hook.unavailableReason(player));
            lore.add("");
            lore.add("&c暂不可用");
        }
        return named(player, new ItemStack(material), "&b传送", lore);
    }

    /** 家园入口(集成 SimpleHomes)。 */
    private ItemStack homesItem(Player player) {
        PluginHook hook = plugin.homesHook();
        Material material = icon("gui.icons.homes", Material.RED_BED);
        List<String> lore = new ArrayList<>();

        boolean usable = hook.available() && hook.canUse(player);
        if (usable) {
            int count = plugin.homesHook().homeCount(player);
            int max = plugin.homesHook().maxHomes(player);
            lore.add("&7列出你的家园,一键传送过去,");
            lore.add("&7也可以把当前位置存成新家园。");
            lore.add("");
            if (max < 0) {
                lore.add(Text.color(player, "&7已有家园 &f{} &7个 &8(无上限)", count));
            } else {
                lore.add(Text.color(player, "&7已有家园 &f{} &7/ &f{} &7个", count, max));
            }
            lore.add("");
            lore.add("&8对应 &f/home &8· &f/sethome &8· &f/delhome");
            lore.add("");
            lore.add("&e点击打开");
        } else {
            material = Material.GRAY_DYE;
            lore.add("&7家园列表与传送。");
            lore.add("");
            lore.add(hook.unavailableReason(player));
            lore.add("");
            lore.add("&c暂不可用");
        }
        return named(player, new ItemStack(material), "&b我的家园", lore);
    }

    /** 清理与性能入口(集成 EntityCleaner)。 */
    private ItemStack cleanerItem(Player player) {
        PluginHook hook = plugin.cleanerHook();
        Material material = icon("gui.icons.cleaner", Material.NETHER_STAR);
        List<String> lore = new ArrayList<>();

        boolean usable = hook.available() && hook.canUse(player);
        if (usable) {
            com.minecraftwork.guide.hook.CleanerHook cleaner = plugin.cleanerHook();
            lore.add("&7查看服务器 TPS、内存与实体数量,");
            lore.add("&7一键清理掉落物与怪物,");
            lore.add("&7并释放服务器资源。");
            lore.add("");
            com.minecraftwork.guide.hook.CleanerHook.Stats stats = cleaner.stats();
            if (stats != null) {
                lore.add(Text.color(player, "&7TPS &8» {} &8| &7内存 &8» {}",
                        stats.tpsText(), stats.memoryText()));
                lore.add(Text.color(player, "&7实体 &8» {} &8| &7区块 &8» {}",
                        stats.entityText(), stats.chunkText()));
            } else {
                lore.add("&8(需要带性能监控的 EntityCleaner 版本)");
            }
            if (cleaner.isOptimizing()) {
                lore.add("");
                lore.add("&6资源优化正在进行中……");
            }
            lore.add("");
            lore.add("&8对应 &f/cleaner &8· &f/cleaner optimize");
            lore.add("");
            lore.add("&e点击打开");
        } else {
            material = Material.GRAY_DYE;
            lore.add("&7服务器清理与性能监控。");
            lore.add("");
            lore.add(hook.unavailableReason(player));
            lore.add("");
            lore.add("&c暂不可用");
        }
        return named(player, new ItemStack(material), "&b清理与性能", lore);
    }

    /** 结构定位入口(集成 StructureLocator)。 */
    private ItemStack locatorItem(Player player) {
        com.minecraftwork.guide.hook.StructureLocatorHook hook = plugin.structureLocatorHook();
        Material material = icon("gui.icons.locator", Material.COMPASS);
        List<String> lore = new ArrayList<>();

        boolean usable = hook.available() && hook.canUse(player);
        if (usable) {
            lore.add("&7按 &f维度 &7→ &f结构 &7→ &f变种 &7三级选择,");
            lore.add("&7定位最近的村庄、要塞、远古城市、末地城等。");
            lore.add("");
            int cost = hook.costLevels();
            lore.add(cost > 0
                    ? Text.color(player, "&7每次定位消耗 &f{} &7级经验", cost)
                    : Text.color(player, "&7每次定位不消耗经验"));
            lore.add("&7覆盖 &f3 &7个维度,含全部结构变种。");
            lore.add("");
            lore.add("&8对应 &f/slocate");
            lore.add("");
            lore.add("&e点击打开");
        } else {
            material = Material.GRAY_DYE;
            lore.add("&7结构定位器。");
            lore.add("");
            lore.add(hook.unavailableReason(player));
            lore.add("");
            lore.add("&c暂不可用");
        }
        return named(player, new ItemStack(material), "&b结构定位", lore);
    }

    /** 物品解锁区入口。 */
    private ItemStack unlockItem(Player player) {
        com.minecraftwork.guide.portable.PortableUnlock unlock = plugin.portable().unlock();
        List<String> lore = new ArrayList<>();
        lore.add("&7Guide 管理的配方要先在这里解锁,");
        lore.add("&7没解锁的配方在合成台合不出成品。");
        lore.add("");
        lore.add(Text.color(player, "&7每次解锁: &f{} &7级经验", unlock.costLevels()));
        lore.add(Text.color(player, "&7你的等级: &f{}", player.getLevel()));
        lore.add(Text.color(player, "&7已解锁: &f{} &7/ &f7", unlock.unlockedCount(player)));
        if (unlock.isAdmin(player)) {
            lore.add("&6管理员 &8» &e不受限制");
        }
        lore.add("");
        lore.add("&e点击打开");

        return named(player, new ItemStack(icon("gui.icons.unlock", Material.EXPERIENCE_BOTTLE)),
                "&b物品解锁", lore);
    }

    /** 经验商店入口。 */
    private ItemStack shopItem(Player player) {
        List<String> lore = new ArrayList<>();

        if (!player.hasPermission("guide.shop")) {
            lore.add("&7用经验点兑换原版生存物品。");
            lore.add("");
            lore.add("&7你没有 &fguide.shop &7权限");
            lore.add("");
            lore.add("&c暂不可用");
            return named(player, new ItemStack(Material.GRAY_DYE), "&b经验商店", lore);
        }

        lore.add("&7用经验点兑换 &f原版生存 &7能获得的物品。");
        lore.add("&7100 ～ 5000 点,按稀有度分档。");
        lore.add("");
        lore.add(Text.color(player, "&7你的经验: &f{} &7点 &8(约 {} 级)",
                player.getTotalExperience(), player.getLevel()));
        lore.add(Text.color(player, "&7价格重置: &f{}",
                com.minecraftwork.guide.shop.ShopService.formatDuration(player,
                        plugin.shop().data().secondsUntilReset())));
        if (plugin.shop().isFreeFor(player)) {
            lore.add("&6管理员创造模式 &8» &a免费直接拿");
        } else if (plugin.shop().isHalfPriceFor(player)) {
            lore.add("&6管理员生存 &8» &e价格减半");
        }
        lore.add("");
        lore.add("&8对应 &f/guide shop [关键词]");
        lore.add("");
        lore.add("&e点击打开");

        return named(player, new ItemStack(icon("gui.icons.shop", Material.EMERALD)),
                "&b经验商店", lore);
    }

    /** 使用教程入口。 */
    private ItemStack tutorialItem(Player player) {
        List<String> lore = new ArrayList<>();
        lore.add("&7把 Guide 的全部机制讲一遍:");
        lore.add("");
        lore.add("&8· &7铃铛、菜单、语言切换、指令速查");
        lore.add("&8· &7坐标、个人信息、服务器与配方查询");
        lore.add("&8· &7传送、家园、屏蔽名单");
        lore.add("&8· &7经验商店:权限、限购、价格、进度门");
        lore.add("&8· &7便携道具:工作台、垃圾桶、末影箱、背包");
        lore.add("&8· &7配方解锁与知识分区");
        lore.add("");

        com.minecraftwork.guide.tutorial.TutorialCatalog catalog = plugin.tutorial();
        if (catalog == null || catalog.total() == 0) {
            lore.add("&c教程数据未载入");
            return named(player, new ItemStack(Material.GRAY_DYE), "&b使用教程", lore);
        }
        lore.add(Text.color(player, "&7共 &f{} &7个分类、&f{} &7个条目", 
                catalog.categories().size(), catalog.total()));
        lore.add(Text.color(player, "&8对应 &f/guide tutorial"));
        lore.add("");
        lore.add("&e点击打开");

        return named(player, new ItemStack(icon("gui.icons.tutorial", Material.LECTERN)),
                "&b使用教程", lore);
    }

    /** 管理员区域入口;普通玩家看到的是灰掉的「您无相关权限」。 */
    private ItemStack adminItem(Player player) {
        boolean admin = com.minecraftwork.guide.admin.AdminMenu.isAdmin(player);
        if (!admin) {
            return named(player, new ItemStack(Material.GRAY_DYE), "&c管理员区域", List.of(
                    "&c您无相关权限。",
                    "",
                    "&8这里可以开关 Guide 的部分机制,",
                    "&8只有管理员能进。"));
        }
        List<String> lore = new ArrayList<>();
        lore.add("&7调整 Guide 的各项机制:");
        lore.add("");
        lore.add("&8· &7铃铛、界面、音效");
        lore.add("&8· &7便携道具与配方解锁");
        lore.add("&8· &7商店权限、价格、限购、任务、进度门");
        lore.add("&8· &7知识每页行数、特殊机制");
        lore.add("");
        lore.add("&8对应 &f/guide admin");
        lore.add("");
        lore.add("&e点击打开");
        return named(player, new ItemStack(icon("gui.icons.admin", Material.COMMAND_BLOCK)),
                "&b管理员区域", lore);
    }

    /** 铃铛领取/状态。 */
    private ItemStack bellItem(Player player) {
        boolean has = plugin.bellItem().hasBell(player);
        List<String> lore = new ArrayList<>();
        lore.add("&7手持便民铃铛 &f右键 &7即可");
        lore.add("&7随时打开这个菜单。");
        lore.add("");
        if (has) {
            lore.add("&a你已经有铃铛了。");
            lore.add("");
            lore.add("&7如果铃铛丢失,进服时会自动补发。");
        } else {
            lore.add("&e点击领取一枚便民铃铛。");
        }
        return named(player, plugin.bellItem().displayIcon(),
                has ? "&a便民铃铛(已拥有)" : "&6领取便民铃铛", lore);
    }

    /** 知识分区入口:游戏知识 + 现实知识。 */
    private ItemStack knowledgeItem(Player player) {
        int minecraft = plugin.knowledge().minecraftTopics().size();
        int blueArchive = plugin.knowledge().baEntries().size();
        int elements = plugin.knowledge().elements().size();
        int china = plugin.knowledge().chinaHistory().size();
        int world = plugin.knowledge().worldHistory().size();
        int math = plugin.knowledge().mathTopics().size();
        int geography = plugin.knowledge().geographyTopics().size();

        List<String> lore = new ArrayList<>();
        lore.add("&7翻翻书,长点知识。");
        lore.add("");
        lore.add("&a游戏知识");
        if (minecraft + blueArchive > 0) {
            if (minecraft > 0) {
                lore.add(Text.color(player, "&8· &7Minecraft 攻略 &f{} &7个专题", minecraft));
            }
            if (blueArchive > 0) {
                lore.add(Text.color(player, "&8· &7蔚蓝档案资料 &f{} &7条", blueArchive));
            }
        } else {
            lore.add("&8· &7数据未载入");
        }
        lore.add("");
        lore.add("&b现实知识");
        if (elements > 0) {
            lore.add(Text.color(player, "&8· &7元素周期表 &f{} &7种元素", elements));
        }
        if (math > 0) {
            lore.add(Text.color(player, "&8· &7数学公式与题型 &f{} &7个知识点", math));
        }
        if (geography > 0) {
            lore.add(Text.color(player, "&8· &7地理知识 &f{} &7个知识点", geography));
        }
        if (china + world > 0) {
            lore.add(Text.color(player, "&8· &7世界历史 中国 &f{} &7/ 世界 &f{} &7个专题",
                    china, world));
        }
        if (elements + math + geography + china + world == 0) {
            lore.add("&8· &7数据未载入");
        }
        lore.add("");
        lore.add("&e点击进入知识分区");

        return named(player, new ItemStack(icon("gui.icons.knowledge", Material.BOOKSHELF)),
                "&b知识分区", lore);
    }

    /** 帮助。 */
    private ItemStack helpItem(Player player) {
        List<String> lore = new ArrayList<>();
        lore.add("&7指令一览:");
        lore.add("&f/guide &7- 打开本菜单");
        lore.add("&f/guide bell &7- 领取便民铃铛");
        lore.add("&f/guide coords &7- 查看坐标");
        lore.add("&f/guide knowledge &7- 知识分区");
        lore.add("&f/guide tpa &7- 传送菜单(SimpleTpa)");
        lore.add("&f/guide homes &7- 我的家园(SimpleHomes)");
        lore.add("&f/guide mc &7- Minecraft 攻略");
        lore.add("&f/guide ba &7- 蔚蓝档案资料");
        lore.add("&f/guide math &7- 数学公式与题型");
        lore.add("&f/guide geography &7- 地理知识");
        lore.add("&f/guide page &7- 翻页/结束阅读");
        lore.add("");
        lore.add("&7也可靠 &f手持铃铛右键 &7打开。");
        lore.add("");
        lore.add("&e点击查看详细帮助");
        return named(player, new ItemStack(icon("gui.icons.help", Material.PAPER)),
                "&b使用帮助", lore);
    }

    // ------------------------------------------------------------------ 动作辅助

    /** 尝试打开被集成插件的菜单;失败时给玩家友好提示。 */
    private void tryOpen(Player player, PluginHook hook) {
        if (!hook.available()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c未安装 &f{} &c插件,该功能不可用。", hook.pluginName()));
            return;
        }
        if (!hook.canUse(player)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + "&c" + Text.replace(hook.unavailableReason(player), "&7", "&c"));
            return;
        }
        if (!hook.open(player)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c打开 &f{} &c菜单失败,请查看服务器控制台日志。",
                    hook.pluginName()));
        }
    }

    /** 在聊天栏发送坐标(第一行可点击复制)。 */
    public void sendCoords(Player player) {
        Location location = player.getLocation();
        String copy = location.getBlockX() + " " + location.getBlockY() + " " + location.getBlockZ();

        plugin.messages().sendRaw(player, Text.replace(
                plugin.messages().raw("coords-header"), "player", player.getName()));
        player.sendMessage(Text.component("  " + plugin.messages().format(player,
                "coords-line-world", "world", PlayerInfo.worldName(location.getWorld()))));
        // 坐标行做成可点击复制
        player.sendMessage(Text.copyable("  " + plugin.messages().format(player, "coords-line-xyz",
                "x", fmt(location.getX()), "y", fmt(location.getY()), "z", fmt(location.getZ())), copy));
        player.sendMessage(Text.component("  " + plugin.messages().format(player, "coords-line-block",
                "x", location.getBlockX(), "y", location.getBlockY(), "z", location.getBlockZ())));
        player.sendMessage(Text.component("  " + plugin.messages().format(player, "coords-line-chunk",
                "x", location.getBlockX() >> 4, "z", location.getBlockZ() >> 4)));
        player.sendMessage(Text.component("  " + plugin.messages().format(player, "coords-line-yaw",
                "facing", PlayerInfo.facing(location),
                "yaw", fmt(location.getYaw()), "pitch", fmt(location.getPitch()))));
        player.sendMessage(Text.component("  " + plugin.messages().format(player, "coords-line-biome",
                "biome", PlayerInfo.biome(location))));
        player.sendMessage(Text.component("  " + plugin.messages().format(player, "coords-line-distance",
                "distance", PlayerInfo.spawnDistance(location))));
        player.sendMessage(Text.component(plugin.lang().get(player,
                plugin.messages().raw("coords-line-footer"))));
        player.sendMessage(Text.component(Text.replace(
                plugin.lang().get(player, plugin.messages().raw("coords-copied")), "value", copy)));
    }

    /** 在聊天栏发送帮助。 */
    public void sendHelp(Player player) {
        plugin.messages().sendRaw(player, "&8&m--------&r &bGuide 使用帮助 &8&m--------");
        plugin.messages().sendRaw(player, "  &f/guide &7- 打开便民菜单");
        plugin.messages().sendRaw(player, "  &f/guide bell &7- 领取便民铃铛(右键打开菜单)");
        plugin.messages().sendRaw(player, "  &f/guide coords &7- 查看自己的坐标与信息");
        plugin.messages().sendRaw(player, "  &f/guide knowledge &7- 打开知识分区");
        plugin.messages().sendRaw(player, "  &f/guide tutorial &7- 使用教程(全部机制)");;
        plugin.messages().sendRaw(player, "  &f/guide tpa &7- 传送菜单(请求/接受/返回/屏蔽)");
        plugin.messages().sendRaw(player, "  &f/guide homes &7- 我的家园(列表/传送/设置/删除)");
        plugin.messages().sendRaw(player, "  &f/guide cleaner &7- 服务器清理与性能(集成 EntityCleaner)");
        plugin.messages().sendRaw(player, "  &f/guide element <序数> &7- 直接查元素");
        plugin.messages().sendRaw(player, "  &f/guide mc [分类] &7- Minecraft 攻略与基础信息");
        plugin.messages().sendRaw(player, "  &f/guide ba [板块] &7- 蔚蓝档案剧情与角色资料");
        plugin.messages().sendRaw(player, "  &f/guide math [学段] &7- 数学公式与经典题型");
        plugin.messages().sendRaw(player, "  &f/guide geography [学段] &7- 地理基础知识与公式");
        plugin.messages().sendRaw(player, "  &f/guide history &7- 打开世界历史");
        plugin.messages().sendRaw(player, "  &f/guide page <页> &7- 阅读翻页");
        plugin.messages().sendRaw(player, "  &f/guide page stop &7- 结束阅读");
        plugin.messages().sendRaw(player, "  &f/guide menu &7- 打开便民菜单");
        if (player.hasPermission("guide.bell.others")) {
            plugin.messages().sendRaw(player, "  &f/guide bell <玩家> &7- 给他人发放铃铛");
        }
        if (player.hasPermission("guide.coords.others")) {
            plugin.messages().sendRaw(player, "  &f/guide coords <玩家> &7- 查看他人坐标");
        }
        if (player.hasPermission("guide.reload")) {
            plugin.messages().sendRaw(player, "  &f/guide reload &7- 重载配置");
        }
        plugin.messages().sendRaw(player, "&8&m----------------------------------------");
    }

    // ------------------------------------------------------------------ 组件

    private Material icon(String path, Material fallback) {
        Material material = Material.matchMaterial(plugin.setting(path, fallback.name()));
        if (material == null || !material.isItem()) {
            return fallback;
        }
        return material;
    }

    private static String fmt(double value) {
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    /**
     * 构建一个带名字与 lore 的物品。
     *
     * <p>文本统一走 {@link Text#color},把 {@code &} 代码翻译成 {@code §} ——
     * {@code setDisplayName}/{@code setLore} 不会自动翻译,不转会显示成字面量。</p>
     *
     * <p>{@code player} 用于按这名玩家自己的语言渲染;传 {@code null} 时用服务器默认语言。</p>
     */
    private static ItemStack named(Player player, ItemStack item, String name, List<String> lore) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.setDisplayName(Text.color(player, name));
        meta.setLore(Text.color(player, lore));
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack simple(Player player, Material material, String name, List<String> lore) {
        return named(player, new ItemStack(material), name, lore);
    }

    /** 供监听器使用的组件类型常量。 */
    public static Component title(String raw) {
        return Text.component(raw);
    }
}
