package com.minecraftwork.guide.command;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.portable.PortableType;
import com.minecraftwork.guide.util.PlayerInfo;
import com.minecraftwork.guide.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * {@code /guide} 主体指令。
 *
 * <pre>
 *   /guide              打开便民菜单
 *   /guide menu         打开便民菜单
 *   /guide bell [玩家]  领取便民铃铛 / 给他人发放
 *   /guide coords [玩家] 查看坐标与个人信息
 *   /guide help         使用帮助
 *   /guide reload       重载配置
 * </pre>
 */
public final class GuideCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of(
            "menu", "bell", "coords", "knowledge", "game", "mc", "ba",
            "element", "math", "geography",
            "history", "tpa", "homes", "cleaner", "shop", "portable", "tutorial", "admin", "lang", "page", "help", "reload");

    private final GuidePlugin plugin;

    public GuideCommand(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("guide.use")) {
            plugin.messages().noPermission(sender);
            return true;
        }

        if (args.length == 0) {
            return openMenu(sender);
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "menu", "gui", "open", "m" -> {
                return openMenu(sender);
            }
            case "bell", "lingdang", "铃铛" -> {
                return bell(sender, args);
            }
            case "coords", "coord", "pos", "where", "坐标" -> {
                return coords(sender, args);
            }
            case "knowledge", "know", "知识", "zsp", "periodic" -> {
                return knowledge(sender);
            }
            case "tutorial", "tut", "教程", "jiaocheng" -> {
                return tutorial(sender);
            }
            case "admin", "管理", "guanli" -> {
                return admin(sender);
            }
            case "game", "youxi", "游戏", "gameknowledge" -> {
                return game(sender);
            }
            case "mc", "minecraft", "攻略" -> {
                return minecraft(sender, args);
            }
            case "ba", "bluearchive", "蔚蓝档案", "档案" -> {
                return blueArchive(sender, args);
            }
            case "element", "elem", "元素" -> {
                return element(sender, args);
            }
            case "history", "hist", "历史" -> {
                return history(sender, args);
            }
            case "math", "maths", "数学", "formula", "公式" -> {
                return math(sender, args);
            }
            case "geography", "geo", "地理" -> {
                return geography(sender, args);
            }
            case "tpa", "teleport", "传送", "chuan" -> {
                return tpa(sender);
            }
            case "homes", "home", "家园", "jiayuan" -> {
                return homes(sender);
            }
            case "cleaner", "clean", "qingli", "清理", "优化", "perf" -> {
                return cleaner(sender, args);
            }
            case "shop", "store", "shangdian", "商店", "兑换", "经验商店" -> {
                return shop(sender, args);
            }
            case "portable", "biaoxie", "便携", "随身" -> {
                return portable(sender, args);
            }
            case "lang", "language", "语言", "yuyan" -> {
                return language(sender, args);
            }
            case "page", "p", "翻页" -> {
                return page(sender, args);
            }
            case "help", "?", "h" -> {
                if (sender instanceof Player player) {
                    plugin.guideMenu().sendHelp(player);
                } else {
                    sendConsoleHelp(sender);
                }
                return true;
            }
            case "reload", "rl" -> {
                if (!sender.hasPermission("guide.reload")) {
                    plugin.messages().noPermission(sender);
                    return true;
                }
                plugin.reloadEverything();
                plugin.messages().send(sender, "reloaded");
                return true;
            }
            default -> {
                plugin.messages().send(sender, "unknown-subcommand", "input", args[0]);
                return true;
            }
        }
    }

    // ------------------------------------------------------------------ menu

    private boolean openMenu(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.menu")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (!plugin.menuEnabled()) {
            plugin.messages().send(player, "gui-disabled");
            return true;
        }
        plugin.openMenu(player);
        return true;
    }

    // ------------------------------------------------------------------ 传送 / 家园

    /** /guide tpa —— 打开传送菜单(集成 SimpleTpa)。 */
    private boolean tpa(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.tpa")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (!plugin.tpaHook().available()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c未安装 &fSimpleTpa &c插件,该功能不可用。"));
            return true;
        }
        plugin.tpaMenu().openHome(player);
        return true;
    }

    /** /guide homes —— 打开家园菜单(集成 SimpleHomes)。 */
    private boolean homes(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.homes")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (!plugin.homesHook().available()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c未安装 &fSimpleHomes &c插件,该功能不可用。"));
            return true;
        }
        plugin.homesMenu().openList(player, 0);
        return true;
    }

    /** /guide cleaner —— 打开清理与性能菜单(集成 EntityCleaner)。 */
    /** /guide shop [关键词] —— 打开经验商店。 */
    /** /guide lang <zh|en|both> —— 切换界面语言。 */
    private boolean language(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().sendRaw(sender, "&c该指令只能由玩家执行。");
            return true;
        }
        if (args.length < 2) {
            plugin.messages().sendRaw(player, Text.color(player,
                    "&7当前语言: &f{}", plugin.lang().languageOf(player)));
            plugin.messages().sendRaw(player, "&7用法: &f/guide lang <zh|en|both>");
            return true;
        }
        plugin.lang().setLanguage(player, args[1]);
        plugin.messages().sendRaw(player, Text.color(player,
                "&a语言已切换为 &f{}", plugin.lang().languageOf(player)));
        return true;
    }

    /** /guide portable <类型> [玩家] [数量] —— 发放便携道具(配方还没定,先靠指令拿)。 */
    private boolean portable(CommandSender sender, String[] args) {
        if (args.length < 2) {
            plugin.messages().sendRaw(sender, plugin.messages().prefix()
                    + Text.color(sender, "&7用法: &f/guide portable <crafting|trash|ender-chest|backpack-s|backpack-m|backpack-l|backpack-xl> [玩家] [数量]"));
            return true;
        }
        if (!sender.hasPermission("guide.portable.admin")) {
            plugin.messages().noPermission(sender);
            return true;
        }
        PortableType type = PortableType.byId(args[1]);
        if (type == null) {
            plugin.messages().sendRaw(sender, plugin.messages().prefix()
                    + Text.color(sender, "&c未知类型: &f{}", args[1]));
            return true;
        }

        Player target;
        if (args.length >= 3) {
            target = Bukkit.getPlayerExact(args[2]);
            if (target == null) {
                plugin.messages().sendRaw(sender, plugin.messages().prefix()
                        + Text.color(sender, "&c找不到在线玩家: &f{}", args[2]));
                return true;
            }
        } else if (sender instanceof Player self) {
            target = self;
        } else {
            plugin.messages().sendRaw(sender, plugin.messages().prefix()
                    + Text.color(sender, "&c控制台请指定玩家。"));
            return true;
        }

        int amount = 1;
        if (args.length >= 4) {
            try {
                amount = Integer.parseInt(args[3]);
            } catch (NumberFormatException ignored) {
                amount = 1;
            }
        }
        amount = Math.max(1, Math.min(64, amount));

        for (int index = 0; index < amount; index++) {
            org.bukkit.inventory.ItemStack stack = plugin.portable().item().create(type);
            if (!target.getInventory().addItem(stack).isEmpty()) {
                target.getWorld().dropItemNaturally(target.getLocation(), stack);
            }
        }
        plugin.messages().sendRaw(sender, plugin.messages().prefix()
                + Text.color(sender, "&a已发放 &f{} &a个 &f{} &a给 &f{}&a。",
                amount, type.displayName(), target.getName()));
        return true;
    }

    private boolean shop(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().sendRaw(sender, plugin.messages().prefix()
                    + Text.color(sender, "&c该指令只能由玩家执行。"));
            return true;
        }
        if (!player.hasPermission("guide.shop")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (args.length >= 2 && (args[1].equalsIgnoreCase("buy")
                || args[1].equalsIgnoreCase("license")
                || args[1].equals("购买") || args[1].equals("权限"))) {
            plugin.shop().buyLicense(player);
            return true;
        }
        if (args.length >= 2 && (args[1].equalsIgnoreCase("pay")
                || args[1].equalsIgnoreCase("unlock")
                || args[1].equals("解锁"))) {
            plugin.shop().buyAccess(player);
            return true;
        }
        StringBuilder keyword = new StringBuilder();
        for (int index = 1; index < args.length; index++) {
            if (keyword.length() > 0) {
                keyword.append(' ');
            }
            keyword.append(args[index]);
        }
        if (keyword.length() > 0) {
            plugin.shopMenu().openSearch(player, keyword.toString());
        } else {
            plugin.shopMenu().openCategories(player);
        }
        return true;
    }

    private boolean cleaner(CommandSender sender, String[] args) {
        if (!sender.hasPermission("guide.cleaner")) {
            plugin.messages().noPermission(sender);
            return true;
        }
        if (!plugin.cleanerHook().available()) {
            plugin.messages().sendRaw(sender, plugin.messages().prefix()
                    + Text.color(sender, "&c未安装 &fEntityCleaner &c插件,该功能不可用。"));
            return true;
        }

        // /guide cleaner perf|optimize|preview|cats —— 直接转发给 /cleaner
        if (args.length >= 2) {
            String action = args[1].toLowerCase(Locale.ROOT);
            boolean optimizeAction = action.equals("perf") || action.equals("tps")
                    || action.equals("性能") || action.equals("optimize")
                    || action.equals("opt") || action.equals("优化")
                    || action.equals("memory") || action.equals("mem") || action.equals("gc")
                    || action.equals("内存") || action.equals("释放");
            if (optimizeAction && !sender.hasPermission("cleaner.optimize") && !sender.isOp()) {
                plugin.messages().noPermission(sender);
                return true;
            }
            if (action.equals("perf") || action.equals("tps") || action.equals("性能")) {
                dispatchCleaner(sender, "perf");
                return true;
            }
            if (action.equals("cats") || action.equals("categories") || action.equals("分类")) {
                dispatchCleaner(sender, "cats");
                return true;
            }
            if (action.equals("preview") || action.equals("预览")) {
                dispatchCleaner(sender, "preview");
                return true;
            }
            if (action.equals("optimize") || action.equals("opt") || action.equals("优化")) {
                dispatchCleaner(sender, "optimize");
                return true;
            }
            if (action.equals("memory") || action.equals("mem") || action.equals("gc")
                    || action.equals("内存") || action.equals("释放")) {
                // 第二个参数可以是 force,原样转发
                String extra = args.length >= 3 ? " " + args[2] : "";
                dispatchCleaner(sender, "memory" + extra);
                return true;
            }
        }

        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        plugin.cleanerMenu().open(player);
        return true;
    }

    /** 把 /guide cleaner <动作> 转发给 EntityCleaner。 */
    private void dispatchCleaner(CommandSender sender, String arguments) {
        if (sender instanceof Player player) {
            plugin.cleanerHook().dispatch(player, arguments);
        } else {
            plugin.cleanerHook().dispatchConsole(arguments);
        }
    }

    // ------------------------------------------------------------------ 知识分区

    /** /guide knowledge —— 打开知识分区首页。 */
    private boolean knowledge(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.knowledge")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (!plugin.knowledge().hasElements() && !plugin.knowledge().hasHistory()
                && !plugin.knowledge().hasMath() && !plugin.knowledge().hasGeography()
                && !plugin.knowledge().hasGame()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c知识数据未载入。"));
            return true;
        }
        plugin.openKnowledge(player);
        return true;
    }

    /** /guide tutorial —— 打开使用教程首页。 */
    private boolean tutorial(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.tutorial")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (plugin.tutorial() == null || plugin.tutorial().total() == 0) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c教程数据未载入。"));
            return true;
        }
        plugin.openTutorial(player);
        return true;
    }

    /** /guide admin —— 打开管理员区域。 */
    private boolean admin(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!com.minecraftwork.guide.admin.AdminMenu.isAdmin(player)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c您无相关权限。"));
            return true;
        }
        plugin.openAdmin(player);
        return true;
    }

    /** /guide game —— 打开游戏知识首页。 */
    private boolean game(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.knowledge")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (!plugin.knowledge().hasGame()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c游戏知识数据未载入。"));
            return true;
        }
        plugin.knowledgeMenu().openGameHome(player);
        return true;
    }

    /** /guide mc [分类|关键词] —— Minecraft 攻略。 */
    private boolean minecraft(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.knowledge")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (!plugin.knowledge().hasMinecraft()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&cMinecraft 攻略数据未载入。"));
            return true;
        }
        if (args.length < 2) {
            plugin.knowledgeMenu().openMinecraftHome(player);
            return true;
        }
        String query = args[1].trim();
        for (String category : plugin.knowledge().minecraftCategories()) {
            if (category.equalsIgnoreCase(query)) {
                plugin.knowledgeMenu().openMinecraftList(player, category, 0);
                return true;
            }
        }
        com.minecraftwork.guide.knowledge.GameEntry entry =
                plugin.knowledge().minecraftByQuery(query);
        if (entry == null) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c找不到专题 &f{}&c。可以输入分类名或专题标题。", query));
            return true;
        }
        plugin.knowledgeMenu().openMinecraftDetail(player, entry.id(), entry.category(), 0);
        return true;
    }

    /** /guide ba [板块|关键词] —— 蔚蓝档案资料。 */
    private boolean blueArchive(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.knowledge")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (!plugin.knowledge().hasBlueArchive()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c蔚蓝档案资料未载入。"));
            return true;
        }
        if (args.length < 2) {
            plugin.knowledgeMenu().openBaHome(player);
            return true;
        }
        String query = args[1].trim();
        for (String category : plugin.knowledge().baCategories()) {
            if (category.equalsIgnoreCase(query)) {
                plugin.knowledgeMenu().openBaList(player, category, 0);
                return true;
            }
        }
        com.minecraftwork.guide.knowledge.GameEntry entry = plugin.knowledge().baByQuery(query);
        if (entry == null) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c找不到条目 &f{}&c。可以输入板块名或标题。", query));
            return true;
        }
        plugin.knowledgeMenu().openBaDetail(player, entry.id(), entry.category(), 0);
        return true;
    }

    /** /guide element [序数|符号|名称] —— 直接打开元素详情。 */
    private boolean element(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.knowledge")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (args.length < 2) {
            // 没给参数就直接打开周期表
            plugin.knowledgeMenu().openPeriodic(player,
                    com.minecraftwork.guide.knowledge.PeriodicLayout.Page.MAIN_LEFT, 0);
            return true;
        }
        String query = args[1].trim();
        Integer number = resolveElement(query);
        if (number == null) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c找不到元素 &f{}&c。可以输入原子序数、符号或中文名。", query));
            return true;
        }
        plugin.knowledgeMenu().openElement(player, number);
        return true;
    }

    /** 把用户输入(序数/符号/中文名/英文名)解析成原子序数。 */
    private Integer resolveElement(String query) {
        // 先当数字
        try {
            int number = Integer.parseInt(query);
            if (plugin.knowledge().byNumber(number) != null) {
                return number;
            }
        } catch (NumberFormatException ignored) {
            // 不是数字,继续按符号/名字找
        }
        String lower = query.toLowerCase(Locale.ROOT);
        for (com.minecraftwork.guide.knowledge.Element element : plugin.knowledge().elements()) {
            if (element.symbol().equalsIgnoreCase(query)
                    || element.nameZh().equals(query)
                    || element.nameEn().toLowerCase(Locale.ROOT).equals(lower)) {
                return element.number();
            }
        }
        return null;
    }

    /** /guide history [cn|world] —— 打开历史分区。 */
    private boolean history(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.knowledge")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (args.length >= 2) {
            String which = args[1].toLowerCase(Locale.ROOT);
            if (which.equals("cn") || which.equals("china") || which.equals("中国")) {
                plugin.knowledgeMenu().openHistoryList(player, true, null, 0);
                return true;
            }
            if (which.equals("world") || which.equals("世界")) {
                plugin.knowledgeMenu().openHistoryList(player, false, null, 0);
                return true;
            }
            // 也支持直接按 id 打开某个条目
            com.minecraftwork.guide.knowledge.HistoryEntry entry =
                    plugin.knowledge().historyById(args[1]);
            if (entry != null) {
                boolean china = plugin.knowledge().chinaHistory().contains(entry);
                plugin.knowledgeMenu().openHistoryDetail(player, entry.id(), china, entry.era(), 0);
                return true;
            }
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c未知的历史分类 &f{}&c,可用: &fcn&c / &fworld&c。", args[1]));
            return true;
        }
        plugin.knowledgeMenu().openHistoryHome(player);
        return true;
    }

    /** /guide page <页数|next|prev|stop> —— 长文本阅读翻页。 */
    private boolean page(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (args.length < 2) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&7用法: &f/guide page <页数>&7,或 &fnext&7 / &fprev&7 / &fstop&7。"));
            return true;
        }
        String value = args[1].toLowerCase(Locale.ROOT);
        switch (value) {
            case "stop", "end", "exit", "结束" -> {
                plugin.pager().clear(player);
                plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&7已结束阅读。"));
                return true;
            }
            case "next", "n", "下一页" -> {
                if (!plugin.pager().next(player)) {
                    plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&7已经是最后一页了。"));
                }
                return true;
            }
            case "prev", "previous", "上一页" -> {
                if (!plugin.pager().previous(player)) {
                    plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&7已经是第一页了。"));
                }
                return true;
            }
            default -> {
                try {
                    int target = Integer.parseInt(value);
                    if (!plugin.pager().goTo(player, target - 1)) {
                        plugin.messages().sendRaw(player, plugin.messages().prefix()
                                + Text.color(player, "&7没有这一页,或你还没有开始阅读。"));
                    }
                } catch (NumberFormatException exception) {
                    plugin.messages().sendRaw(player, plugin.messages().prefix()
                            + Text.color(player, "&7用法: &f/guide page <页数>&7,或 &fnext&7 / &fprev&7 / &fstop&7。"));
                }
                return true;
            }
        }
    }

    /** /guide math [小学|初中|高中] —— 打开数学公式与题型。 */
    private boolean math(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.knowledge")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (!plugin.knowledge().hasMath()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c数学数据未载入。"));
            return true;
        }
        if (args.length >= 2) {
            String stage = normalizeStage(args[1]);
            if (stage != null) {
                plugin.knowledgeMenu().openMathList(player, stage, null, 0);
                return true;
            }
            // 也支持按标题关键词直接打开某个知识点
            com.minecraftwork.guide.knowledge.MathTopic topic =
                    plugin.knowledge().mathByQuery(args[1]);
            if (topic != null) {
                plugin.knowledgeMenu().openMathDetail(player, topic.id(), topic.stage(), null, 0);
                return true;
            }
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c找不到 &f{}&c,可用学段: &f小学&c / &f初中&c / &f高中&c。", args[1]));
            return true;
        }
        plugin.knowledgeMenu().openMathHome(player);
        return true;
    }

    /** /guide geography [初中|高中] —— 打开地理知识。 */
    private boolean geography(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.knowledge")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (!plugin.knowledge().hasGeography()) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, "&c地理数据未载入。"));
            return true;
        }
        if (args.length >= 2) {
            String stage = normalizeStage(args[1]);
            if (stage != null) {
                plugin.knowledgeMenu().openGeographyList(player, stage, null, 0);
                return true;
            }
            com.minecraftwork.guide.knowledge.GeographyEntry entry =
                    plugin.knowledge().geographyByQuery(args[1]);
            if (entry != null) {
                plugin.knowledgeMenu().openGeographyDetail(player, entry.id(), entry.stage(), null, 0);
                return true;
            }
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c找不到 &f{}&c,可用学段: &f初中&c / &f高中&c。", args[1]));
            return true;
        }
        plugin.knowledgeMenu().openGeographyHome(player);
        return true;
    }

    /** 把用户输入的学段写法统一成数据里的取值,不认识返回 null。 */
    private static String normalizeStage(String input) {
        String value = input.toLowerCase(Locale.ROOT);
        return switch (value) {
            case "小学", "primary", "xx" -> "小学";
            case "初中", "middle", "junior", "cz" -> "初中";
            case "高中", "high", "senior", "gz" -> "高中";
            default -> null;
        };
    }

    // ------------------------------------------------------------------ bell

    private boolean bell(CommandSender sender, String[] args) {
        // /guide bell <玩家>
        if (args.length >= 2) {
            if (!sender.hasPermission("guide.bell.others")) {
                plugin.messages().noPermission(sender);
                return true;
            }
            if (!(sender instanceof Player giver)) {
                // 控制台也可以发
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    plugin.messages().send(sender, "player-not-found", "player", args[1]);
                    return true;
                }
                plugin.bellItem().give(target, true);
                plugin.messages().send(sender, "bell-given-other", "player", target.getName());
                plugin.messages().send(target, "bell-received");
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                plugin.messages().send(giver, "player-not-found", "player", args[1]);
                return true;
            }
            plugin.bellItem().give(target, true);
            plugin.messages().send(giver, "bell-given-other", "player", target.getName());
            plugin.messages().send(target, "bell-received");
            return true;
        }

        // /guide bell —— 给自己
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.bell")) {
            plugin.messages().noPermission(player);
            return true;
        }
        if (plugin.bellItem().hasBell(player)) {
            plugin.messages().send(player, "bell-exists");
            return true;
        }
        plugin.bellItem().give(player, false);
        plugin.messages().send(player, "bell-given");
        return true;
    }

    // ------------------------------------------------------------------ coords

    private boolean coords(CommandSender sender, String[] args) {
        // 查看他人
        if (args.length >= 2) {
            if (!sender.hasPermission("guide.coords.others")) {
                plugin.messages().noPermission(sender);
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                plugin.messages().send(sender, "player-not-found", "player", args[1]);
                return true;
            }
            sendCoordsTo(sender, target);
            return true;
        }

        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, "player-only");
            return true;
        }
        if (!player.hasPermission("guide.coords")) {
            plugin.messages().noPermission(player);
            return true;
        }
        sendCoordsTo(player, player);
        return true;
    }

    /** 把 target 的坐标与信息发给 receiver(全部按 receiver 自己的语言渲染)。 */
    private void sendCoordsTo(CommandSender receiver, Player target) {
        Location location = target.getLocation();
        String copy = location.getBlockX() + " " + location.getBlockY() + " " + location.getBlockZ();
        String localised = plugin.lang().get(receiver, plugin.messages().raw("coords-header"));

        plugin.messages().sendRaw(receiver, Text.replace(localised, "player", target.getName()));
        plugin.messages().sendRaw(receiver, "  " + plugin.messages().format(receiver,
                "coords-line-world", "world", PlayerInfo.worldName(location.getWorld())));
        receiver.sendMessage(Text.copyable("  " + plugin.messages().format(receiver, "coords-line-xyz",
                "x", fmt(location.getX()), "y", fmt(location.getY()), "z", fmt(location.getZ())), copy));
        plugin.messages().sendRaw(receiver, "  " + plugin.messages().format(receiver, "coords-line-block",
                "x", location.getBlockX(), "y", location.getBlockY(), "z", location.getBlockZ()));
        plugin.messages().sendRaw(receiver, "  " + plugin.messages().format(receiver, "coords-line-chunk",
                "x", location.getBlockX() >> 4, "z", location.getBlockZ() >> 4));
        plugin.messages().sendRaw(receiver, "  " + plugin.messages().format(receiver, "coords-line-yaw",
                "facing", PlayerInfo.facing(location),
                "yaw", fmt(location.getYaw()), "pitch", fmt(location.getPitch())));
        plugin.messages().sendRaw(receiver, "  " + plugin.messages().format(receiver, "coords-line-biome",
                "biome", PlayerInfo.biome(location)));
        plugin.messages().sendRaw(receiver, "  " + plugin.messages().format(receiver, "coords-line-distance",
                "distance", PlayerInfo.spawnDistance(location)));
        if (target != receiver) {
            plugin.messages().sendRaw(receiver, "  " + plugin.messages().format(receiver, "profile-health",
                    "health", PlayerInfo.health(target), "max", PlayerInfo.maxHealth(target)));
            plugin.messages().sendRaw(receiver, "  " + plugin.messages().format(receiver, "profile-status",
                    "status", PlayerInfo.status(target)));
        }
        plugin.messages().sendRaw(receiver, "  " + plugin.messages().format(receiver, "coords-line-footer"));
        plugin.messages().sendRaw(receiver, Text.replace(
                plugin.lang().get(receiver, plugin.messages().raw("coords-copied")), "value", copy));
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private void sendConsoleHelp(CommandSender sender) {
        plugin.messages().sendRaw(sender, "&8&m--------&r &bGuide 使用帮助 &8&m--------");
        plugin.messages().sendRaw(sender, "  " + Text.color(sender,
                "&f/guide tutorial &7- 使用教程(全部机制与物品说明)"));
        plugin.messages().sendRaw(sender, "  " + Text.color(sender,
                "&f/guide coords <玩家> &7- 查看玩家坐标与信息"));
        plugin.messages().sendRaw(sender, "  " + Text.color(sender,
                "&f/guide bell <玩家> &7- 给玩家发放便民铃铛"));
        plugin.messages().sendRaw(sender, "  " + Text.color(sender,
                "&f/guide math <小学|初中|高中> &7- 数学公式与题型"));
        plugin.messages().sendRaw(sender, "  " + Text.color(sender,
                "&f/guide geography <初中|高中> &7- 地理知识与公式"));
        plugin.messages().sendRaw(sender, "  " + Text.color(sender,
                "&f/guide mc <分类|关键词> &7- Minecraft 攻略"));
        plugin.messages().sendRaw(sender, "  " + Text.color(sender,
                "&f/guide ba <板块|关键词> &7- 蔚蓝档案资料"));
        plugin.messages().sendRaw(sender, "  " + Text.color(sender,
                "&f/guide tpa &7- 传送菜单(玩家用,集成 SimpleTpa)"));
        plugin.messages().sendRaw(sender, "  " + Text.color(sender,
                "&f/guide homes &7- 家园菜单(玩家用,集成 SimpleHomes)"));
        plugin.messages().sendRaw(sender, "  " + Text.color(sender,
                "&f/guide cleaner &7- 清理与性能菜单(玩家用,集成 EntityCleaner)"));
        plugin.messages().sendRaw(sender, "  " + Text.color(sender,
                "&f/guide cleaner memory &7- 释放内存(卸载无人世界 + 按需 GC)"));
        plugin.messages().sendRaw(sender, "  " + Text.color(sender,
                "&f/guide reload &7- 重载配置"));
        plugin.messages().sendRaw(sender, "&8&m----------------------------------------");
    }

    // ------------------------------------------------------------------ Tab

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("guide.use")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (String sub : SUBCOMMANDS) {
                if (!sub.startsWith(prefix)) {
                    continue;
                }
                if (sub.equals("reload") && !sender.hasPermission("guide.reload")) {
                    continue;
                }
                out.add(sub);
            }
            return out;
        }

        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);

            // /guide element <序数|符号|名称>
            if (sub.equals("element") || sub.equals("elem")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                for (com.minecraftwork.guide.knowledge.Element element : plugin.knowledge().elements()) {
                    String number = String.valueOf(element.number());
                    if (number.startsWith(prefix)
                            || element.symbol().toLowerCase(Locale.ROOT).startsWith(prefix)
                            || element.nameZh().startsWith(args[1])) {
                        out.add(number);
                    }
                    if (out.size() >= 40) {
                        break;
                    }
                }
                return out;
            }

            // /guide math <小学|初中|高中>
            if (sub.equals("math") || sub.equals("maths")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                for (String option : List.of("小学", "初中", "高中")) {
                    if (option.startsWith(args[1]) || option.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(option);
                    }
                }
                return out;
            }

            // /guide geography <初中|高中>
            if (sub.equals("geography") || sub.equals("geo")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                for (String option : List.of("初中", "高中")) {
                    if (option.startsWith(args[1]) || option.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(option);
                    }
                }
                return out;
            }

            // /guide mc <分类>
            if (sub.equals("mc") || sub.equals("minecraft")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                for (String category : plugin.knowledge().minecraftCategories()) {
                    if (category.startsWith(args[1])
                            || category.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(category);
                    }
                }
                return out;
            }

            // /guide ba <板块>
            if (sub.equals("ba") || sub.equals("bluearchive")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                for (String category : plugin.knowledge().baCategories()) {
                    if (category.startsWith(args[1])
                            || category.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(category);
                    }
                }
                return out;
            }

            // /guide history <cn|world>
            if (sub.equals("history") || sub.equals("hist")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                for (String option : List.of("cn", "world")) {
                    if (option.startsWith(prefix)) {
                        out.add(option);
                    }
                }
                return out;
            }

            // /guide page <next|prev|stop>
            if (sub.equals("page") || sub.equals("p")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                for (String option : List.of("next", "prev", "stop")) {
                    if (option.startsWith(prefix)) {
                        out.add(option);
                    }
                }
                return out;
            }

            // /guide cleaner <动作>
            if (sub.equals("cleaner") || sub.equals("clean") || sub.equals("清理")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                for (String option : List.of("open", "perf", "optimize", "memory", "preview", "cats")) {
                    if (option.startsWith(prefix)) {
                        out.add(option);
                    }
                }
                return out;
            }

            boolean wantsPlayers =
                    ((sub.equals("bell") && sender.hasPermission("guide.bell.others"))
                            || (sub.equals("coords") && sender.hasPermission("guide.coords.others")));
            if (!wantsPlayers) {
                return Collections.emptyList();
            }
            String prefix = args[1].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    out.add(online.getName());
                }
            }
            Collections.sort(out);
            return out;
        }
        return Collections.emptyList();
    }
}
