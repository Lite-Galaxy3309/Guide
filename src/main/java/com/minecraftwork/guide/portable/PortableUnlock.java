package com.minecraftwork.guide.portable;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.util.Text;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 配方解锁:Guide 管理的每个配方都要先花经验等级买断,否则合不出来。
 *
 * <p>数据存在 {@code recipe-unlocks.yml},按玩家 UUID 记录已解锁的类型。
 * 管理员(OP 或 {@code guide.unlock.admin})永远视为全解锁。</p>
 */
public final class PortableUnlock {

    private final GuidePlugin plugin;
    private final File file;

    /** UUID -> 已解锁的类型 id。 */
    private final Map<String, Set<String>> unlocked = new HashMap<>();

    public PortableUnlock(GuidePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "recipe-unlocks.yml");
    }

    /* ------------------------------------------------------------------ 读写 */

    public void load() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("无法创建数据目录,配方解锁状态不会保存。");
        }
        unlocked.clear();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("unlocked");
        if (root == null) {
            return;
        }
        for (String uuid : root.getKeys(false)) {
            unlocked.put(uuid, new HashSet<>(root.getStringList(uuid)));
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, Set<String>> entry : unlocked.entrySet()) {
            yaml.set("unlocked." + entry.getKey(), new java.util.ArrayList<>(entry.getValue()));
        }
        try {
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("保存 recipe-unlocks.yml 失败: " + exception);
        }
    }

    /* ------------------------------------------------------------------ 规则 */

    public boolean enabled() {
        return plugin.getConfig().getBoolean("recipe-unlock.enabled", true);
    }

    public int costLevels() {
        return Math.max(0, plugin.getConfig().getInt("recipe-unlock.cost-levels", 30));
    }

    public boolean isAdmin(Player player) {
        return player.isOp() || player.hasPermission("guide.unlock.admin");
    }

    /** 该玩家是否已解锁这个配方。 */
    public boolean isUnlocked(Player player, PortableType type) {
        if (isAdmin(player) || !enabled()) {
            return true;
        }
        Set<String> set = unlocked.get(player.getUniqueId().toString());
        return set != null && set.contains(type.id());
    }

    /** 已解锁的数量(给菜单显示)。 */
    public int unlockedCount(Player player) {
        Set<String> set = unlocked.get(player.getUniqueId().toString());
        return set == null ? 0 : set.size();
    }

    /** 按自定义 id 判断是否已解锁(用于非便携道具的配方,例如盔甲鞘翅)。 */
    public boolean isUnlocked(Player player, String id) {
        if (isAdmin(player) || !enabled()) {
            return true;
        }
        java.util.Set<String> set = unlocked.get(player.getUniqueId().toString());
        return set != null && set.contains(id);
    }

    /**
     * 按自定义 id 花等级解锁一个配方。
     *
     * @return true 表示现在已解锁
     */
    public boolean unlock(Player player, String id, String displayName) {
        if (isUnlocked(player, id)) {
            return true;
        }
        final int need = costLevels();
        if (!com.minecraftwork.guide.util.Experience.chargeLevels(player, need)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player,
                    "&c等级不足:解锁 &f{} &c的配方需要 &f{} &c级,你只有 &f{} &c级。",
                    displayName, need, player.getLevel()));
            return false;
        }
        unlocked.computeIfAbsent(player.getUniqueId().toString(), key -> new java.util.HashSet<>()).add(id);
        save();
        return true;
    }

    /**
     * 花经验等级解锁一个配方。
     *
     * @return true 表示现在已解锁
     */
    public boolean unlock(Player player, PortableType type) {
        // 已解锁直接返回:狂点 / Shift 连点都不会重复扣
        if (isUnlocked(player, type)) {
            return true;
        }
        int need = costLevels();
        String name = plugin.lang().get(player, type.displayName());
        if (!com.minecraftwork.guide.util.Experience.chargeLevels(player, need)) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player,
                    "&c等级不足:解锁 &f{} &c的配方需要 &f{} &c级,你只有 &f{} &c级。",
                    name, need, player.getLevel()));
            return false;
        }
        unlocked.computeIfAbsent(player.getUniqueId().toString(), key -> new HashSet<>())
                .add(type.id());
        save();
        if (need > 0) {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player,
                    "&a已解锁 &f{} &a的配方,消耗 &f{} &a级经验。", name, need));
        } else {
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player,
                    "&a已解锁 &f{} &a的配方。", name));
        }
        return true;
    }
}
