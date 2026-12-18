package com.minecraftwork.guide.shop;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 商店的持久化状态,三块:
 *
 * <ol>
 *   <li><b>涨价数据</b>—— 每件商品被兑换过多少次,{@code reset-hours} 小时清零</li>
 *   <li><b>每日开关</b>—— 每天滚动一次随机结果,决定当天是否对外开放</li>
 *   <li><b>每日限购与付费解锁</b>—— 按玩家记录当天用掉几次、是否花经验解锁过</li>
 * </ol>
 *
 * <p>跨天时自动清空限购与解锁记录,并重新掷一次「今天开不开」。</p>
 */
public final class ShopData {

    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final GuidePlugin plugin;
    private final File file;

    /** 物品名 -> 已兑换次数(用于涨价)。 */
    private final Map<String, Integer> purchases = new HashMap<>();

    /** 上一次涨价重置的时间戳。 */
    private long lastReset;

    /** 当前记录的是哪一天。 */
    private String dayKey = "";

    /** 今天是否开放。 */
    private boolean dayOpen;

    /** 玩家 UUID -> 今天已兑换次数。 */
    private final Map<String, Integer> dailyUsed = new HashMap<>();

    /** 今天花经验解锁过的玩家。 */
    private final Set<String> dailyPaid = new HashSet<>();

    /** 玩家 UUID -> 连续「付费解锁」的天数,用于让解锁费逐日复利递增。 */
    private final Map<String, Integer> unlockStreak = new HashMap<>();

    /** 玩家 UUID -> 今日任务进度[mine, travel, kill]。 */
    private final Map<String, int[]> questProgress = new HashMap<>();

    /** 玩家 UUID -> 今日已完成的任务类型。 */
    private final Map<String, Set<String>> questDone = new HashMap<>();

    /** 玩家 UUID -> 昨天完成了几项任务(用于今天的折扣与特供)。 */
    private final Map<String, Integer> questYesterday = new HashMap<>();

    /** 今天系统掷出的任务目标[mine, travel, kill]。 */
    private final int[] dailyTargets = new int[3];

    /** 今天掷出的每日限购次数。 */
    private int dailyLimitValue;

    public ShopData(GuidePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "shop-data.yml");
    }

    /* ------------------------------------------------------------------ 读写 */

    public void load() {
        File folder = plugin.getDataFolder();
        if (!folder.exists() && !folder.mkdirs()) {
            plugin.getLogger().warning("无法创建数据目录,商店数据不会保存。");
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);

        this.lastReset = yaml.getLong("last-reset", 0L);
        this.dayKey = yaml.getString("daily.date", "");
        this.dayOpen = yaml.getBoolean("daily.open", false);

        purchases.clear();
        ConfigurationSection purchaseSection = yaml.getConfigurationSection("purchases");
        if (purchaseSection != null) {
            for (String key : purchaseSection.getKeys(false)) {
                purchases.put(key, purchaseSection.getInt(key, 0));
            }
        }

        dailyUsed.clear();
        ConfigurationSection usedSection = yaml.getConfigurationSection("daily-used");
        if (usedSection != null) {
            for (String key : usedSection.getKeys(false)) {
                dailyUsed.put(key, usedSection.getInt(key, 0));
            }
        }

        dailyPaid.clear();
        dailyPaid.addAll(yaml.getStringList("daily-paid"));

        unlockStreak.clear();
        ConfigurationSection streakSection = yaml.getConfigurationSection("unlock-streak");
        if (streakSection != null) {
            for (String key : streakSection.getKeys(false)) {
                unlockStreak.put(key, streakSection.getInt(key, 0));
            }
        }

        questProgress.clear();
        ConfigurationSection progressSection = yaml.getConfigurationSection("quests.progress");
        if (progressSection != null) {
            for (String key : progressSection.getKeys(false)) {
                ConfigurationSection quest = progressSection.getConfigurationSection(key);
                if (quest == null) {
                    continue;
                }
                questProgress.put(key, new int[]{
                        quest.getInt("mine", 0), quest.getInt("travel", 0), quest.getInt("kill", 0)});
            }
        }

        questDone.clear();
        ConfigurationSection doneSection = yaml.getConfigurationSection("quests.done");
        if (doneSection != null) {
            for (String key : doneSection.getKeys(false)) {
                ConfigurationSection quest = doneSection.getConfigurationSection(key);
                if (quest == null) {
                    continue;
                }
                Set<String> types = new HashSet<>();
                for (String type : quest.getKeys(false)) {
                    if (quest.getBoolean(type, false)) {
                        types.add(type);
                    }
                }
                questDone.put(key, types);
            }
        }

        questYesterday.clear();
        ConfigurationSection yesterdaySection = yaml.getConfigurationSection("quests.yesterday");
        if (yesterdaySection != null) {
            for (String key : yesterdaySection.getKeys(false)) {
                questYesterday.put(key, yesterdaySection.getInt(key, 0));
            }
        }

        dailyTargets[0] = yaml.getInt("quests.target.mine", 0);
        dailyTargets[1] = yaml.getInt("quests.target.travel", 0);
        dailyTargets[2] = yaml.getInt("quests.target.kill", 0);
        dailyLimitValue = yaml.getInt("daily.limit", 0);

        resetIfDue();
        rollDayIfNeeded();
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("last-reset", lastReset);
        yaml.set("daily.date", dayKey);
        yaml.set("daily.open", dayOpen);
        for (Map.Entry<String, Integer> entry : purchases.entrySet()) {
            yaml.set("purchases." + entry.getKey(), entry.getValue());
        }
        for (Map.Entry<String, Integer> entry : dailyUsed.entrySet()) {
            yaml.set("daily-used." + entry.getKey(), entry.getValue());
        }
        yaml.set("daily-paid", new java.util.ArrayList<>(dailyPaid));
        for (Map.Entry<String, Integer> entry : unlockStreak.entrySet()) {
            yaml.set("unlock-streak." + entry.getKey(), entry.getValue());
        }
        for (Map.Entry<String, int[]> entry : questProgress.entrySet()) {
            int[] progress = entry.getValue();
            yaml.set("quests.progress." + entry.getKey() + ".mine", progress[0]);
            yaml.set("quests.progress." + entry.getKey() + ".travel", progress[1]);
            yaml.set("quests.progress." + entry.getKey() + ".kill", progress[2]);
        }
        for (Map.Entry<String, Set<String>> entry : questDone.entrySet()) {
            for (String type : entry.getValue()) {
                yaml.set("quests.done." + entry.getKey() + "." + type, true);
            }
        }
        for (Map.Entry<String, Integer> entry : questYesterday.entrySet()) {
            yaml.set("quests.yesterday." + entry.getKey(), entry.getValue());
        }
        yaml.set("quests.target.mine", dailyTargets[0]);
        yaml.set("quests.target.travel", dailyTargets[1]);
        yaml.set("quests.target.kill", dailyTargets[2]);
        yaml.set("daily.limit", dailyLimitValue);
        try {
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("保存 shop-data.yml 失败: " + exception);
        }
    }

    /* ------------------------------------------------------------------ 涨价重置 */

    private long resetPeriodMillis() {
        long hours = Math.max(1L, plugin.getConfig().getLong("shop.reset-hours", 24L));
        return hours * 3600_000L;
    }

    public boolean resetIfDue() {
        long now = System.currentTimeMillis();
        if (lastReset <= 0L || now - lastReset >= resetPeriodMillis()) {
            purchases.clear();
            lastReset = now;
            save();
            return true;
        }
        return false;
    }

    public long secondsUntilReset() {
        long left = (lastReset + resetPeriodMillis()) - System.currentTimeMillis();
        return left <= 0L ? 0L : (left + 999L) / 1000L;
    }

    /* ------------------------------------------------------------------ 每日滚动 */

    /** 跨天就重掷一次「今天开不开」,并清空昨天的限购/解锁记录。 */
    public boolean rollDayIfNeeded() {
        String today = LocalDate.now().format(DAY_FORMAT);
        if (today.equals(dayKey)) {
            return false;
        }
        dayKey = today;
        double chance = plugin.getConfig().getDouble("shop.daily.open-chance", 0.6D);
        chance = Math.max(0.0D, Math.min(1.0D, chance));
        dayOpen = ThreadLocalRandom.current().nextDouble() < chance;
        dailyUsed.clear();
        dailyPaid.clear();
        // 开放的日子会重置「连续付费」计数;关闭的日子继续累加,解锁费随之变贵
        if (dayOpen) {
            unlockStreak.clear();
        }
        // 把昨天的任务完成情况归档(用于今天的折扣与特供),今天的进度清零
        questYesterday.clear();
        for (Map.Entry<String, Set<String>> entry : questDone.entrySet()) {
            questYesterday.put(entry.getKey(), entry.getValue().size());
        }
        questProgress.clear();
        questDone.clear();
        // 每天由系统重新掷一套任务目标,以及当天的限购次数
        rollQuestTargets();
        rollDailyLimit();
        save();
        plugin.getLogger().info("经验商店 " + today + " 的开放状态:"
                + (dayOpen ? "开放" : "关闭") + "(开放概率 " + chance + ")");
        return true;
    }

    public String dayKey() {
        return dayKey;
    }

    public boolean isOpenToday() {
        rollDayIfNeeded();
        return dayOpen;
    }

    /** 距离第二天 0 点还有多少秒。 */
    public long secondsUntilNextDay() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime midnight = now.toLocalDate().plusDays(1).atStartOfDay();
        long seconds = java.time.Duration.between(now, midnight).getSeconds();
        return Math.max(0L, seconds);
    }

    /* ------------------------------------------------------------------ 每日限购 */

    public int usedToday(java.util.UUID uuid) {
        rollDayIfNeeded();
        return dailyUsed.getOrDefault(uuid.toString(), 0);
    }

    public void recordDailyUse(java.util.UUID uuid) {
        rollDayIfNeeded();
        dailyUsed.merge(uuid.toString(), 1, Integer::sum);
    }

    /* ------------------------------------------------------------------ 每日任务 */

    /** 由系统掷出今天的三个任务目标,存下来后当天不变。 */
    private void rollQuestTargets() {
        dailyTargets[0] = rollTarget("shop.quests.mine-blocks-min", "shop.quests.mine-blocks-max", 256);
        dailyTargets[1] = rollTarget("shop.quests.travel-blocks-min", "shop.quests.travel-blocks-max", 2000);
        dailyTargets[2] = rollTarget("shop.quests.kill-mobs-min", "shop.quests.kill-mobs-max", 30);
    }

    /** 今天的每日限购次数(每天在 min~max 之间随机)。 */
    public int dailyLimit() {
        rollDayIfNeeded();
        return dailyLimitValue;
    }

    private void rollDailyLimit() {
        int min = Math.max(0, plugin.getConfig().getInt("shop.daily.daily-limit-min", 5));
        int max = Math.max(min, plugin.getConfig().getInt("shop.daily.daily-limit-max", 10));
        dailyLimitValue = ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    private int rollTarget(String minKey, String maxKey, int fallback) {
        int min = Math.max(1, plugin.getConfig().getInt(minKey, fallback));
        int max = Math.max(min, plugin.getConfig().getInt(maxKey, min));
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    /** 今天某个任务的目标(0=mine, 1=travel, 2=kill)。 */
    public int questTarget(int index) {
        rollDayIfNeeded();
        if (dailyTargets[0] <= 0) {
            rollQuestTargets();
        }
        return dailyTargets[Math.max(0, Math.min(2, index))];
    }

    private static int questIndex(String type) {
        return switch (type) {
            case "mine" -> 0;
            case "travel" -> 1;
            default -> 2;
        };
    }

    public int questProgress(java.util.UUID uuid, String type) {
        rollDayIfNeeded();
        int[] progress = questProgress.get(uuid.toString());
        return progress == null ? 0 : progress[questIndex(type)];
    }

    /** 累加进度并返回累加后的总量。 */
    public int addQuestProgress(java.util.UUID uuid, String type, int amount) {
        rollDayIfNeeded();
        int[] progress = questProgress.computeIfAbsent(uuid.toString(), key -> new int[3]);
        int index = questIndex(type);
        progress[index] += Math.max(0, amount);
        return progress[index];
    }

    public boolean questDone(java.util.UUID uuid, String type) {
        rollDayIfNeeded();
        return questDone.getOrDefault(uuid.toString(), Set.of()).contains(type);
    }

    public void markQuestDone(java.util.UUID uuid, String type) {
        rollDayIfNeeded();
        questDone.computeIfAbsent(uuid.toString(), key -> new HashSet<>()).add(type);
    }

    /** 今天完成了几项任务。 */
    public int questDoneCount(java.util.UUID uuid) {
        rollDayIfNeeded();
        return questDone.getOrDefault(uuid.toString(), Set.of()).size();
    }

    /** 昨天完成了几项任务。 */
    public int questYesterdayCount(java.util.UUID uuid) {
        rollDayIfNeeded();
        return questYesterday.getOrDefault(uuid.toString(), 0);
    }

    /* ------------------------------------------------------------------ 付费解锁 */

    /** 连续付费解锁的天数。 */
    public int unlockStreak(java.util.UUID uuid) {
        rollDayIfNeeded();
        return unlockStreak.getOrDefault(uuid.toString(), 0);
    }

    public void increaseUnlockStreak(java.util.UUID uuid) {
        rollDayIfNeeded();
        unlockStreak.merge(uuid.toString(), 1, Integer::sum);
    }

    public boolean hasPaidToday(java.util.UUID uuid) {
        rollDayIfNeeded();
        return dailyPaid.contains(uuid.toString());
    }

    public void markPaid(java.util.UUID uuid) {
        rollDayIfNeeded();
        dailyPaid.add(uuid.toString());
    }

    /* ------------------------------------------------------------------ 涨价查询 */

    public int purchases(Material material) {
        return purchases.getOrDefault(material.name(), 0);
    }

    public void addPurchase(Material material) {
        purchases.merge(material.name(), 1, Integer::sum);
    }

    public int totalPurchases() {
        int total = 0;
        for (int value : purchases.values()) {
            total += value;
        }
        return total;
    }

    public int markedCount() {
        return purchases.size();
    }
}
