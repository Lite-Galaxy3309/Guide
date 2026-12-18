package com.minecraftwork.guide.shop;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.gui.GuideHolder;
import com.minecraftwork.guide.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * 经验商店界面:分类页 → 商品列表(分页)。
 *
 * <p>商品格子直接用真实物品、不覆盖显示名,客户端会按自己的语言显示原版名称;
 * 稀有度档位、使用途径、价格、解锁进度都放在 lore 里。未解锁的商品保留物品外观,
 * 但整行标红并给出达标进度,点一下会提示还差什么。</p>
 */
public final class ShopMenu {

    private static final int SIZE = 54;
    private static final int[] CONTENT = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };
    private static final int SLOT_BACK = 45;
    private static final int SLOT_PREV = 48;
    private static final int SLOT_INFO = 49;
    private static final int SLOT_NEXT = 50;
    private static final int SLOT_CLOSE = 53;

    private static final int CAT_SIZE = 27;
    private static final int[] CAT_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20};
    private static final int CAT_CLOSE = 22;
    private static final int CAT_HINT = 26;

    private final GuidePlugin plugin;

    public ShopMenu(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    private ShopCatalog catalog() {
        return plugin.shop().catalog();
    }

    /* ------------------------------------------------------------------ 分类页 */

    public void openCategories(Player player) {
        if (!plugin.shop().hasLicense(player)) {
            openLicense(player);
            return;
        }
        if (!plugin.shop().canAccess(player)) {
            openClosed(player);
            return;
        }
        GuideHolder holder = new GuideHolder();
        Inventory inventory = Bukkit.createInventory(holder, CAT_SIZE,
                Text.component(player, plugin.setting("shop.title", "&8经验商店 · 分类")));
        holder.attach(inventory);

        ItemStack filler = icon(player, Material.GRAY_STAINED_GLASS_PANE, "&r", List.of());
        for (int slot = 0; slot < CAT_SIZE; slot++) {
            inventory.setItem(slot, filler);
        }

        inventory.setItem(CAT_CLOSE, icon(player, Material.BARRIER, "&c关闭菜单", List.of("&7点击关闭")));
        holder.action(CAT_CLOSE, player::closeInventory);

        List<String> hintLore = new ArrayList<>();
        hintLore.add("&7想直接找某样东西?输入 &f/guide shop <关键词>");
        hintLore.add("&7也可以搜分类或用途,例如 &f/guide shop 战斗");
        hintLore.add("");
        hintLore.add(Text.color(player, "&7你的进度: &f{} &7小时",
                PlayerProgress.formatHours(PlayerProgress.playtimeHours(player))));
        int score = PlayerProgress.deathScore(player);
        hintLore.add(Text.color(player, "&7死亡界面分数: &f{}",
                score >= 0 ? String.valueOf(score) : Text.color(player, "&c读取失败")));
        hintLore.add("");
        hintLore.add(Text.color(player, "&7价格每 {} 小时重置。",
                plugin.getConfig().getLong("shop.reset-hours", 24L)));
        inventory.setItem(CAT_HINT, icon(player, Material.COMPASS, "&b直接搜索", hintLore));

        List<String> categories = catalog().categories();
        for (int index = 0; index < categories.size() && index < CAT_SLOTS.length; index++) {
            String category = categories.get(index);
            int slot = CAT_SLOTS[index];
            List<String> lore = new ArrayList<>();
            lore.add(Text.color(player, "&7共 &f{} &7件商品", catalog().countIn(category)));
            List<String> usages = catalog().usagesIn(category);
            if (!usages.isEmpty()) {
                java.util.List<String> translated = new java.util.ArrayList<>(usages.size());
                for (String usage : usages) {
                    translated.add(plugin.lang().get(player, usage));
                }
                lore.add(Text.color(player, "&7用途: &f{}", String.join("&7 / &f", translated)));
            }
            lore.add("");
            lore.add("&e点击查看");
            inventory.setItem(slot, icon(player, categoryIcon(category),
                    "&b" + plugin.lang().get(player, category), lore));
            holder.action(slot, () -> openCategory(player, category, 0));
        }

        // 附魔书单独成区:点进去再选 一级~五级
        List<String> enchantLore = new ArrayList<>();
        int totalBooks = 0;
        for (int level : catalog().enchantLevels()) {
            totalBooks += catalog().enchantCount(level);
        }
        enchantLore.add(Text.color(player, "&7共 &f{} &7本,按等级分区", totalBooks));
        enchantLore.add("&7一级 / 二级 / 三级 / 四级 / 五级");
        enchantLore.add("");
        enchantLore.add("&e点击进入");
        inventory.setItem(21, icon(player, Material.ENCHANTED_BOOK, "&d附魔书", enchantLore));
        holder.action(21, () -> openEnchantLevels(player));

        if (plugin.shop().specialAvailable(player)) {            ShopCatalog.Entry special = plugin.shop().specialTrade(player);
            if (special != null) {
                List<String> lore = new ArrayList<>();
                lore.add("&6昨日任务奖励 &8» &e今日特供");
                lore.add(Text.color(player, "&7商品: &f{}", plugin.shop().prettyName(special)));
                lore.add(Text.color(player, "&7价格: &f{} &7点", special.price()));
                lore.add("");
                lore.add("&e点击查看");
                inventory.setItem(24, icon(player, Material.NETHER_STAR, "&6今日特供", lore));
                holder.action(24, () -> openList(player, plugin.lang().get(player, "特供"),
                        List.of(special), 0, () -> openCategories(player)));
            }
        }

        player.openInventory(inventory);
    }

    /** 还没买使用权限时的界面。 */
    private void openLicense(Player player) {
        GuideHolder holder = new GuideHolder();
        Inventory inventory = Bukkit.createInventory(holder, CAT_SIZE,
                Text.component(player, "&8经验商店 · 购买使用权限"));
        holder.attach(inventory);

        ItemStack filler = icon(player, Material.GRAY_STAINED_GLASS_PANE, "&r", List.of());
        for (int slot = 0; slot < CAT_SIZE; slot++) {
            inventory.setItem(slot, filler);
        }

        int need = plugin.shop().permissionLevels();
        List<String> lore = new ArrayList<>();
        lore.add("&7使用经验商店需要先买断使用权限。");
        lore.add("");
        lore.add(Text.color(player, "&7价格: &f{} &7级经验 &8(一次性,永久)", need));
        lore.add(Text.color(player, "&7你的等级: &f{}", player.getLevel()));
        lore.add("");
        lore.add("&7买完之后依然:");
        lore.add("&8· &7每天大概率关门,开门才能买");
        lore.add("&8· &7商品还有时长 / 分数 / 群系门槛");
        lore.add(Text.color(player, "&8· &7每天限购 &f{} 次", plugin.shop().dailyLimit()));
        lore.add("");
        lore.add(player.getLevel() >= need ? "&e点击购买" : "&c等级不足");

        inventory.setItem(13, icon(player, Material.NAME_TAG, "&6商店使用权限", lore));
        holder.action(13, () -> {
            if (plugin.shop().buyLicense(player)) {
                openCategories(player);
            }
        });

        inventory.setItem(CAT_CLOSE, icon(player, Material.BARRIER, "&c关闭菜单", List.of("&7点击关闭")));
        holder.action(CAT_CLOSE, player::closeInventory);

        player.openInventory(inventory);
    }

    /** 附魔书区:先选等级。 */
    private void openEnchantLevels(Player player) {
        GuideHolder holder = new GuideHolder();
        Inventory inventory = Bukkit.createInventory(holder, CAT_SIZE,
                Text.component(player, "&8经验商店 · 附魔书 · 选择等级"));
        holder.attach(inventory);

        ItemStack filler = icon(player, Material.GRAY_STAINED_GLASS_PANE, "&r", List.of());
        for (int slot = 0; slot < CAT_SIZE; slot++) {
            inventory.setItem(slot, filler);
        }

        int[] slots = {10, 11, 12, 13, 14};
        List<Integer> levels = catalog().enchantLevels();
        for (int index = 0; index < levels.size() && index < slots.length; index++) {
            int level = levels.get(index);
            String roman = switch (level) {
                case 1 -> "I";
                case 2 -> "II";
                case 3 -> "III";
                case 4 -> "IV";
                default -> "V";
            };
            List<String> lore = new ArrayList<>();
            lore.add(Text.color(player, "&7共 &f{} &7本附魔书", catalog().enchantCount(level)));
            lore.add("&7价格按稀有度档位(等级越高越贵)");
            lore.add("");
            lore.add("&e点击查看");
            inventory.setItem(slots[index], icon(player, Material.ENCHANTED_BOOK,
                    Text.color(player, "&d{} 级附魔书", roman), lore));
            holder.action(slots[index], () -> openList(player, plugin.lang().get(player, "附魔书 {}", roman),
                    catalog().byEnchantLevel(level), 0, () -> openEnchantLevels(player)));
        }

        inventory.setItem(16, icon(player, Material.ARROW, "&e返回分类", List.of("&7点击返回")));
        holder.action(16, () -> openCategories(player));
        inventory.setItem(CAT_CLOSE, icon(player, Material.BARRIER, "&c关闭菜单", List.of("&7点击关闭")));
        holder.action(CAT_CLOSE, player::closeInventory);

        player.openInventory(inventory);
    }

    /** 附魔书区:先选等级。 */
    private void openClosed(Player player) {
        GuideHolder holder = new GuideHolder();
        Inventory inventory = Bukkit.createInventory(holder, CAT_SIZE,
                Text.component(player, "&8经验商店 · 今日未开放"));
        holder.attach(inventory);

        ItemStack filler = icon(player, Material.GRAY_STAINED_GLASS_PANE, "&r", List.of());
        for (int slot = 0; slot < CAT_SIZE; slot++) {
            inventory.setItem(slot, filler);
        }

        int cost = plugin.shop().unlockCost(player);
        int streak = plugin.shop().data().unlockStreak(player.getUniqueId());
        List<String> lore = new ArrayList<>();
        lore.add(Text.color(player, "&7今天(&f{}&7)商店没有开放。", plugin.shop().data().dayKey()));
        lore.add("");
        lore.add(Text.color(player, "&7支付 &f{} &7点经验可以解锁今天。", cost));
        lore.add("");
        lore.add("&8—— 每日任务 ——");
        for (String type : new String[]{"mine", "travel", "kill"}) {
            int progress = plugin.shop().data().questProgress(player.getUniqueId(), type);
            int target = plugin.shop().questTarget(type);
            boolean done = plugin.shop().data().questDone(player.getUniqueId(), type);
            lore.add((done ? "&a✔ " : "&7· ")
                    + plugin.lang().get(player, plugin.shop().questName(type))
                    + " &f" + Math.min(progress, target) + "&7/&f" + target);
        }
        lore.add("&7任务全部做完也可以直接开放。");
        lore.add("");
        lore.add("&7解锁只在今天有效,明天重新掷一次。");
        if (streak > 0) {
            lore.add(Text.color(player, "&c已经连续解锁 &f{} &c天,费用逐日递增。", streak));
        }
        lore.add("");
        lore.add(Text.color(player, "&7你的经验: &f{} &7点", player.getTotalExperience()));
        lore.add(Text.color(player, "&7每天限购: &f{} &7次", plugin.shop().dailyLimit()));
        lore.add("");
        lore.add(player.getTotalExperience() >= cost ? "&e点击解锁今天" : "&c经验不足,暂时无法解锁");

        inventory.setItem(13, icon(player, Material.IRON_DOOR, "&c今日未开放", lore));
        holder.action(13, () -> {
            if (plugin.shop().buyAccess(player)) {
                openCategories(player);
            }
        });

        inventory.setItem(CAT_CLOSE, icon(player, Material.BARRIER, "&c关闭菜单", List.of("&7点击关闭")));
        holder.action(CAT_CLOSE, player::closeInventory);

        player.openInventory(inventory);
    }

    public void openCategory(Player player, String category, int page) {
        openList(player, plugin.lang().get(player, category), catalog().byCategory(category), page,
                () -> openCategories(player));
    }

    public void openSearch(Player player, String keyword) {
        openList(player, plugin.lang().get(player, "搜索: {}", keyword), catalog().search(keyword), 0,
                () -> openCategories(player));
    }

    /* ------------------------------------------------------------------ 列表页 */

    private void openList(Player player, String title, List<ShopCatalog.Entry> entries,
                          int page, Runnable back) {
        plugin.shop().data().resetIfDue();

        GuideHolder holder = new GuideHolder();
        String rawTitle = plugin.setting("shop.list-title", "&8经验商店 · {category}");
        // 标题模板本身进词典(键 = 经验商店 · {category});分类名单独按玩家语言翻译
        String head = plugin.lang().get(player, rawTitle);
        Inventory inventory = Bukkit.createInventory(holder, SIZE,
                Text.component(Text.replace(head, "category", title)));
        holder.attach(inventory);

        ItemStack filler = icon(player, Material.GRAY_STAINED_GLASS_PANE, "&r", List.of());
        for (int slot = 0; slot < SIZE; slot++) {
            inventory.setItem(slot, filler);
        }

        if (entries.isEmpty()) {
            inventory.setItem(CONTENT[0], icon(player, Material.BARRIER, "&c没有匹配的商品", List.of()));
        }

        int pages = Math.max(1, (entries.size() + CONTENT.length - 1) / CONTENT.length);
        int current = Math.max(0, Math.min(page, pages - 1));
        int start = current * CONTENT.length;

        for (int index = 0; index < CONTENT.length; index++) {
            int dataIndex = start + index;
            if (dataIndex >= entries.size()) {
                break;
            }
            ShopCatalog.Entry entry = entries.get(dataIndex);
            inventory.setItem(CONTENT[index], shopIcon(player, entry));
            holder.action(CONTENT[index], () -> {
                if (plugin.shop().purchase(player, entry)) {
                    openList(player, title, entries, current, back);
                }
            });
        }

        inventory.setItem(SLOT_BACK, icon(player, Material.ARROW, "&e返回分类", List.of("&7点击返回")));
        holder.action(SLOT_BACK, back);

        inventory.setItem(SLOT_CLOSE, icon(player, Material.BARRIER, "&c关闭菜单", List.of("&7点击关闭")));
        holder.action(SLOT_CLOSE, player::closeInventory);

        inventory.setItem(SLOT_INFO, infoIcon(player, entries.size(), pages, current));
        holder.action(SLOT_INFO, () -> {
        });

        if (pages > 1) {
            if (current > 0) {
                inventory.setItem(SLOT_PREV, icon(player, Material.SPECTRAL_ARROW, "&e上一页",
                        List.of(Text.color(player, "&7第 &f{} &7/ &f{} &7页",
                                current + 1, pages))));
                int target = current - 1;
                holder.action(SLOT_PREV, () -> openList(player, title, entries, target, back));
            }
            if (current < pages - 1) {
                inventory.setItem(SLOT_NEXT, icon(player, Material.SPECTRAL_ARROW, "&e下一页",
                        List.of(Text.color(player, "&7第 &f{} &7/ &f{} &7页",
                                current + 2, pages))));
                int target = current + 1;
                holder.action(SLOT_NEXT, () -> openList(player, title, entries, target, back));
            }
        }

        player.openInventory(inventory);
    }

    /* ------------------------------------------------------------------ 图标 */

    private ItemStack shopIcon(Player player, ShopCatalog.Entry entry) {
        int amount = Math.max(1, Math.min(entry.amount(),
                Math.max(1, entry.material().getMaxStackSize())));
        ItemStack stack = plugin.shop().buildStack(entry, amount);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        if (entry.enchant() != null) {
            meta.setDisplayName(Text.color(player, "&f{}", ShopCatalog.enchantName(entry)));
        }

        boolean unlocked = plugin.shop().isUnlocked(player, entry);
        int bought = plugin.shop().data().purchases(entry.material());
        int current = plugin.shop().priceFor(player, entry);

        List<String> lore = new ArrayList<>();
        lore.add(Text.color(player, "&8{} &7· 第 &f{} &7档",
                plugin.lang().get(player, entry.gradeName()), entry.grade()));
        lore.add(Text.color(player, "&8使用途径: &7{}",
                plugin.lang().get(player, entry.usage())));
        lore.add("");
        lore.add(Text.color(player, "&7一次兑换: &f{} &7个", entry.amount()));
        lore.add(Text.color(player, "&7基准价: &f{} &7点", entry.price()));

        if (!unlocked) {
            lore.add("");
            lore.add("&c未解锁");
            lore.add(Text.color(player, "&7需要: &f{}", plugin.shop().unlockHint(player, entry)));
            lore.add("");
            lore.add("&8管理员不受限制");
            meta.setLore(Text.color(player, lore));
            stack.setItemMeta(meta);
            return stack;
        }

        if (current == 0) {
            lore.add("&6管理员创造模式 &8» &a免费直接拿");
        } else {
            if (bought > 0) {
                lore.add(Text.color(player, "&7已兑换 &f{} &7次", bought));
                lore.add(Text.color(player, "&7现价: &e{} &7点 &8(基准 {})",
                        current, entry.price()));
            } else {
                lore.add(Text.color(player, "&7现价: &f{} &7点", current));
            }
            if (plugin.shop().isHalfPriceFor(player)) {
                lore.add("&6管理员生存 &8» &e已减半");
            }
        }
        lore.add("");
        lore.add(Text.color(player, "&8每兑换一次涨价,每 {} 小时回到基准价",
                plugin.getConfig().getLong("shop.reset-hours", 24L)));
        lore.add("");
        lore.add("&e点击兑换");
        meta.setLore(Text.color(player, lore));
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack infoIcon(Player player, int total, int pages, int current) {
        List<String> lore = new ArrayList<>();
        lore.add(Text.color(player, "&7分类商品: &f{} &7件", total));
        lore.add(Text.color(player, "&7页码: &f{} &7/ &f{}", current + 1, pages));
        lore.add("");
        lore.add(Text.color(player, "&7你的经验: &f{} &7点 &8(约 {} 级)",
                player.getTotalExperience(), player.getLevel()));
        lore.add(Text.color(player, "&7游玩时长: &f{} &7小时",
                PlayerProgress.formatHours(PlayerProgress.playtimeHours(player))));
        int score = PlayerProgress.deathScore(player);
        lore.add(Text.color(player, "&7死亡分数: &f{}",
                score >= 0 ? String.valueOf(score) : "读取失败"));
        lore.add(Text.color(player, "&7价格重置: &f{}", ShopService.formatDuration(player,
                plugin.shop().data().secondsUntilReset())));
        int remaining = plugin.shop().remainingToday(player);
        lore.add(Text.color(player, "&7今天剩余兑换: &f{}",
                remaining < 0 ? plugin.lang().get(player, "不限")
                        : remaining + " / " + plugin.shop().dailyLimit()));
        lore.add("&7商店状态: " + (plugin.shop().data().isOpenToday()
                ? Text.color(player, "&a开放") : Text.color(player, "&c未开放")));
        lore.add("");
        lore.add("&8—— 每日任务 ——");
        for (String type : new String[]{"mine", "travel", "kill"}) {
            int progress = plugin.shop().data().questProgress(player.getUniqueId(), type);
            int target = plugin.shop().questTarget(type);
            boolean done = plugin.shop().data().questDone(player.getUniqueId(), type);
            lore.add((done ? "&a✔ " : "&7· ")
                    + plugin.lang().get(player, plugin.shop().questName(type))
                    + " &f" + Math.min(progress, target) + "&7/&f" + target);
        }
        int yesterday = plugin.shop().data().questYesterdayCount(player.getUniqueId());
        lore.add(Text.color(player, "&7昨日完成: &f{} &7项 &8(今日折扣 {}%)",
                yesterday, Math.round(plugin.shop().questDiscount(player) * 100)));
        lore.add("");
        lore.add("&7管理员: 创造免费 / 生存半价");
        return icon(player, Material.EXPERIENCE_BOTTLE, "&e商店信息", lore);
    }

    private ItemStack icon(Player player, Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Text.color(player, name));
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(Text.color(player, lore));
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static Material categoryIcon(String category) {
        return switch (category) {
            case "建筑方块" -> Material.GRASS_BLOCK;
            case "矿物与材料" -> Material.IRON_INGOT;
            case "工具与装备" -> Material.DIAMOND_SWORD;
            case "食物与酿造" -> Material.BREAD;
            case "红石与机械" -> Material.REDSTONE;
            default -> Material.CHEST;
        };
    }
}
