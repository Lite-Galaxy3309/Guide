package com.minecraftwork.guide.shop;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.util.Text;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;
import java.util.Map;

/**
 * 经验商店的开放、解锁、限购、定价与成交。
 *
 * <p><b>每日开放</b>:每天按 {@code shop.daily.open-chance} 掷一次,决定当天是否对外开放。</p>
 *
 * <p><b>付费解锁</b>:关着的时候,玩家可以花 {@code shop.daily.unlock-cost}(默认 10000)
 * 点经验解锁「当天」的访问权,跨天失效。</p>
 *
 * <p><b>每日限购</b>:不管当天开没开、有没有付费解锁,每名玩家每天最多兑换
 * {@code shop.daily.daily-limit}(默认 10)次。</p>
 *
 * <p><b>管理员</b>(OP 或 {@code guide.shop.admin})绕过以上全部限制。</p>
 */
public final class ShopService {

    private final GuidePlugin plugin;
    private final ShopData data;
    private final ShopCatalog catalog;
    private final ShopProgress progress;

    public ShopService(GuidePlugin plugin) {
        this.plugin = plugin;
        this.data = new ShopData(plugin);
        this.catalog = new ShopCatalog(plugin);
        this.progress = new ShopProgress(plugin);
    }

    public ShopProgress progress() {
        return progress;
    }

    public ShopData data() {
        return data;
    }

    public ShopCatalog catalog() {
        return catalog;
    }

    public void load() {
        catalog.load();
        data.load();
        progress.load();
    }

    public void reload() {
        catalog.load();
        data.load();
        progress.load();
    }

    public void save() {
        data.save();
        if (progress != null) {
            progress.save();
        }
    }

    /* ------------------------------------------------------------------ 身份 */

    public boolean isAdmin(Player player) {
        return player.isOp() || player.hasPermission("guide.shop.admin");
    }

    /* ------------------------------------------------------------------ 开放与解锁 */

    public boolean isOpenToday() {
        return data.isOpenToday();
    }

    /** 该玩家今天能否进商店买东西。前提是已经买过使用权限。 */
    public boolean canAccess(Player player) {
        if (isAdmin(player)) {
            return true;
        }
        if (!hasLicense(player)) {
            return false;
        }
        return data.isOpenToday()
                || data.hasPaidToday(player.getUniqueId())
                || questsMet(player);
    }

    /* ------------------------------------------------------------------ 使用权限 */

    public int permissionLevels() {
        return Math.max(0, plugin.getConfig().getInt("shop.license.levels", 150));
    }

    /** 是否已经买过「商店使用权限」。配置成 0 级则人人可用。 */
    public boolean hasLicense(Player player) {
        if (isAdmin(player)) {
            return true;
        }
        if (permissionLevels() <= 0) {
            return true;
        }
        return progress.hasLicense(player.getUniqueId());
    }

    /** 花 150 级经验买断使用权限(永久)。 */
    public boolean buyLicense(Player player) {
        if (hasLicense(player)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&7你已经拥有商店使用权限了。"));
            return true;
        }
        int need = permissionLevels();
        if (!com.minecraftwork.guide.util.Experience.chargeLevels(player, need)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player,
                    "&c等级不足:购买使用权限需要 &f{} &c级,你只有 &f{} &c级。",
                    need, player.getLevel()));
            return false;
        }
        progress.grantLicense(player.getUniqueId());
        progress.save();
        plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player,
                "&a已购买商店使用权限,消耗 &f{} &a级经验。&7注意:每天仍然大概率关门,开门后才能购买。",
                need));
        return true;
    }

    /* ------------------------------------------------------------------ 每日任务 */

    public boolean questsEnabled() {
        return plugin.getConfig().getBoolean("shop.quests.enabled", true);
    }

    /** 某项任务今天的目标值(由系统每天随机掷出);类型取 mine / travel / kill。 */
    public int questTarget(String type) {
        int index = switch (type) {
            case "mine" -> 0;
            case "travel" -> 1;
            default -> 2;
        };
        return Math.max(1, data.questTarget(index));
    }

    public String questName(String type) {
        return switch (type) {
            case "mine" -> "挖掘方块";
            case "travel" -> "行进距离";
            default -> "击杀生物";
        };
    }

    /** 今天的任务是否已达标(足够开放商店)。 */
    public boolean questsMet(Player player) {
        if (!questsEnabled()) {
            return false;
        }
        int done = data.questDoneCount(player.getUniqueId());
        boolean requireAll = plugin.getConfig().getBoolean("shop.quests.require-all", true);
        return requireAll ? done >= 3 : done >= 1;
    }

    /**
     * 今天享受的折扣比例(0.0 ~ 1.0),取决于<b>昨天</b>完成了几项任务。
     * 管理员不吃这个折扣(他们已经半价/免费)。
     */
    public double questDiscount(Player player) {
        if (isAdmin(player)) {
            return 0.0D;
        }
        double per = plugin.getConfig().getDouble("shop.quests.discount-per-quest", 10.0D);
        double max = plugin.getConfig().getDouble("shop.quests.discount-max-percent", 30.0D);
        double percent = Math.min(Math.max(0.0D, max), per * data.questYesterdayCount(player.getUniqueId()));
        return Math.min(1.0D, percent / 100.0D);
    }

    /* ------------------------------------------------------------------ 今日特供 */

    /** 今天按日期固定抽到的特供商品(未打折前)。 */
    public ShopCatalog.Entry specialTrade(Player player) {
        java.util.List<String> pool = plugin.getConfig().getStringList("shop.quests.special-pool");
        if (java.util.concurrent.ThreadLocalRandom.current().nextInt(100) < 40) {
            // 四成概率抽一本打折的附魔书
            java.util.List<ShopCatalog.Entry> books = catalog().allEnchants();
            if (!books.isEmpty()) {
                ShopCatalog.Entry book = books.get(java.util.concurrent.ThreadLocalRandom.current()
                        .nextInt(books.size()));
                double discount = plugin.getConfig().getDouble("shop.quests.special-discount-percent", 50.0D);
                discount = Math.min(100.0D, Math.max(0.0D, discount));
                int price = Math.max(1, (int) Math.round(book.price() * (1.0D - discount / 100.0D)));
                return new ShopCatalog.Entry(book.material(), book.grade(), book.gradeName(),
                        price, book.amount(), book.unlockHours(), book.unlockScore(),
                        "特供", "特供", book.enchant(), book.enchantLevel());
            }
        }
        if (pool.isEmpty()) {
            return null;
        }
        int index = Math.floorMod(data.dayKey().hashCode(), pool.size());
        org.bukkit.Material material = org.bukkit.Material.matchMaterial(pool.get(index).trim());
        if (material == null) {
            return null;
        }
        ShopCatalog.Entry base = catalog().byMaterial(material);
        if (base == null) {
            return null;
        }
        double discount = plugin.getConfig().getDouble("shop.quests.special-discount-percent", 50.0D);
        discount = Math.min(100.0D, Math.max(0.0D, discount));
        int price = Math.max(1, (int) Math.round(base.price() * (1.0D - discount / 100.0D)));
        return new ShopCatalog.Entry(base.material(), base.grade(), base.gradeName(),
                price, base.amount(), base.unlockHours(), base.unlockScore(), "特供", "特供",
                base.enchant(), base.enchantLevel());
    }

    /** 今日特供是否对这名玩家开放(需要昨天完成足够任务,管理员无视)。 */
    public boolean specialAvailable(Player player) {
        if (isAdmin(player)) {
            return true;
        }
        int require = Math.max(0, plugin.getConfig().getInt("shop.quests.special-requires-quests", 3));
        return data.questYesterdayCount(player.getUniqueId()) >= require;
    }

    /** 基础解锁费(连续关闭的第 1 天)。 */
    public int baseUnlockCost() {
        return Math.max(0, plugin.getConfig().getInt("shop.daily.unlock-cost", 10000));
    }

    /**
     * 该玩家今天实际要付的解锁费。
     *
     * <p>连续付费的天数越多越贵:第 n 天 = 基础价 × 系数^n。
     * 系数 {@code shop.daily.unlock-cost-multiplier} 默认 1.15(每天 +15%),
     * 上限 {@code shop.daily.unlock-cost-max} 兜底,免得复利滚成天文数字。
     * 商店真正开放的那天会把连续计数清零。</p>
     */
    public int unlockCost(Player player) {
        int base = baseUnlockCost();
        if (base <= 0) {
            return 0;
        }
        double multiplier = plugin.getConfig().getDouble("shop.daily.unlock-cost-multiplier", 1.15D);
        multiplier = Math.max(1.0D, Math.min(2.0D, multiplier));
        int streak = data.unlockStreak(player.getUniqueId());
        double cost = base * Math.pow(multiplier, streak);
        int max = Math.max(base, plugin.getConfig().getInt("shop.daily.unlock-cost-max", 200000));
        return (int) Math.min(max, Math.round(cost));
    }

    /**
     * 花经验点解锁「当天」的访问权。
     *
     * @return true 表示现在可用
     */
    public boolean buyAccess(Player player) {
        if (canAccess(player)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&7今天的商店已经可用,不需要再解锁。"));
            return true;
        }
        int cost = unlockCost(player);
        if (cost > 0 && player.getTotalExperience() < cost) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c经验点不足:解锁今天需要 &f{} &c点,你只有 &f{} &c点。",
                    cost, player.getTotalExperience()));
            return false;
        }
        if (cost > 0) {
            player.giveExp(-cost);
        }
        data.markPaid(player.getUniqueId());
        data.increaseUnlockStreak(player.getUniqueId());
        data.save();
        String paid = cost > 0
                ? plugin.lang().get(player, ",消耗 &f{} &a点经验", cost) : "";
        plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player,
                "&a已解锁今天(&f{}&a)的商店访问权{}。&7每天限购 &f{} &7次。",
                data.dayKey(), paid, dailyLimit()));
        return true;
    }

    /* ------------------------------------------------------------------ 限购 */

    public int dailyLimit() {
        return Math.max(0, data.dailyLimit());
    }

    /**
     * 今天还剩几次。
     *
     * @return -1 表示不限(管理员,或限购配成 0)
     */
    public int remainingToday(Player player) {
        if (isAdmin(player)) {
            return -1;
        }
        int limit = dailyLimit();
        if (limit <= 0) {
            return -1;
        }
        return Math.max(0, limit - data.usedToday(player.getUniqueId()));
    }

    /* ------------------------------------------------------------------ 游戏史进度门 */

    /** 物品来源分组:配置优先,没配就按名字猜。 */
    public String originOf(org.bukkit.Material material) {
        String name = material.name();
        org.bukkit.configuration.ConfigurationSection section =
                plugin.getConfig().getConfigurationSection("shop.origin");
        if (section != null) {
            String override = section.getString(name);
            if (override != null && !override.isBlank()) {
                return override.trim().toUpperCase(Locale.ROOT);
            }
        }
        if (name.contains("NETHER") || name.contains("BLAZE") || name.contains("GHAST")
                || name.contains("MAGMA") || name.contains("SOUL_") || name.contains("QUARTZ")
                || name.contains("CRIMSON") || name.contains("WARPED") || name.contains("BASALT")
                || name.contains("BLACKSTONE") || name.contains("SHROOMLIGHT")
                || name.contains("ANCIENT_DEBRIS") || name.contains("GLOWSTONE")) {
            return "NETHER";
        }
        if (name.startsWith("END_") || name.contains("ENDER") || name.contains("CHORUS")
                || name.contains("PURPUR") || name.contains("SHULKER") || name.contains("DRAGON")) {
            return "END";
        }
        if (name.contains("PRISMARINE") || name.contains("SPONGE") || name.contains("KELP")
                || name.contains("CORAL") || name.contains("TURTLE") || name.equals("CONDUIT")
                || name.equals("TRIDENT") || name.contains("SEA_PICKLE") || name.equals("SEAGRASS")) {
            return "OCEAN";
        }
        if (name.contains("SCULK") || name.equals("ECHO_SHARD") || name.equals("DISC_FRAGMENT_5")) {
            return "DEEP_DARK";
        }
        return "OVERWORLD";
    }

    private static String dimensionName(String raw) {
        if (raw == null) {
            return "?";
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "NETHER" -> "下界";
            case "THE_END" -> "末地";
            default -> "主世界";
        };
    }

    /**
     * 游戏史进度门。返回未满足的说明;满足则返回 {@code null}。
     *
     * <p>规则来自 {@code shop.origins.<来源>}:必须去过的维度 + 在该群系待够的小时数。
     * 这样「没进过下界就买不到下界物品」「进过海洋群系还要待够时间」才成立。</p>
     */
    public String progressLock(Player player, ShopCatalog.Entry entry) {
        if (isAdmin(player)) {
            return null;
        }
        String origin = originOf(entry.material());
        String path = "shop.origins." + origin;
        String dimension = plugin.getConfig().getString(path + ".dimension", "");
        String keyword = plugin.getConfig().getString(path + ".biome-keyword", "");
        double required = plugin.getConfig().getDouble(path + ".biome-hours", 0.0D);

        if (!progress.hasDimension(player.getUniqueId(), dimension)) {
            return plugin.lang().get(player, "需要先去过{}",
                    plugin.lang().get(player, dimensionName(dimension)));
        }
        if (required > 0.0D && keyword != null && !keyword.isBlank()) {
            double have = ShopProgress.toHours(progress.ticksInBiome(player.getUniqueId(), keyword));
            if (have < required) {
                return plugin.lang().get(player, "{} 群系停留 {}/{} 小时", keyword,
                        String.format(Locale.ROOT, "%.1f", have),
                        String.format(Locale.ROOT, "%.0f", required));
            }
        }
        return null;
    }

    /* ------------------------------------------------------------------ 商品解锁(时长/分数) */

    public boolean isUnlocked(Player player, ShopCatalog.Entry entry) {
        if (isAdmin(player)) {
            return true;
        }
        if (progressLock(player, entry) != null) {
            return false;
        }
        if (entry.unlockHours() <= 0 && entry.unlockScore() <= 0) {
            return true;
        }
        if (PlayerProgress.playtimeHours(player) < entry.unlockHours()) {
            return false;
        }
        if (entry.unlockScore() > 0) {
            int score = PlayerProgress.deathScore(player);
            if (score >= 0 && score < entry.unlockScore()) {
                return false;
            }
        }
        return true;
    }

    public String unlockHint(Player player, ShopCatalog.Entry entry) {
        StringBuilder text = new StringBuilder();
        if (entry.unlockHours() > 0) {
            text.append(plugin.lang().get(player, "时长 {}/{} 小时",
                    PlayerProgress.formatHours(PlayerProgress.playtimeHours(player)),
                    entry.unlockHours()));
        }
        if (entry.unlockScore() > 0) {
            int score = PlayerProgress.deathScore(player);
            if (text.length() > 0) {
                text.append(" · ");
            }
            text.append(plugin.lang().get(player, "分数 {}/{}",
                    score >= 0 ? String.valueOf(score) : plugin.lang().get(player, "读取失败"),
                    entry.unlockScore()));
        }
        String lock = progressLock(player, entry);
        if (lock != null) {
            if (text.length() > 0) {
                text.append(" · ");
            }
            text.append(lock);
        }
        return text.length() == 0 ? plugin.lang().get(player, "无要求") : text.toString();
    }

    /* ------------------------------------------------------------------ 定价 */

    public boolean isFreeFor(Player player) {
        return isAdmin(player)
                && plugin.getConfig().getBoolean("shop.admin-creative-free", true)
                && player.getGameMode() == GameMode.CREATIVE;
    }

    public int priceFor(Player player, ShopCatalog.Entry entry) {
        if (isFreeFor(player)) {
            return 0;
        }
        double increase = plugin.getConfig().getDouble("shop.increase-percent", 10.0D);
        double maxMultiplier = Math.max(1.0D, plugin.getConfig().getDouble("shop.max-multiplier", 3.0D));

        double growth = 1.0D + (increase / 100.0D) * data.purchases(entry.material());
        growth = Math.min(growth, maxMultiplier);

        double price = entry.price() * growth;
        if (isAdmin(player)) {
            price *= 0.5D;
        } else {
            // 昨日任务带来的折扣
            price *= (1.0D - questDiscount(player));
            // 买得越多,全场基准价越贵(默认每次 +1%,封顶 +30%)
            price *= (1.0D + globalInflation(player));
        }
        return Math.max(1, (int) Math.round(price));
    }

    /**
     * 全场基准价上涨比例(0.0 ~ 0.30)。
     *
     * <p>每累计兑换 {@code purchases-per-step}(默认 50)次才涨一档,
     * 每档 {@code per-purchase-percent}(默认 1%),封顶 {@code max-percent}(默认 30%)。
     * 也就是 50 次 +1%、100 次 +2%……1500 次封顶。管理员不吃这个惩罚。</p>
     */
    public double globalInflation(Player player) {
        if (isAdmin(player)) {
            return 0.0D;
        }
        int perStep = Math.max(1, plugin.getConfig().getInt("shop.inflation.purchases-per-step", 50));
        double per = plugin.getConfig().getDouble("shop.inflation.per-purchase-percent", 1.0D);
        double max = plugin.getConfig().getDouble("shop.inflation.max-percent", 30.0D);
        int steps = progress.purchaseCount(player.getUniqueId()) / perStep;
        double percent = Math.min(Math.max(0.0D, max), per * steps);
        return Math.min(1.0D, percent / 100.0D);
    }

    public boolean isHalfPriceFor(Player player) {
        return isAdmin(player)
                && plugin.getConfig().getBoolean("shop.admin-survival-half", true)
                && player.getGameMode() != GameMode.CREATIVE;
    }

    /* ------------------------------------------------------------------ 成交 */

    public boolean purchase(Player player, ShopCatalog.Entry entry) {
        data.resetIfDue();

        if (!hasLicense(player)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player,
                    "&c你还没有商店使用权限。输入 &f/guide shop buy &c用 &f{} &c级经验购买。",
                    permissionLevels()));
            return false;
        }

        if (!canAccess(player)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player,
                    "&c今天商店未开放。支付 &f{} &c点经验可用 &f/guide shop pay &c解锁今天,"
                            + "或完成每日任务(&f/guide shop quests&c)。",
                    unlockCost(player)));
            return false;
        }

        if ("特供".equals(entry.category()) && !specialAvailable(player)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player,
                    "&c今日特供需要昨天完成 &f{} &c项任务。",
                    plugin.getConfig().getInt("shop.quests.special-requires-quests", 3)));
            return false;
        }

        int remaining = remainingToday(player);
        if (remaining == 0) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player,
                    "&c今天的 &f{} &c次兑换已经用完了,明天再来。", dailyLimit()));
            return false;
        }

        if (!isUnlocked(player, entry)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player,
                    "&c这件商品还没解锁,需要:&f{}", unlockHint(player, entry)));
            return false;
        }

        int price = priceFor(player, entry);
        if (price > 0 && player.getTotalExperience() < price) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&c经验点不足:需要 &f{} &c点,你只有 &f{} &c点。",
                    price, player.getTotalExperience()));
            return false;
        }

        int amount = Math.max(1, Math.min(entry.amount(),
                Math.max(1, entry.material().getMaxStackSize())));
        ItemStack stack = buildStack(entry, amount);
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(stack);
        for (ItemStack rest : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rest);
        }

        if (price > 0) {
            player.giveExp(-price);
            data.addPurchase(entry.material());
        }
        if (!isAdmin(player)) {
            data.recordDailyUse(player.getUniqueId());
            progress.addPurchaseCount(player.getUniqueId());
        }
        data.save();

        String name = plugin.lang().get(player, prettyName(entry));
        int left = remainingToday(player);
        String tail = left < 0 ? "" : plugin.lang().get(player, "&7(今天还剩 &f{} &7次)", left);
        String message = price > 0
                ? plugin.lang().get(player, "&a已兑换 &f{} &a个 &f{}&a,消耗 &f{} &a点经验(剩余 &f{} &a点)。{}",
                        amount, name, price, player.getTotalExperience(), tail)
                : plugin.lang().get(player, "&a已免费领取 &f{} &a个 &f{}&a。{}", amount, name, tail);
        plugin.messages().sendRaw(player, plugin.messages().prefix() + Text.color(player, message));
        return true;
    }

    /** 按商品构造实际物品;附魔书要写入存储附魔,否则拿到的是空书。 */
    public ItemStack buildStack(ShopCatalog.Entry entry, int amount) {
        ItemStack stack = new ItemStack(entry.material(), amount);
        if (entry.enchant() == null) {
            return stack;
        }
        org.bukkit.inventory.meta.ItemMeta meta = stack.getItemMeta();
        if (meta instanceof org.bukkit.inventory.meta.EnchantmentStorageMeta storage) {
            storage.addStoredEnchant(entry.enchant(), entry.enchantLevel(), true);
            stack.setItemMeta(storage);
        }
        return stack;
    }

    public String prettyName(ShopCatalog.Entry entry) {
        if (entry.enchant() != null) {
            return ShopCatalog.enchantName(entry);
        }
        return entry.material().name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    /** 把秒数格式化成「12 小时 34 分」(服务器默认语言)。 */
    public static String formatDuration(long seconds) {
        return formatDuration(null, seconds);
    }

    /** 把秒数格式化成「12 小时 34 分」,按 {@code who} 的语言。 */
    public static String formatDuration(org.bukkit.command.CommandSender who, long seconds) {
        long hours = seconds / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        if (hours > 0) {
            return com.minecraftwork.guide.util.Lang.translate(who, "{} 小时 {} 分", hours, minutes);
        }
        if (minutes > 0) {
            return com.minecraftwork.guide.util.Lang.translate(who, "{} 分", minutes);
        }
        return com.minecraftwork.guide.util.Lang.translate(who, "{} 秒", seconds);
    }
}
