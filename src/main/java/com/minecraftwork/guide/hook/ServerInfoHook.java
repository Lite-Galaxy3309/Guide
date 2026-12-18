package com.minecraftwork.guide.hook;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/**
 * 打开 ServerInfo 的箱子菜单。
 *
 * <p>调用链(全部反射,编译期不依赖 ServerInfo):</p>
 * <pre>
 *   ServerInfoPlugin plugin = (ServerInfoPlugin) Bukkit.getPluginManager().getPlugin("ServerInfo");
 *   MenuManager manager   = plugin.menuManager();
 *   MenuType    main      = MenuType.valueOf("MAIN");
 *   manager.open(player, main, 0, null);
 * </pre>
 *
 * <p>权限方面双重保险:{@link #canUse} 先按 {@code serverinfo.gui} 判断,
 * 而 ServerInfo 自己的 {@code MenuManager#open} 还会再校验一次
 * {@code serverinfo.gui} / {@code serverinfo.hardware}。因此普通玩家
 * 即使点进来,也只能看到 ServerInfo 允许他看的页面 —— 管理员天然拥有全部页面。</p>
 */
public final class ServerInfoHook implements PluginHook {

    private final GuidePlugin plugin;

    public ServerInfoHook(GuidePlugin guidePlugin) {
        this.plugin = guidePlugin;
    }

    @Override
    public String pluginName() {
        return "ServerInfo";
    }

    @Override
    public boolean available() {
        return targetPlugin() != null;
    }

    private Plugin targetPlugin() {
        Plugin target = Bukkit.getPluginManager().getPlugin("ServerInfo");
        if (target == null || !target.isEnabled()) {
            return null;
        }
        return target;
    }

    @Override
    public boolean canUse(Player player) {
        if (!available()) {
            return false;
        }
        // 管理员限制:配置开启时,只有 OP 才能在便民菜单里看到入口
        if (plugin.setting("gui.require-op-for-serverinfo", true) && !player.isOp()) {
            return false;
        }
        // 同时要求玩家真的拥有 ServerInfo 的基础菜单权限
        return player.hasPermission("serverinfo.gui");
    }

    @Override
    public String unavailableReason(Player player) {
        if (!available()) {
            return plugin.lang().get(player, "&7未安装 &fServerInfo &7插件");
        }
        if (!player.hasPermission("serverinfo.gui")) {
            return plugin.lang().get(player, "&7你没有 &fserverinfo.gui &7权限");
        }
        return plugin.lang().get(player, "&7仅管理员可用");
    }

    @Override
    public boolean open(Player player) {
        Plugin target = targetPlugin();
        if (target == null) {
            return false;
        }
        try {
            // 取 MenuManager
            Method menuManagerMethod = target.getClass().getMethod("menuManager");
            Object menuManager = menuManagerMethod.invoke(target);
            if (menuManager == null) {
                return false;
            }

            // 取 MenuType.MAIN 枚举常量
            Class<?> menuTypeClass = Class.forName("com.minecraftwork.serverinfo.gui.MenuType");
            Object mainType = null;
            for (Object constant : menuTypeClass.getEnumConstants()) {
                if ("MAIN".equals(((Enum<?>) constant).name())) {
                    mainType = constant;
                    break;
                }
            }
            if (mainType == null) {
                return false;
            }

            // open(Player, MenuType, int page, String context)
            Method openMethod = menuManager.getClass().getMethod(
                    "open", Player.class, menuTypeClass, int.class, String.class);
            openMethod.invoke(menuManager, player, mainType, 0, null);
            return true;
        } catch (Throwable throwable) {
            PluginHook.reportFailure(plugin, "ServerInfo 菜单", throwable);
            return false;
        }
    }
}
