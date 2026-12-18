package com.minecraftwork.guide.mechanic;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;

/**
 * 特殊机制:腐肉可以放进熔炉烧成皮革。
 *
 * <p><b>为什么用配方而不是事件:</b>原版熔炉根本不允许把腐肉放进燃料以外的槽位,
 * 因为没有任何配方需要它。所以光监听 {@code FurnaceSmeltEvent} 是没用的——
 * 事件永远不会触发。真正让熔炉「接受」腐肉的只有注册一条
 * {@link FurnaceRecipe},这样原版界面、漏斗、村民、配方书都会当成正常配方对待。</p>
 *
 * <p>开关在 {@code config.yml} 的 {@code furnace.rotten-flesh-leather},
 * 管理员可以在「管理员区域」里实时开关,也可以直接改配置后 {@code /guide reload}。</p>
 */
public final class FurnaceMechanic {

    /** 烧一个要 200 tick(10 秒),与原版铁锭一致。 */
    private static final int COOK_TICKS = 200;

    /** 经验给少一点,腐肉并不稀有。 */
    private static final float EXPERIENCE = 0.35F;

    private final GuidePlugin plugin;
    private final NamespacedKey key;

    public FurnaceMechanic(GuidePlugin plugin) {
        this.plugin = plugin;
        // 键名是稳定的,改名字会让旧存档里的配方书条目对不上,别动
        this.key = new NamespacedKey(plugin, "rotten_flesh_leather");
    }

    /** 配置里的开关状态。 */
    public boolean enabled() {
        return plugin.getConfig().getBoolean("furnace.rotten-flesh-leather", true);
    }

    /**
     * 按当前配置重新注册/注销配方。
     *
     * <p>先删后加:这样 {@code /guide reload} 之后不会出现「旧配方还在 + 新配方重复」
     * 的情况,也允许管理员来回切换开关。</p>
     */
    public void apply() {
        Bukkit.removeRecipe(key);
        if (!enabled()) {
            plugin.getLogger().info("特殊机制:腐肉烧皮革 已关闭。");
            return;
        }
        FurnaceRecipe recipe = new FurnaceRecipe(key, new ItemStack(Material.LEATHER),
                Material.ROTTEN_FLESH, EXPERIENCE, COOK_TICKS);
        boolean added = Bukkit.addRecipe(recipe);
        plugin.getLogger().info("特殊机制:腐肉烧皮革 " + (added ? "已启用。" : "注册失败,可能已被占用。"));
    }

    /** 插件卸载时把配方摘掉,免得关服后熔炉还能烧腐肉。 */
    public void unregister() {
        Bukkit.removeRecipe(key);
    }

    /** 这个机制用的配方键,给管理员界面显示用。 */
    public NamespacedKey key() {
        return key;
    }
}
