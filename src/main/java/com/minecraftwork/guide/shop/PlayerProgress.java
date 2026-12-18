package com.minecraftwork.guide.shop;

import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 玩家进度:游玩时长与「死亡界面分数」。
 *
 * <p>游玩时长走公开 API {@link Statistic#PLAY_ONE_MINUTE}(单位是 <b>tick</b>,
 * 除以 20 得秒,再除以 3600 得小时)。</p>
 *
 * <p><b>分数</b>:死亡界面显示的那个 Score 在 Bukkit 1.20.1 里<b>没有任何公开接口</b>
 * (javap 确认 {@code Player}/{@code OfflinePlayer} 都没有 {@code getScore()})。
 * 所以这里用反射读服务端实体的 {@code getScore()} / {@code score} 字段;
 * 读不到就返回 {@code -1},上层会把「分数」这一维度**整体忽略**而不是把所有人锁死。</p>
 */
public final class PlayerProgress {

    private PlayerProgress() {
    }

    /** 游玩时长(小时),保留小数。 */
    public static double playtimeHours(Player player) {
        try {
            int ticks = player.getStatistic(Statistic.PLAY_ONE_MINUTE);
            return ticks / 20.0D / 3600.0D;
        } catch (Throwable throwable) {
            return 0.0D;
        }
    }

    /**
     * 死亡界面显示的分数。
     *
     * @return 分数;读不到返回 -1
     */
    public static int deathScore(Player player) {
        Object handle;
        try {
            Method getHandle = player.getClass().getMethod("getHandle");
            handle = getHandle.invoke(player);
        } catch (Throwable throwable) {
            return -1;
        }
        if (handle == null) {
            return -1;
        }
        Class<?> type = handle.getClass();
        // 1) 无参 getScore()
        try {
            Method getScore = type.getMethod("getScore");
            Object value = getScore.invoke(handle);
            if (value instanceof Integer score) {
                return score;
            }
        } catch (Throwable ignored) {
            // 继续尝试字段
        }
        // 2) 直接读 score 字段(含父类)
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField("score");
                field.setAccessible(true);
                return field.getInt(handle);
            } catch (Throwable ignored) {
                // 往上找
            }
        }
        return -1;
    }

    /** 把小时数格式化成「1234.5 小时」。 */
    public static String formatHours(double hours) {
        return String.format(java.util.Locale.ROOT, "%.0f", Math.max(0.0D, hours));
    }
}
