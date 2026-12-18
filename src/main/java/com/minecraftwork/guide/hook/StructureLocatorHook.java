package com.minecraftwork.guide.hook;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/**
 * 打开 StructureLocator 的结构定位菜单。
 *
 * <p>StructureLocator 自带箱子菜单(维度 → 结构 → 变种),所以这里直接反射进它的
 * {@code menus().openDimensions(Player)},不在 Guide 里重画一套,免得两边逻辑走偏。
 * 万一那个方法签名对不上,退回它的 {@code /slocate} 指令。</p>
 */
public final class StructureLocatorHook implements PluginHook {

    private final GuidePlugin plugin;

    public StructureLocatorHook(GuidePlugin guidePlugin) {
        this.plugin = guidePlugin;
    }

    @Override
    public String pluginName() {
        return "StructureLocator";
    }

    private Plugin targetPlugin() {
        Plugin target = Bukkit.getPluginManager().getPlugin("StructureLocator");
        if (target == null || !target.isEnabled()) {
            return null;
        }
        return target;
    }

    @Override
    public boolean available() {
        return targetPlugin() != null;
    }

    @Override
    public boolean canUse(Player player) {
        return available() && player.hasPermission("structurelocator.use");
    }

    @Override
    public String unavailableReason(Player player) {
        if (!available()) {
            return plugin.lang().get(player, "&7未安装 &fStructureLocator &7插件");
        }
        return plugin.lang().get(player, "&7你没有 &fstructurelocator.use &7权限");
    }

    /** 读取 StructureLocator 配的单次消耗等级;读不到返回 -1。 */
    public int costLevels() {
        Plugin target = targetPlugin();
        if (target == null) {
            return -1;
        }
        try {
            Object config = target.getClass().getMethod("config").invoke(target);
            if (config == null) {
                return -1;
            }
            Object value = config.getClass().getMethod("costLevels").invoke(config);
            return value instanceof Integer cost ? cost : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    @Override
    public boolean open(Player player) {
        Plugin target = targetPlugin();
        if (target == null) {
            return false;
        }

        // 首选:直接进它自己的菜单
        try {
            Object menus = target.getClass().getMethod("menus").invoke(target);
            if (menus != null) {
                Method openDimensions = menus.getClass().getMethod("openDimensions", Player.class);
                openDimensions.invoke(menus, player);
                return true;
            }
        } catch (NoSuchMethodException missing) {
            // 版本对不上,走指令兜底
        } catch (Throwable throwable) {
            PluginHook.reportFailure(plugin, "StructureLocator 菜单", throwable);
        }

        // 兜底:它自己的指令
        try {
            return Bukkit.dispatchCommand(player, "slocate");
        } catch (Throwable throwable) {
            PluginHook.reportFailure(plugin, "StructureLocator 指令", throwable);
            return false;
        }
    }
}
