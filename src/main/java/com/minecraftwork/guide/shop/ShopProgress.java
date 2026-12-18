package com.minecraftwork.guide.shop;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 玩家的「游戏史」:去过哪些维度、在每个生物群系待了多久。
 *
 * <p>这些数据只增不减,用来把商店解锁和玩家的真实进度绑定 ——
 * 没进过下界就买不到下界的东西;进过群系还要待够时间。</p>
 *
 * <p>存在 {@code plugins/Guide/shop-progress.yml},与 shop-data.yml 分开,
 * 这样清理每日数据不会把进度一起抹掉。</p>
 */
public final class ShopProgress {

    private final GuidePlugin plugin;
    private final File file;

    /** UUID -> 去过的维度(World.Environment 名字)。 */
    private final Map<String, Set<String>> dimensions = new HashMap<>();

    /** UUID -> 群系名 -> 累计 tick。 */
    private final Map<String, Map<String, Long>> biomeTicks = new HashMap<>();

    /** 已购买「商店使用权限」的玩家(永久)。 */
    private final Set<String> licensed = new HashSet<>();

    /** UUID -> 累计兑换次数,用于全场基准价上涨(永久)。 */
    private final Map<String, Integer> purchaseCount = new HashMap<>();

    public ShopProgress(GuidePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "shop-progress.yml");
    }

    /* ------------------------------------------------------------------ 读写 */

    public void load() {
        File folder = plugin.getDataFolder();
        if (!folder.exists() && !folder.mkdirs()) {
            plugin.getLogger().warning("无法创建数据目录,玩家进度不会保存。");
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);

        dimensions.clear();
        biomeTicks.clear();

        ConfigurationSection dimSection = yaml.getConfigurationSection("dimensions");
        if (dimSection != null) {
            for (String uuid : dimSection.getKeys(false)) {
                dimensions.put(uuid, new HashSet<>(dimSection.getStringList(uuid)));
            }
        }

        ConfigurationSection biomeSection = yaml.getConfigurationSection("biomes");
        if (biomeSection != null) {
            for (String uuid : biomeSection.getKeys(false)) {
                ConfigurationSection inner = biomeSection.getConfigurationSection(uuid);
                if (inner == null) {
                    continue;
                }
                Map<String, Long> map = new HashMap<>();
                for (String biome : inner.getKeys(false)) {
                    map.put(biome, inner.getLong(biome, 0L));
                }
                biomeTicks.put(uuid, map);
            }
        }

        licensed.clear();
        licensed.addAll(yaml.getStringList("licensed"));

        purchaseCount.clear();
        ConfigurationSection countSection = yaml.getConfigurationSection("purchases");
        if (countSection != null) {
            for (String key : countSection.getKeys(false)) {
                purchaseCount.put(key, countSection.getInt(key, 0));
            }
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, Set<String>> entry : dimensions.entrySet()) {
            yaml.set("dimensions." + entry.getKey(), new java.util.ArrayList<>(entry.getValue()));
        }
        for (Map.Entry<String, Map<String, Long>> entry : biomeTicks.entrySet()) {
            for (Map.Entry<String, Long> inner : entry.getValue().entrySet()) {
                yaml.set("biomes." + entry.getKey() + "." + inner.getKey(), inner.getValue());
            }
        }
        yaml.set("licensed", new java.util.ArrayList<>(licensed));
        for (Map.Entry<String, Integer> entry : purchaseCount.entrySet()) {
            yaml.set("purchases." + entry.getKey(), entry.getValue());
        }
        try {
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("保存 shop-progress.yml 失败: " + exception);
        }
    }

    /* ------------------------------------------------------------------ 使用权限与累计购买 */

    public boolean hasLicense(UUID uuid) {
        return licensed.contains(uuid.toString());
    }

    public void grantLicense(UUID uuid) {
        licensed.add(uuid.toString());
    }

    public int purchaseCount(UUID uuid) {
        return purchaseCount.getOrDefault(uuid.toString(), 0);
    }

    public void addPurchaseCount(UUID uuid) {
        purchaseCount.merge(uuid.toString(), 1, Integer::sum);
    }

    /* ------------------------------------------------------------------ 维度 */

    public void markDimension(UUID uuid, World.Environment environment) {
        if (environment == null) {
            return;
        }
        dimensions.computeIfAbsent(uuid.toString(), key -> new HashSet<>()).add(environment.name());
    }

    public boolean hasDimension(UUID uuid, String environmentName) {
        if (environmentName == null || environmentName.isBlank()) {
            return true;
        }
        return dimensions.getOrDefault(uuid.toString(), Set.of())
                .contains(environmentName.trim().toUpperCase(Locale.ROOT));
    }

    /* ------------------------------------------------------------------ 群系 */

    public void addBiomeTicks(UUID uuid, String biomeName, long ticks) {
        if (biomeName == null || ticks <= 0L) {
            return;
        }
        biomeTicks.computeIfAbsent(uuid.toString(), key -> new HashMap<>())
                .merge(biomeName, ticks, Long::sum);
    }

    /** 某个群系名(含关键词匹配)累计了多少 tick。 */
    public long ticksInBiome(UUID uuid, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return 0L;
        }
        Map<String, Long> map = biomeTicks.get(uuid.toString());
        if (map == null) {
            return 0L;
        }
        String needle = keyword.trim().toUpperCase(Locale.ROOT);
        long total = 0L;
        for (Map.Entry<String, Long> entry : map.entrySet()) {
            if (entry.getKey().toUpperCase(Locale.ROOT).contains(needle)) {
                total += entry.getValue();
            }
        }
        return total;
    }

    /** 累计 tick 换算成小时。 */
    public static double toHours(long ticks) {
        return ticks / 20.0D / 3600.0D;
    }

    /** 有哪些群系记录,给日志/调试用。 */
    public int biomeCount(UUID uuid) {
        Map<String, Long> map = biomeTicks.get(uuid.toString());
        return map == null ? 0 : map.size();
    }
}
