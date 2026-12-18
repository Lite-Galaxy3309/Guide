package com.minecraftwork.guide.hook;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * SimpleTpa 集成钩子。
 *
 * <p>SimpleTpa <b>本身没有任何箱子界面</b>(全部功能都是指令),所以 Guide 自己画界面,
 * 通过这里读写它的状态、并代替玩家执行它的指令。</p>
 *
 * <p><b>为什么不直接调它的内部方法:</b>发送请求、接受、传送这些动作牵扯到冷却、屏蔽名单、
 * 禁用世界、隐身检测、传送延迟、音效与消息等一大堆规则,自己重写一遍必然和原插件行为不一致。
 * 因此动作一律走 {@link Bukkit#dispatchCommand} 复用它的指令执行链,
 * 权限与冷却也由它自己判定;只有"显示用"的状态才通过反射读取。</p>
 *
 * <p><b>反射要点:</b>SimpleTpa 由独立的 PluginClassLoader 加载,
 * 所以必须从它自己的 {@code Class} 上取字段,不能用本插件的类加载器。
 * 读到的类型都是 JDK 的 {@code Map}/{@code List}/{@code UUID} 与 Bukkit 的 {@code Location},
 * 这些由服务端共享加载,可以直接强转。</p>
 */
public final class SimpleTpaHook implements PluginHook {

    private final GuidePlugin plugin;

    public SimpleTpaHook(GuidePlugin guidePlugin) {
        this.plugin = guidePlugin;
    }

    @Override
    public String pluginName() {
        return "SimpleTpa";
    }

    @Override
    public boolean available() {
        return targetPlugin() != null;
    }

    private Plugin targetPlugin() {
        Plugin target = Bukkit.getPluginManager().getPlugin("SimpleTpa");
        if (target == null || !target.isEnabled()) {
            return null;
        }
        return target;
    }

    @Override
    public boolean canUse(Player player) {
        return available() && player.hasPermission("guide.tpa");
    }

    @Override
    public String unavailableReason(Player player) {
        if (!available()) {
            return plugin.lang().get(player, "&7未安装 &fSimpleTpa &7插件");
        }
        return plugin.lang().get(player, "&7你没有 &fguide.tpa &7权限");
    }

    @Override
    public boolean open(Player player) {
        if (!available()) {
            return false;
        }
        plugin.tpaMenu().openHome(player);
        return true;
    }

    // ------------------------------------------------------------------ 状态读取

    /** SimpleTpa 的 StorageClass 实例(存放所有请求/冷却/返回点)。 */
    private Object storage() {
        Plugin target = targetPlugin();
        if (target == null) {
            return null;
        }
        try {
            Field field = target.getClass().getField("storage");
            return field.get(target);
        } catch (Throwable throwable) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<UUID, UUID> uuidMap(String name) {
        Object storage = storage();
        if (storage == null) {
            return Collections.emptyMap();
        }
        try {
            Object value = storage.getClass().getField(name).get(storage);
            if (value instanceof Map<?, ?> map) {
                return (Map<UUID, UUID>) map;
            }
        } catch (Throwable ignored) {
            // 字段不存在(插件版本差异)——当作空处理
        }
        return Collections.emptyMap();
    }

    @SuppressWarnings("unchecked")
    private Map<UUID, Location> locationMap(String name) {
        Object storage = storage();
        if (storage == null) {
            return Collections.emptyMap();
        }
        try {
            Object value = storage.getClass().getField(name).get(storage);
            if (value instanceof Map<?, ?> map) {
                return (Map<UUID, Location>) map;
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyMap();
    }

    @SuppressWarnings("unchecked")
    private List<UUID> uuidList(String name) {
        Object storage = storage();
        if (storage == null) {
            return Collections.emptyList();
        }
        try {
            Object value = storage.getClass().getField(name).get(storage);
            if (value instanceof List<?> list) {
                return (List<UUID>) list;
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    /** 反向查找:value 等于给定 UUID 的键。 */
    private static UUID reverseLookup(Map<UUID, UUID> map, UUID value) {
        for (Map.Entry<UUID, UUID> entry : map.entrySet()) {
            if (value.equals(entry.getValue())) {
                return entry.getKey();
            }
        }
        return null;
    }

    /**
     * 收到的 {@code /tpa} 请求是谁发的。
     *
     * <p>SimpleTpa 的 {@code tpaRequest} 是 <b>接收者 -&gt; 发起者</b> 的映射
     * (键是点接受的那个人),所以这里用玩家自己的 UUID 去 get。</p>
     *
     * @return 发起者 UUID;没有请求时为 {@code null}
     */
    public UUID incomingTpa(Player player) {
        return uuidMap("tpaRequest").get(player.getUniqueId());
    }

    /** 收到的 {@code /tpahere} 请求(对方想过来)是谁发的。 */
    public UUID incomingTpaHere(Player player) {
        return uuidMap("tpaHereRequest").get(player.getUniqueId());
    }

    /** 收到的 {@code /tpahereall} 广播请求是谁发的。 */
    public UUID incomingTpaHereAll(Player player) {
        return uuidMap("tpaHereAllRequest").get(player.getUniqueId());
    }

    /** 我发出的 {@code /tpa} 请求指向谁;没有则为 {@code null}。 */
    public UUID outgoingTpa(Player player) {
        return reverseLookup(uuidMap("tpaRequest"), player.getUniqueId());
    }

    /** 我发出的 {@code /tpahere} 请求指向谁;没有则为 {@code null}。 */
    public UUID outgoingTpaHere(Player player) {
        return reverseLookup(uuidMap("tpaHereRequest"), player.getUniqueId());
    }

    /** 收到的待处理请求总数(最多 3 个:普通 / 过来 / 广播)。 */
    public int incomingCount(Player player) {
        int count = 0;
        if (incomingTpa(player) != null) {
            count++;
        }
        if (incomingTpaHere(player) != null) {
            count++;
        }
        if (incomingTpaHereAll(player) != null) {
            count++;
        }
        return count;
    }

    /** 是否处于"允许别人传送请求"状态(被 /tpatoggle 关掉时为 false)。 */
    public boolean tpaEnabled(Player player) {
        return !uuidList("tpaToggled").contains(player.getUniqueId());
    }

    /** 是否开启了自动接受请求。 */
    public boolean autoAccept(Player player) {
        return uuidList("tpAuto").contains(player.getUniqueId());
    }

    /** 是否有可返回的上一地点(决定 /back 能不能用)。 */
    public boolean hasBackPoint(Player player) {
        return locationMap("backCommandLocation").containsKey(player.getUniqueId());
    }

    /** 上一地点的坐标;没有则为 {@code null}。 */
    public Location backPoint(Player player) {
        return locationMap("backCommandLocation").get(player.getUniqueId());
    }

    /** 玩家屏蔽过的 UUID 列表。 */
    public List<UUID> ignoredPlayers(Player player) {
        Object storage = storage();
        if (storage == null) {
            return Collections.emptyList();
        }
        try {
            Object value = storage.getClass().getField("tpaIgnoredPlayers").get(storage);
            if (value instanceof Map<?, ?> map && map.get(player.getUniqueId()) instanceof List<?> list) {
                List<UUID> out = new ArrayList<>();
                for (Object element : list) {
                    if (element instanceof UUID id) {
                        out.add(id);
                    }
                }
                return out;
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    /** 玩家是否屏蔽了某人。 */
    public boolean ignores(Player player, UUID other) {
        return ignoredPlayers(player).contains(other);
    }

    /** 玩家是否处于隐身状态(隐身玩家不显示在选择列表里)。 */
    public boolean isVanished(Player player) {
        Plugin target = targetPlugin();
        if (target == null) {
            return false;
        }
        try {
            Field field = target.getClass().getField("utils");
            Object utils = field.get(target);
            if (utils == null) {
                return false;
            }
            Method method = utils.getClass().getMethod("isVanished", Player.class);
            Object result = method.invoke(utils, player);
            return result instanceof Boolean vanished && vanished;
        } catch (Throwable throwable) {
            // 检测依赖缺失或版本差异:当作没隐身
            return false;
        }
    }

    // ------------------------------------------------------------------ 动作转发

    /**
     * 代玩家执行一条 SimpleTpa 指令。
     *
     * <p>以玩家身份派发,权限、冷却、屏蔽、禁用世界等判定全部由 SimpleTpa 自己完成,
     * 失败时它也会给玩家发它自己的提示消息。</p>
     *
     * @return 指令存在并成功派发为 true;指令不存在(未安装)为 false
     */
    public boolean dispatch(Player player, String command) {
        try {
            return Bukkit.dispatchCommand(player, command);
        } catch (Throwable throwable) {
            PluginHook.reportFailure(plugin, "SimpleTpa 指令 /" + command, throwable);
            return false;
        }
    }

    /** 请求传送到目标玩家:{@code /tpa <玩家>}。 */
    public boolean request(Player player, String targetName) {
        return dispatch(player, "tpa " + targetName);
    }

    /** 请求目标玩家传送过来:{@code /tpahere <玩家>}。 */
    public boolean requestHere(Player player, String targetName) {
        return dispatch(player, "tpahere " + targetName);
    }

    /** 广播请求所有人过来:{@code /tpahereall}。 */
    public boolean requestHereAll(Player player) {
        return dispatch(player, "tpahereall");
    }

    /** 接受待处理请求:{@code /tpaccept}。 */
    public boolean accept(Player player) {
        return dispatch(player, "tpaccept");
    }

    /** 拒绝待处理请求:{@code /tpdeny}。 */
    public boolean deny(Player player) {
        return dispatch(player, "tpdeny");
    }

    /**
     * 取消自己发给某个玩家的请求:{@code /tpcancel <玩家>}。
     *
     * <p>SimpleTpa 的 {@code tpcancel} 需要一个玩家名参数(不接受无参形式),
     * 所以这里必须带上目标名字。</p>
     */
    public boolean cancel(Player player, String targetName) {
        return dispatch(player, "tpcancel " + targetName);
    }

    /** 回到上一地点:{@code /back}。 */
    public boolean back(Player player) {
        return dispatch(player, "back");
    }

    /** 开关"接受传送请求":{@code /tpatoggle}。 */
    public boolean toggle(Player player) {
        return dispatch(player, "tpatoggle");
    }

    /** 开关"自动接受请求":{@code /tpauto}。 */
    public boolean toggleAuto(Player player) {
        return dispatch(player, "tpauto");
    }

    /** 屏蔽/取消屏蔽某人:{@code /tpaignore <玩家>}。 */
    public boolean ignore(Player player, String targetName) {
        return dispatch(player, "tpaignore " + targetName);
    }
}
