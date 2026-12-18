package com.minecraftwork.guide.util;

import org.bukkit.entity.Player;

/**
 * 经验相关的工具。
 *
 * <p><b>为什么不能直接 {@code setLevel(level - n)}</b>:这样只改了等级数字,
 * 当前等级里已经攒的那截经验条会原封不动留下来。玩家只要在「差一点点升级」时去扣,
 * 就能把小数部分反复白嫖,等于每次折扣一部分。正确做法是把等级与经验条一起清零,
 * 再把剩余的整级补回去。</p>
 */
public final class Experience {

    private Experience() {
    }

    /**
     * 从 0 级升到该等级所需的累计经验点(与原版公式一致)。
     *
     * <ul>
     *   <li>0 ~ 16 级:level² + 6·level</li>
     *   <li>17 ~ 31 级:2.5·level² − 40.5·level + 360</li>
     *   <li>32 级以上:4.5·level² − 162.5·level + 2220</li>
     * </ul>
     */
    public static int xpAtLevel(int level) {
        if (level <= 0) {
            return 0;
        }
        if (level <= 16) {
            return level * level + 6 * level;
        }
        if (level <= 31) {
            return (int) Math.floor(2.5D * level * level - 40.5D * level + 360D);
        }
        return (int) Math.floor(4.5D * level * level - 162.5D * level + 2220D);
    }

    /**
     * 扣除经验等级。
     *
     * <p>流程:等级清零 → 经验条清零 → 补回剩余整级 → 校正 {@code totalExperience}。</p>
     *
     * @param levels 要扣的等级数
     * @return {@code false} 表示等级不够,未做任何扣除
     */
    public static boolean chargeLevels(Player player, int levels) {
        if (levels <= 0) {
            return true;
        }
        int current = player.getLevel();
        if (current < levels) {
            return false;
        }
        int remaining = current - levels;

        player.setLevel(0);
        player.setExp(0);
        player.setLevel(remaining);
        // 商店是按「经验点」计价的,不校正 totalExperience 会越走越飘
        player.setTotalExperience(xpAtLevel(remaining));
        return true;
    }

    /**
     * 退还经验等级(失败退款用),同样走「清零再补回」的路径。
     */
    public static void refundLevels(Player player, int levels) {
        if (levels <= 0) {
            return;
        }
        int target = player.getLevel() + levels;
        player.setLevel(0);
        player.setExp(0);
        player.setLevel(target);
        player.setTotalExperience(xpAtLevel(target));
    }
}
