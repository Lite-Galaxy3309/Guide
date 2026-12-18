package com.minecraftwork.guide.hook;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/**
 * 打开 CraftGuide 的合成配方菜单。
 *
 * <p>CraftGuide 主类上正好有一个便捷方法 {@code openBrowser(Player)},
 * 直接反射调用它即可进入物品列表;权限按 {@code craftguide.use} 判断。</p>
 */
public final class CraftGuideHook implements PluginHook {

    private final GuidePlugin plugin;

    public CraftGuideHook(GuidePlugin guidePlugin) {
        this.plugin = guidePlugin;
    }

    @Override
    public String pluginName() {
        return "CraftGuide";
    }

    @Override
    public boolean available() {
        return targetPlugin() != null;
    }

    private Plugin targetPlugin() {
        Plugin target = Bukkit.getPluginManager().getPlugin("CraftGuide");
        if (target == null || !target.isEnabled()) {
            return null;
        }
        return target;
    }

    @Override
    public boolean canUse(Player player) {
        return available() && player.hasPermission("craftguide.use");
    }

    @Override
    public String unavailableReason(Player player) {
        if (!available()) {
            return plugin.lang().get(player, "&7未安装 &fCraftGuide &7插件");
        }
        return plugin.lang().get(player, "&7你没有 &fcraftguide.use &7权限");
    }

    @Override
    public boolean open(Player player) {
        Plugin target = targetPlugin();
        if (target == null) {
            return false;
        }
        try {
            // CraftGuidePlugin#openBrowser(Player) —— 打开默认物品列表
            Method openBrowser = target.getClass().getMethod("openBrowser", Player.class);
            openBrowser.invoke(target, player);
            return true;
        } catch (NoSuchMethodException missing) {
            // 版本差异兜底:直接调 BrowserGui#open(player, keys, query, page)
            return openViaBrowserGui(target, player);
        } catch (Throwable throwable) {
            PluginHook.reportFailure(plugin, "CraftGuide 菜单", throwable);
            return false;
        }
    }

    /** 兜底路径:自己组一份物品列表再交给 BrowserGui。 */
    private boolean openViaBrowserGui(Plugin target, Player player) {
        try {
            Method indexMethod = target.getClass().getMethod("index");
            Object index = indexMethod.invoke(target);
            Method browserMethod = target.getClass().getMethod("browserGui");
            Object browser = browserMethod.invoke(target);
            if (index == null || browser == null) {
                return false;
            }

            // onlyCraftable(): boolean
            boolean onlyCraftable = true;
            try {
                Object value = target.getClass().getMethod("onlyCraftable").invoke(target);
                if (value instanceof Boolean flag) {
                    onlyCraftable = flag;
                }
            } catch (NoSuchMethodException ignored) {
                // 老版本没有这个方法,默认只显示可合成物品
            }

            Method keysMethod = index.getClass().getMethod("keys", boolean.class);
            Object keys = keysMethod.invoke(index, onlyCraftable);

            Method open = browser.getClass().getMethod(
                    "open", Player.class, java.util.List.class, String.class, int.class);
            open.invoke(browser, player, keys, null, 0);
            return true;
        } catch (Throwable throwable) {
            PluginHook.reportFailure(plugin, "CraftGuide 菜单(兜底路径)", throwable);
            return false;
        }
    }
}
