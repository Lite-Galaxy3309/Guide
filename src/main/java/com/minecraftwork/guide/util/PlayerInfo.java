package com.minecraftwork.guide.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * 玩家位置与个人信息的格式化。
 *
 * <p>菜单与聊天栏共用这里的取值逻辑,保证两处显示一致。</p>
 */
public final class PlayerInfo {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private PlayerInfo() {
    }

    // ------------------------------------------------------------------ 坐标

    /** 精确坐标,保留一位小数:X, Y, Z。 */
    public static String exact(Location location) {
        return String.format(Locale.ROOT, "%.1f, %.1f, %.1f",
                location.getX(), location.getY(), location.getZ());
    }

    /** 所在方块坐标。 */
    public static String block(Location location) {
        return location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ();
    }

    /** 区块坐标。 */
    public static String chunk(Location location) {
        return (location.getBlockX() >> 4) + ", " + (location.getBlockZ() >> 4);
    }

    /** 面向的方位:北 / 南 / 东 / 西 等八个方向。 */
    public static String facing(Location location) {
        float yaw = location.getYaw();
        // Minecraft 中 yaw = 0 指向正南(+Z),顺时针增大
        double normalized = ((yaw % 360) + 360) % 360;
        String[] directions = {"南", "西南", "西", "西北", "北", "东北", "东", "东南"};
        int index = (int) Math.round(normalized / 45.0D) % 8;
        return directions[index];
    }

    /** 距世界出生点的水平距离。 */
    public static String spawnDistance(Location location) {
        Location spawn = location.getWorld().getSpawnLocation();
        double dx = location.getX() - spawn.getX();
        double dz = location.getZ() - spawn.getZ();
        return String.format(Locale.ROOT, "%.0f", Math.sqrt(dx * dx + dz * dz));
    }

    /**
     * 生物群系名称。
     *
     * <p>1.20 的 {@code getBiome()} 返回的是注册表键,跨版本差异较大,
     * 因此整段用 try/catch 包住,失败时回退为 {@code 未知}。</p>
     */
    public static String biome(Location location) {
        try {
            String key = location.getBlock().getBiome().getKey().getKey();
            return prettyName(key);
        } catch (Throwable throwable) {
            return "未知";
        }
    }

    /** 世界显示名,把 {@code world_nether} 之类的键变好看一点。 */
    public static String worldName(World world) {
        if (world == null) {
            return Lang.translate("未知");
        }
        String name = world.getName();
        return switch (world.getEnvironment()) {
            case NETHER -> Lang.translate("{} (下界)", name);
            case THE_END -> Lang.translate("{} (末地)", name);
            default -> name;
        };
    }

    // ------------------------------------------------------------------ 个人信息

    public static String gameMode(Player player) {
        return switch (player.getGameMode()) {
            case SURVIVAL -> "生存";
            case CREATIVE -> "创造";
            case ADVENTURE -> "冒险";
            case SPECTATOR -> "旁观";
        };
    }

    /** 生命值数值(带颜色代码),例如 {@code &a20.0}。 */
    public static String health(Player player) {
        double health = player.getHealth();
        double max = player.getMaxHealth();
        return healthColor(health, max) + String.format(Locale.ROOT, "%.1f", health);
    }

    /** 按剩余比例给出生命值颜色代码。 */
    public static String healthColor(double health, double max) {
        double safeMax = max > 0.0D ? max : 20.0D;
        if (health <= safeMax * 0.25D) {
            return "&c";
        }
        if (health <= safeMax * 0.6D) {
            return "&e";
        }
        return "&a";
    }

    public static String maxHealth(Player player) {
        try {
            return String.format(Locale.ROOT, "%.1f", player.getMaxHealth());
        } catch (Throwable throwable) {
            return "20.0";
        }
    }

    /** 延迟,带颜色分级。 */
    public static String ping(Player player) {
        int ping = player.getPing();
        String color;
        if (ping < 60) {
            color = "&a";
        } else if (ping < 150) {
            color = "&e";
        } else if (ping < 300) {
            color = "&6";
        } else {
            color = "&c";
        }
        return color + ping;
    }

    /** 权限组名称;没有装权限插件时返回"默认"。 */
    public static String permissionGroup(Player player) {
        if (player.isOp()) {
            return "管理员";
        }
        try {
            // 反射探测常见的权限插件,纯可选功能,失败即回退
            Class<?> vaultPermission = Class.forName("net.milkbowl.vault.permission.Permission");
            Object registration = Bukkit.getServicesManager().getRegistration(vaultPermission);
            if (registration != null) {
                Object provider = registration.getClass().getMethod("getProvider").invoke(registration);
                String group = (String) provider.getClass()
                        .getMethod("getPrimaryGroup", org.bukkit.World.class, String.class)
                        .invoke(provider, player.getWorld(), player.getName());
                if (group != null && !group.isBlank()) {
                    return group;
                }
            }
        } catch (Throwable ignored) {
            // 没装 Vault / LuckPerms,走默认
        }
        return "默认";
    }

    /** 累计在线时长。 */
    public static String playtime(Player player) {
        try {
            long ticks = player.getStatistic(Statistic.PLAY_ONE_MINUTE);
            return duration(ticks * 50L);
        } catch (Throwable throwable) {
            return "未知";
        }
    }

    private static String duration(long millis) {
        long totalSeconds = millis / 1000L;
        long days = totalSeconds / 86400L;
        long hours = (totalSeconds % 86400L) / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        if (days > 0) {
            return Lang.translate("{} 天 {} 小时", days, hours);
        }
        if (hours > 0) {
            return Lang.translate("{} 小时 {} 分钟", hours, minutes);
        }
        return Lang.translate("{} 分钟", minutes);
    }

    /** 首次进入服务器的时间。 */
    public static String firstPlayed(Player player) {
        try {
            return DATE_TIME.format(Instant.ofEpochMilli(player.getFirstPlayed()));
        } catch (Throwable throwable) {
            return "未知";
        }
    }

    /** 上次进入服务器的时间。 */
    public static String lastPlayed(Player player) {
        try {
            return DATE_TIME.format(Instant.ofEpochMilli(player.getLastPlayed()));
        } catch (Throwable throwable) {
            return "未知";
        }
    }

    /** 玩家当前状态:飞行中 / 潜行 / 游泳 / 骑乘 等。 */
    public static String status(Player player) {
        if (player.isFlying()) {
            return "飞行中";
        }
        if (player.isGliding()) {
            return "鞘翅滑翔中";
        }
        if (player.isInsideVehicle()) {
            return Lang.translate("骑乘中 {}", player.getVehicle().getType().name());
        }
        if (player.isSwimming()) {
            return "游泳中";
        }
        if (player.isSneaking()) {
            return "潜行中";
        }
        if (player.isSprinting()) {
            return "疾跑中";
        }
        if (player.isSleeping()) {
            return "睡觉中";
        }
        return "正常";
    }

    /** 游戏币余额;没装 Vault 经济时返回"未安装经济插件"。 */
    public static String balance(Player player) {
        try {
            Class<?> economyClass = Class.forName("net.milkbowl.vault.economy.Economy");
            Object registration = Bukkit.getServicesManager().getRegistration(economyClass);
            if (registration == null) {
                return "未安装经济插件";
            }
            Object provider = registration.getClass().getMethod("getProvider").invoke(registration);
            Object response = provider.getClass()
                    .getMethod("getBalance", org.bukkit.OfflinePlayer.class)
                    .invoke(provider, player);
            Object amount = response.getClass().getMethod("balance").invoke(response);
            if (amount instanceof Number number) {
                return String.format(Locale.ROOT, "%.2f", number.doubleValue());
            }
        } catch (Throwable ignored) {
            // 无 Vault 或旧版本 API 差异
        }
        return "未安装经济插件";
    }

    /**
     * 由 UUID 取玩家名。
     *
     * <p>先查在线玩家,再查离线档案;都取不到时显示 UUID 前 8 位,
     * 保证列表里不会出现 {@code null}。</p>
     */
    public static String nameOf(java.util.UUID id) {
        if (id == null) {
            return "未知";
        }
        Player online = Bukkit.getPlayer(id);
        if (online != null) {
            return online.getName();
        }
        try {
            org.bukkit.OfflinePlayer offline = Bukkit.getOfflinePlayer(id);
            String name = offline.getName();
            if (name != null && !name.isEmpty()) {
                return name;
            }
        } catch (Throwable ignored) {
            // 档案不可用时退回 UUID
        }
        return id.toString().substring(0, 8);
    }

    /** OAK_PLANKS -> Oak Planks。 */
    public static String prettyName(String key) {
        if (key == null || key.isEmpty()) {
            return "未知";
        }
        String name = key.toLowerCase(Locale.ROOT).replace('_', ' ');
        StringBuilder sb = new StringBuilder(name.length());
        boolean upper = true;
        for (char c : name.toCharArray()) {
            if (upper && Character.isLetter(c)) {
                sb.append(Character.toUpperCase(c));
                upper = false;
            } else {
                sb.append(c);
                if (c == ' ') {
                    upper = true;
                }
            }
        }
        return sb.toString();
    }
}
