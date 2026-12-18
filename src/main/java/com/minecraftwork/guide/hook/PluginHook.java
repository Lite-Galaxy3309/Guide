package com.minecraftwork.guide.hook;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * 集成钩子的统一接口。
 *
 * <p>Guide 通过反射调用其他插件的箱子菜单,因此不需要在编译期依赖它们;
 * 对应插件没装或版本对不上时,钩子返回 {@code false},便民菜单会给出提示。</p>
 */
public interface PluginHook {

    /** 被集成的插件名(用于日志与菜单展示)。 */
    String pluginName();

    /** 目标插件是否已安装并启用。 */
    boolean available();

    /** 玩家是否有权使用该集成功能。 */
    boolean canUse(Player player);

    /**
     * 为玩家打开被集成插件的菜单。
     *
     * @return true 表示成功打开
     */
    boolean open(Player player);

    /** 不可用 / 无权限时给玩家的说明文本(可为空)。 */
    String unavailableReason(Player player);

    /** 反射调用失败时,把底层异常记到 Guide 日志,便于排查。 */
    static void reportFailure(Plugin plugin, String what, Throwable throwable) {
        plugin.getLogger().warning("调用 " + what + " 失败: " + throwable);
    }
}
