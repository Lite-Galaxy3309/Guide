package com.minecraftwork.guide.util;

import java.util.HashMap;
import java.util.Map;

/**
 * 内置默认消息。
 *
 * <p>当 config.yml 缺键(玩家删改、旧版本配置残留)时作为兜底,
 * 保证插件在任何配置状态下都能正常出提示文本。</p>
 */
public final class Defaults {

    private static final Map<String, String> VALUES = new HashMap<>();

    static {
        VALUES.put("prefix", "&8[&bGuide&8] &r");
        VALUES.put("no-permission", "&c你没有权限使用该功能。");
        VALUES.put("player-only", "&c该功能只能由玩家使用。");
        VALUES.put("unknown-subcommand", "&c未知子指令 &f{input}&8,输入 &f/guide help &8查看帮助。");
        VALUES.put("reloaded", "&a配置已重新加载。");
        VALUES.put("gui-disabled", "&c便民菜单已在配置中关闭。");
        VALUES.put("player-not-found", "&c找不到玩家 &f{player}&c。");

        VALUES.put("bell-given", "&a已获得 &f便民铃铛&a,手持右键即可打开便民菜单。");
        VALUES.put("bell-given-other", "&a已给 &f{player} &a发放了便民铃铛。");
        VALUES.put("bell-received", "&a收到了一枚 &f便民铃铛&a,手持右键即可打开菜单。");
        VALUES.put("bell-exists", "&e你已经有一枚便民铃铛了,不必重复领取。");
        VALUES.put("bell-restored", "&a检测到你的便民铃铛不在身上,已自动补发一枚。");
        VALUES.put("bell-protected", "&c便民铃铛已被绑定,无法放进容器。");
        VALUES.put("bell-belongs-to-other", "&c这枚铃铛不属于你,无法使用。");
        VALUES.put("bell-inventory-full", "&c背包已满,请先腾出空位再领取。");

        VALUES.put("coords-header", "&8&m--------&r &b{player} 的位置与信息 &8&m--------");
        VALUES.put("coords-line-world", "&7所在世界 &8» &f{world}");
        VALUES.put("coords-line-xyz", "&7精确坐标 &8» &f{x}&7, &f{y}&7, &f{z}");
        VALUES.put("coords-line-block", "&7所在方块 &8» &f{x}&7, &f{y}&7, &f{z}");
        VALUES.put("coords-line-chunk", "&7区块坐标 &8» &f{x}&7, &f{z}");
        VALUES.put("coords-line-yaw", "&7朝向 &8» &f{facing} &7(偏航 &f{yaw}&7, 俯仰 &f{pitch}&7)");
        VALUES.put("coords-line-distance", "&7距世界出生点 &8» &f{distance} &7格");
        VALUES.put("coords-line-biome", "&7生物群系 &8» &f{biome}");
        VALUES.put("coords-line-footer", "&7提示 &8» &f按 F3 可查看更详细的位置信息");
        VALUES.put("coords-copied", "&a坐标已发送到聊天栏,可点击复制。");

        VALUES.put("profile-uuid", "&7UUID &8» &f{uuid}");
        VALUES.put("profile-group", "&7权限组 &8» &f{group}");
        VALUES.put("profile-health", "&7生命 &8» {health} &7/ &f{max}");
        VALUES.put("profile-food", "&7饱食度 &8» &f{food} &7/ &f20");
        VALUES.put("profile-level", "&7经验等级 &8» &f{level} &7(经验 &f{exp}&7)");
        VALUES.put("profile-gamemode", "&7游戏模式 &8» &f{gamemode}");
        VALUES.put("profile-ping", "&7延迟 &8» {ping} &7ms");
        VALUES.put("profile-balance", "&7游戏币 &8» &f{balance}");
        VALUES.put("profile-playtime", "&7累计在线 &8» &f{playtime}");
        VALUES.put("profile-first-played", "&7首次进入 &8» &f{first}");
        VALUES.put("profile-last-played", "&7上次进入 &8» &f{last}");
        VALUES.put("profile-status", "&7当前状态 &8» &f{status}");
    }

    private Defaults() {
    }

    public static String get(String path) {
        return VALUES.get(path);
    }
}
