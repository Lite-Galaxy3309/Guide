package com.minecraftwork.guide.hook;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * SimpleHomes 集成钩子。
 *
 * <p>SimpleHomes 同样 <b>没有箱子界面</b>(只有 sethome / delhome / home / homelist 指令),
 * 所以 Guide 自己画家园列表,数据通过反射读它的 {@code Cache},动作则派发它的指令。</p>
 *
 * <p><b>读取路径:</b>{@code simplexity.simplehomes.saving.Cache.getInstance()}
 * 的 {@code getPlayerHomes(UUID)} 返回 {@code List<Home>},
 * 其中 {@code Home} 是 record,用 {@code name()} / {@code location()} 取值。
 * 该方法在玩家没有家园时返回空列表(不会返回 null),并且自带缓存。</p>
 *
 * <p><b>动作路径:</b>一律 {@link Bukkit#dispatchCommand}。
 * 家园数量上限、黑名单方块、传送延迟与安全检测都归 SimpleHomes 管,
 * 自己调 {@code setPlayerHome} 会绕过这些校验(例如超过上限也能建家园),所以不那样做。</p>
 */
public final class SimpleHomesHook implements PluginHook {

    /** 一个家园的只读视图。 */
    public record HomeView(String name, Location location) {
    }

    private final GuidePlugin plugin;

    public SimpleHomesHook(GuidePlugin guidePlugin) {
        this.plugin = guidePlugin;
    }

    @Override
    public String pluginName() {
        return "SimpleHomes";
    }

    @Override
    public boolean available() {
        return targetPlugin() != null;
    }

    private Plugin targetPlugin() {
        Plugin target = Bukkit.getPluginManager().getPlugin("SimpleHomes");
        if (target == null || !target.isEnabled()) {
            return null;
        }
        return target;
    }

    @Override
    public boolean canUse(Player player) {
        return available() && player.hasPermission("guide.homes");
    }

    @Override
    public String unavailableReason(Player player) {
        if (!available()) {
            return plugin.lang().get(player, "&7未安装 &fSimpleHomes &7插件");
        }
        return plugin.lang().get(player, "&7你没有 &fguide.homes &7权限");
    }

    @Override
    public boolean open(Player player) {
        if (!available()) {
            return false;
        }
        plugin.homesMenu().openList(player, 0);
        return true;
    }

    // ------------------------------------------------------------------ 读取家园

    /** 取得 SimpleHomes 的 Cache 单例;失败返回 null。 */
    private Object cache() {
        Plugin target = targetPlugin();
        if (target == null) {
            return null;
        }
        try {
            // 用插件自己的类加载器,否则本插件看不到它的类
            ClassLoader loader = target.getClass().getClassLoader();
            Class<?> cacheClass = Class.forName("simplexity.simplehomes.saving.Cache", true, loader);
            return cacheClass.getMethod("getInstance").invoke(null);
        } catch (Throwable throwable) {
            PluginHook.reportFailure(plugin, "SimpleHomes 缓存", throwable);
            return null;
        }
    }

    /**
     * 读取玩家的家园列表(按名字排序)。
     *
     * <p>任何反射失败都退化成空列表,菜单会显示"还没有家园",不会把异常抛给玩家。</p>
     */
    public List<HomeView> homes(Player player) {
        List<HomeView> out = new ArrayList<>();
        Object cache = cache();
        if (cache == null) {
            return out;
        }
        try {
            Method getPlayerHomes = cache.getClass().getMethod("getPlayerHomes", UUID.class);
            Object result = getPlayerHomes.invoke(cache, player.getUniqueId());
            if (!(result instanceof List<?> list)) {
                return out;
            }
            for (Object element : list) {
                if (element == null) {
                    continue;
                }
                Method nameMethod = element.getClass().getMethod("name");
                Method locationMethod = element.getClass().getMethod("location");
                Object name = nameMethod.invoke(element);
                Object location = locationMethod.invoke(element);
                if (location instanceof Location loc) {
                    out.add(new HomeView(String.valueOf(name), loc));
                }
            }
        } catch (Throwable throwable) {
            PluginHook.reportFailure(plugin, "SimpleHomes 家园列表", throwable);
            return new ArrayList<>();
        }
        out.sort(Comparator.comparing(HomeView::name, String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    /** 家园数量。 */
    public int homeCount(Player player) {
        return homes(player).size();
    }

    /** 是否已经有同名的家园。 */
    public boolean hasHome(Player player, String name) {
        for (HomeView home : homes(player)) {
            if (home.name().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 家园数量上限。
     *
     * <p>和 SimpleHomes 一样按权限节点判定:{@code homes.count.bypass} 表示无限,
     * 否则取授予的最大 {@code homes.count.<数字>},都没有就用配置里的默认值。</p>
     *
     * @return 上限值;{@code -1} 表示无限
     */
    public int maxHomes(Player player) {
        if (player.hasPermission("homes.count.bypass")) {
            return -1;
        }
        for (int i = 100; i >= 1; i--) {
            if (player.hasPermission("homes.count." + i)) {
                return i;
            }
        }
        return defaultMaxHomeCount();
    }

    /** 读 SimpleHomes 配置里的 default-max-home-count。 */
    private int defaultMaxHomeCount() {
        Plugin target = targetPlugin();
        if (target == null) {
            return 3;
        }
        try {
            ClassLoader loader = target.getClass().getClassLoader();
            Class<?> handlerClass = Class.forName("simplexity.simplehomes.configs.ConfigHandler", true, loader);
            Object handler = handlerClass.getMethod("getInstance").invoke(null);
            Object value = handlerClass.getMethod("getDefaultMaxHomeCount").invoke(handler);
            if (value instanceof Integer max) {
                return max;
            }
        } catch (Throwable ignored) {
            // 版本差异:退回常见默认值
        }
        return 3;
    }

    /**
     * 给"设置家园"按钮挑一个没被占用的名字。
     *
     * <p>玩家一个家园都没有时返回 {@code null},让 SimpleHomes 用它在配置里的默认家园名
     * ({@code default-home-name});已经有家园时依次尝试 home、home2、home3……</p>
     */
    public String suggestName(Player player) {
        List<HomeView> existing = homes(player);
        if (existing.isEmpty()) {
            return null;
        }
        Set<String> taken = new HashSet<>();
        for (HomeView home : existing) {
            taken.add(home.name().toLowerCase(Locale.ROOT));
        }
        if (!taken.contains("home")) {
            return "home";
        }
        for (int i = 2; i <= 500; i++) {
            String candidate = "home" + i;
            if (!taken.contains(candidate)) {
                return candidate;
            }
        }
        return "home" + (System.currentTimeMillis() % 100000L);
    }

    // ------------------------------------------------------------------ 动作转发

    /** 代玩家执行一条 SimpleHomes 指令。 */
    public boolean dispatch(Player player, String command) {
        try {
            return Bukkit.dispatchCommand(player, command);
        } catch (Throwable throwable) {
            PluginHook.reportFailure(plugin, "SimpleHomes 指令 /" + command, throwable);
            return false;
        }
    }

    /** 传送到指定家园:{@code /home <名字>}。 */
    public boolean teleport(Player player, String name) {
        return dispatch(player, "home " + name);
    }

    /** 在当前位置设置家园:{@code /sethome [名字]}。 */
    public boolean setHome(Player player, String name) {
        if (name == null || name.isEmpty()) {
            return dispatch(player, "sethome");
        }
        return dispatch(player, "sethome " + name);
    }

    /** 删除指定家园:{@code /delhome <名字>}。 */
    public boolean deleteHome(Player player, String name) {
        return dispatch(player, "delhome " + name);
    }
}
