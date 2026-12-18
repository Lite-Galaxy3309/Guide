package com.minecraftwork.guide;

import com.minecraftwork.guide.command.GuideCommand;
import com.minecraftwork.guide.gui.CleanerMenu;
import com.minecraftwork.guide.gui.GuideHolder;
import com.minecraftwork.guide.gui.GuideMenu;
import com.minecraftwork.guide.gui.HomesMenu;
import com.minecraftwork.guide.gui.KnowledgeMenu;
import com.minecraftwork.guide.gui.MenuListener;
import com.minecraftwork.guide.gui.TpaMenu;
import com.minecraftwork.guide.hook.CleanerHook;
import com.minecraftwork.guide.hook.CraftGuideHook;
import com.minecraftwork.guide.hook.PluginHook;
import com.minecraftwork.guide.hook.ServerInfoHook;
import com.minecraftwork.guide.hook.SimpleHomesHook;
import com.minecraftwork.guide.hook.SimpleTpaHook;
import com.minecraftwork.guide.hook.StructureLocatorHook;
import com.minecraftwork.guide.item.BellItem;
import com.minecraftwork.guide.item.ArmorElytraItem;
import com.minecraftwork.guide.item.ArmorElytraListener;
import com.minecraftwork.guide.item.ArmorElytraRecipe;
import com.minecraftwork.guide.item.SpecialTools;
import com.minecraftwork.guide.item.BellListener;
import com.minecraftwork.guide.knowledge.ChatPager;
import com.minecraftwork.guide.knowledge.KnowledgeLoader;
import com.minecraftwork.guide.portable.PortableManager;
import com.minecraftwork.guide.util.Lang;
import com.minecraftwork.guide.shop.ProgressListener;
import com.minecraftwork.guide.shop.QuestListener;
import com.minecraftwork.guide.shop.ShopListener;
import com.minecraftwork.guide.shop.ShopMenu;
import com.minecraftwork.guide.shop.ShopService;
import com.minecraftwork.guide.util.Messages;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Guide 主类 —— 便民菜单。
 *
 * <p>主体指令 {@code /guide}。玩家用 {@code /guide bell} 领取一枚带特殊 NBT
 * (PersistentDataContainer)的铃铛,手持右键即可打开便民菜单。菜单里集中了:</p>
 * <ul>
 *   <li>个人坐标与信息(世界、精确坐标、区块、朝向、生物群系、血量、延迟等)</li>
 *   <li>服务器信息 —— 反射打开 ServerInfo 的箱子菜单(管理员可见完整内容)</li>
 *   <li>合成配方查询 —— 反射打开 CraftGuide 的箱子菜单</li>
 * </ul>
 */
public final class GuidePlugin extends JavaPlugin {

    private Messages messages;
    private BellItem bellItem;
    private ArmorElytraItem armorElytra;
    private ArmorElytraListener armorElytraListener;
    private ArmorElytraRecipe armorElytraRecipe;
    private SpecialTools specialTools;
    private GuideMenu guideMenu;
    private PluginHook serverInfoHook;
    private PluginHook craftGuideHook;
    private SimpleTpaHook tpaHook;
    private SimpleHomesHook homesHook;
    private CleanerHook cleanerHook;
    private StructureLocatorHook structureLocatorHook;
    private ShopService shop;
    private ShopMenu shopMenu;
    private ProgressListener progressListener;
    private PortableManager portable;
    private Lang lang;
    private TpaMenu tpaMenu;
    private HomesMenu homesMenu;
    private CleanerMenu cleanerMenu;
    private KnowledgeLoader knowledge;
    private KnowledgeMenu knowledgeMenu;
    private com.minecraftwork.guide.tutorial.TutorialCatalog tutorial;
    private com.minecraftwork.guide.tutorial.TutorialMenu tutorialMenu;
    private com.minecraftwork.guide.admin.AdminMenu adminMenu;
    private com.minecraftwork.guide.mechanic.FurnaceMechanic furnace;
    private ChatPager pager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        // 多语言必须在 Messages 之前就绪:消息发送时要按 player 的语言渲染
        this.lang = new Lang(this);
        this.lang.load();

        this.messages = new Messages(this);
        this.bellItem = new BellItem(this);
        this.armorElytra = new ArmorElytraItem(this);
        this.armorElytraListener = new ArmorElytraListener(this);
        this.armorElytraRecipe = new ArmorElytraRecipe(this);
        this.armorElytraRecipe.register();
        this.specialTools = new SpecialTools(this);
        this.specialTools.registerRecipes();
        this.guideMenu = new GuideMenu(this);
        this.serverInfoHook = new ServerInfoHook(this);
        this.craftGuideHook = new CraftGuideHook(this);

        // SimpleTpa / SimpleHomes 没有箱子菜单,界面由 Guide 自己画
        this.tpaHook = new SimpleTpaHook(this);
        this.homesHook = new SimpleHomesHook(this);
        this.tpaMenu = new TpaMenu(this);
        this.homesMenu = new HomesMenu(this);

        // EntityCleaner 是纯指令插件,清理/优化界面由 Guide 画,动作转发给 /cleaner
        this.cleanerHook = new CleanerHook(this);
        this.cleanerMenu = new CleanerMenu(this);

        // StructureLocator 自带箱子菜单,Guide 只把它并进便民菜单
        this.structureLocatorHook = new StructureLocatorHook(this);

        // 经验商店:目录 + 成交数据(涨价与 24 小时重置)
        this.shop = new ShopService(this);
        this.shop.load();
        this.shopMenu = new ShopMenu(this);

        // 知识分区:元素周期表 + 世界历史
        this.knowledge = new KnowledgeLoader(this);
        this.knowledge.load();
        this.knowledgeMenu = new KnowledgeMenu(this);
        this.pager = new ChatPager();
        this.pager.linesPerPage(setting("knowledge.lines-per-page", 8));

        // 使用教程:内容在 tutorial.yml 里,自带中英两段正文
        this.tutorial = new com.minecraftwork.guide.tutorial.TutorialCatalog(this);
        this.tutorial.load();
        this.tutorialMenu = new com.minecraftwork.guide.tutorial.TutorialMenu(this);

        // 管理员区域:实时开关部分机制
        this.adminMenu = new com.minecraftwork.guide.admin.AdminMenu(this);

        // 特殊机制:腐肉烧皮革(注册一条 FurnaceRecipe,原版熔炉才会接受腐肉)
        this.furnace = new com.minecraftwork.guide.mechanic.FurnaceMechanic(this);
        this.furnace.apply();

        registerCommand();

        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        getServer().getPluginManager().registerEvents(new BellListener(this), this);
        getServer().getPluginManager().registerEvents(this.armorElytraListener, this);
        getServer().getPluginManager().registerEvents(this.armorElytraRecipe, this);
        getServer().getPluginManager().registerEvents(this.specialTools, this);
        getServer().getPluginManager().registerEvents(new ShopListener(this), this);
        getServer().getPluginManager().registerEvents(new QuestListener(this), this);

        // 记录玩家的游戏史(去过的维度、各群系停留时长),用于商店的进度门
        this.progressListener = new ProgressListener(this);
        getServer().getPluginManager().registerEvents(progressListener, this);
        progressListener.start();

        // 便携道具:工作台 / 垃圾桶 / 背包
        this.portable = new PortableManager(this);
        this.portable.load();
        getServer().getPluginManager().registerEvents(portable, this);
        portable.registerRecipes();

        getLogger().info("Guide v" + getDescription().getVersion() + " 已启用。");
        getLogger().info("集成状态 —— ServerInfo: " + describe(serverInfoHook)
                + " / CraftGuide: " + describe(craftGuideHook)
                + " / SimpleTpa: " + describe(tpaHook)
                + " / SimpleHomes: " + describe(homesHook)
                + " / EntityCleaner: " + describe(cleanerHook)
                + " / 资源优化: " + (cleanerHook.supportsOptimize() ? "可用" : "需更新 EntityCleaner")
                + " / StructureLocator: " + describe(structureLocatorHook));
        getLogger().info("玩家可用 /guide bell 领取便民铃铛,手持右键打开菜单。");
    }

    private String describe(PluginHook hook) {
        return hook.available() ? "已连接" : "未安装";
    }

    private void registerCommand() {
        PluginCommand command = getCommand("guide");
        if (command == null) {
            getLogger().severe("无法注册 /guide 指令,请检查 plugin.yml。");
            return;
        }
        GuideCommand executor = new GuideCommand(this);
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    @Override
    public void onDisable() {
        if (shop != null) {
            shop.save();
        }
        if (progressListener != null) {
            progressListener.stop();
        }
        if (lang != null) {
            lang.save();
        }
        if (portable != null) {
            portable.unregisterRecipes();
            portable.save();
        }
        // 摘掉腐肉烧皮革的配方,免得关服后熔炉还能烧
        if (furnace != null) {
            furnace.unregister();
        }
        getLogger().info("Guide 已卸载。");
    }

    // ------------------------------------------------------------------ 访问器

    public Messages messages() {
        return messages;
    }

    /** 三个特殊工具(爆炸镐/爆炸弓/熔炉镐)。 */
    public SpecialTools specialTools() {
        return specialTools;
    }

    /** 「盔甲鞘翅」的创建/识别(给命令和监听器共用)。 */
    public ArmorElytraItem armorElytra() {
        return armorElytra;
    }

    public BellItem bellItem() {
        return bellItem;
    }

    public GuideMenu guideMenu() {
        return guideMenu;
    }

    public PluginHook serverInfoHook() {
        return serverInfoHook;
    }

    public PluginHook craftGuideHook() {
        return craftGuideHook;
    }

    /** SimpleTpa 传送集成。 */
    public SimpleTpaHook tpaHook() {
        return tpaHook;
    }

    /** SimpleHomes 家园集成。 */
    public SimpleHomesHook homesHook() {
        return homesHook;
    }

    /** 传送界面。 */
    public TpaMenu tpaMenu() {
        return tpaMenu;
    }

    /** 家园界面。 */
    public HomesMenu homesMenu() {
        return homesMenu;
    }

    /** EntityCleaner 清理与性能集成。 */
    public CleanerHook cleanerHook() {
        return cleanerHook;
    }

    /** 清理与性能界面。 */
    public CleanerMenu cleanerMenu() {
        return cleanerMenu;
    }

    /** 结构定位(集成 StructureLocator)。 */
    public StructureLocatorHook structureLocatorHook() {
        return structureLocatorHook;
    }

    /** 多语言。 */
    public Lang lang() {
        return lang;
    }

    /** 便携道具(工作台 / 垃圾桶 / 背包)。 */
    public PortableManager portable() {
        return portable;
    }

    /** 经验商店的定价与成交。 */
    public ShopService shop() {
        return shop;
    }

    /** 经验商店界面。 */
    public ShopMenu shopMenu() {
        return shopMenu;
    }

    /** 知识库(元素周期表 + 世界历史)。 */
    public KnowledgeLoader knowledge() {
        return knowledge;
    }

    /** 知识分区界面。 */
    public KnowledgeMenu knowledgeMenu() {
        return knowledgeMenu;
    }

    /** 长文本聊天分页器。 */
    public ChatPager pager() {
        return pager;
    }

    /** 打开知识分区首页。 */
    public void openKnowledge(org.bukkit.entity.Player player) {
        knowledgeMenu().openHome(player);
    }

    /** 使用教程的内容库。 */
    public com.minecraftwork.guide.tutorial.TutorialCatalog tutorial() {
        return tutorial;
    }

    /** 使用教程界面。 */
    public com.minecraftwork.guide.tutorial.TutorialMenu tutorialMenu() {
        return tutorialMenu;
    }

    /** 打开使用教程首页。 */
    public void openTutorial(org.bukkit.entity.Player player) {
        tutorialMenu().openHome(player);
    }

    /** 管理员区域界面。 */
    public com.minecraftwork.guide.admin.AdminMenu adminMenu() {
        return adminMenu;
    }

    /** 特殊机制:腐肉烧皮革。 */
    public com.minecraftwork.guide.mechanic.FurnaceMechanic furnace() {
        return furnace;
    }

    /** 打开管理员区域(非管理员会被拒绝)。 */
    public void openAdmin(org.bukkit.entity.Player player) {
        adminMenu().open(player);
    }

    // ------------------------------------------------------------------ 设置读取

    public String setting(String path, String fallback) {
        return getConfig().getString(path, fallback);
    }

    public boolean setting(String path, boolean fallback) {
        return getConfig().getBoolean(path, fallback);
    }

    public int setting(String path, int fallback) {
        return getConfig().getInt(path, fallback);
    }

    /** 重载配置。 */
    public void reloadEverything() {
        reloadConfig();
        // 经验商店的档位、稀有度表、剔除规则都在 config 里,一并重载
        if (shop != null) {
            shop.reload();
        }
        // 知识库也从 jar 重读一遍,否则 /guide reload 只换了配置、正文还是旧的
        if (knowledge != null) {
            knowledge.load();
        }
        // 教程内容同样从 jar 重读
        if (tutorial != null) {
            tutorial.load();
        }
        // 特殊机制的开关可能被改过,按新配置重新注册配方
        if (furnace != null) {
            furnace.apply();
        }
        // 铃铛的 NBT 键名与标记可能被改过,重建一次
        this.bellItem = new BellItem(this);
        this.guideMenu = new GuideMenu(this);
        this.knowledgeMenu = new KnowledgeMenu(this);
        this.tpaMenu = new TpaMenu(this);
        this.homesMenu = new HomesMenu(this);
        this.cleanerMenu = new CleanerMenu(this);
        if (pager != null) {
            pager.linesPerPage(setting("knowledge.lines-per-page", 8));
        }
    }

    /** 便民菜单是否可用。 */
    public boolean menuEnabled() {
        return setting("gui.enabled", true);
    }

    /** 打开便民菜单的统一入口(右键铃铛与指令都走这里)。 */
    public void openMenu(org.bukkit.entity.Player player) {
        guideMenu().open(player);
    }

    /** 判断某个 InventoryHolder 属于本插件的菜单。 */
    public static boolean isGuideMenu(Object holder) {
        return holder instanceof GuideHolder;
    }
}
