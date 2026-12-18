package com.minecraftwork.guide.hook;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/**
 * EntityCleaner 集成钩子。
 *
 * <p>EntityCleaner 是纯指令插件(没有自己的箱子菜单),所以界面由 Guide 自己画;
 * 所有真正执行动作的按钮都通过 {@link Bukkit#dispatchCommand} 转交给
 * {@code /cleaner},这样冷却、权限、配置校验仍然以 EntityCleaner 为准。</p>
 *
 * <p>性能数据用反射读 {@code com.minecraftwork.entitycleaner.PerformanceMonitor#capture()},
 * 老版本 EntityCleaner 没有这个类时,{@link #supportsOptimize()} 返回 false,
 * 菜单会提示玩家升级,而不是报错。</p>
 */
public final class CleanerHook implements PluginHook {

    /** 一次性能快照(Guide 侧副本,避免编译期依赖 EntityCleaner)。 */
    public record Stats(double tps1m, double tps5m, double tps15m, double mspt,
                        long usedBytes, long maxBytes,
                        int loadedChunks, int entityCount, int playerCount) {

        public double memoryPercent() {
            if (maxBytes <= 0L) {
                return 0.0D;
            }
            return Math.min(100.0D, usedBytes * 100.0D / (double) maxBytes);
        }

        public String tpsText() {
            String color = tps1m >= 19.0D ? "&a" : tps1m >= 17.0D ? "&e" : "&c";
            return color + String.format("%.2f", tps1m);
        }

        public String msptText() {
            String color = mspt <= 25.0D ? "&a" : mspt <= 45.0D ? "&e" : "&c";
            return color + String.format("%.1f", mspt);
        }

        public String memoryText() {
            double percent = memoryPercent();
            String color = percent < 70.0D ? "&a" : percent < 88.0D ? "&e" : "&c";
            return color + String.format("%.1f%%", percent)
                    + " &7(" + formatBytes(usedBytes) + " / " + formatBytes(maxBytes) + ")";
        }

        public String entityText() {
            String color = entityCount < 3000 ? "&a" : entityCount < 8000 ? "&e" : "&c";
            return color + String.format("%,d", entityCount);
        }

        public String chunkText() {
            String color = loadedChunks < 4000 ? "&a" : loadedChunks < 12000 ? "&e" : "&c";
            return color + String.format("%,d", loadedChunks);
        }
    }

    private final com.minecraftwork.guide.GuidePlugin plugin;

    public CleanerHook(com.minecraftwork.guide.GuidePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String pluginName() {
        return "EntityCleaner";
    }

    @Override
    public boolean available() {
        return targetPlugin() != null;
    }

    private Plugin targetPlugin() {
        Plugin target = Bukkit.getPluginManager().getPlugin("EntityCleaner");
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
        // 只要 Guide 允许就能打开界面看性能数据;
        // 具体动作(清理/优化)在界面内部按 EntityCleaner 的权限逐项置灰。
        return player.hasPermission("guide.cleaner")
                || player.hasPermission("cleaner.use")
                || player.hasPermission("cleaner.optimize")
                || player.isOp();
    }

    @Override
    public String unavailableReason(Player player) {
        if (!available()) {
            return plugin.lang().get(player, "&7未安装 &fEntityCleaner &7插件");
        }
        return plugin.lang().get(player, "&7你没有 &fguide.cleaner &7权限");
    }

    @Override
    public boolean open(Player player) {
        if (!available()) {
            return false;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.cleanerMenu().open(player));
        return true;
    }

    // ------------------------------------------------------------------ 能力探测

    /** EntityCleaner 是否带性能监控 / 资源优化(1.1.0+)。 */
    public boolean supportsOptimize() {
        return perfClass() != null;
    }

    /** 优化任务是否正在跑。 */
    public boolean isOptimizing() {
        Object optimizer = optimizerInstance();
        if (optimizer == null) {
            return false;
        }
        try {
            Object value = optimizer.getClass().getMethod("isRunning").invoke(optimizer);
            return value instanceof Boolean && (Boolean) value;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 待处理的区块数量(优化进行中时有意义)。 */
    public int pendingChunks() {
        Object optimizer = optimizerInstance();
        if (optimizer == null) {
            return 0;
        }
        try {
            Object value = optimizer.getClass().getMethod("pendingChunks").invoke(optimizer);
            return value instanceof Number ? ((Number) value).intValue() : 0;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /** 自动循环清理是否开启。 */
    public boolean isAutoCleanRunning() {
        return readBoolean("isAutoRunning");
    }

    /** 自动优化定时任务是否开启。 */
    public boolean isAutoOptimizeRunning() {
        return readBoolean("isAutoOptimizeRunning");
    }

    private boolean readBoolean(String method) {
        Plugin target = targetPlugin();
        if (target == null) {
            return false;
        }
        try {
            Object value = target.getClass().getMethod(method).invoke(target);
            return value instanceof Boolean && (Boolean) value;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 上一次资源优化的结果摘要;没跑过返回 null。 */
    public String lastResultSummary() {
        Object optimizer = optimizerInstance();
        if (optimizer == null) {
            return null;
        }
        try {
            Object result = optimizer.getClass().getMethod("lastResult").invoke(optimizer);
            if (result == null) {
                return null;
            }
            Object summary = result.getClass().getMethod("summary").invoke(result);
            return summary == null ? null : summary.toString();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Object optimizerInstance() {
        Plugin target = targetPlugin();
        if (target == null) {
            return null;
        }
        try {
            Method accessor = target.getClass().getMethod("optimizer");
            return accessor.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // ------------------------------------------------------------------ 内存释放

    /**
     * EntityCleaner 是否带内存释放能力(1.1.0+)。
     *
     * <p>老版本没有 {@code MemoryReleaser} 这个类,这里返回 false,
     * 菜单会把「释放内存」按钮置灰而不是报错。</p>
     */
    public boolean supportsMemoryRelease() {
        return memoryReleaserInstance() != null;
    }

    /** 是否正在测量上一次释放的结果。 */
    public boolean isReleasingMemory() {
        Object releaser = memoryReleaserInstance();
        if (releaser == null) {
            return false;
        }
        try {
            Object value = releaser.getClass().getMethod("isBusy").invoke(releaser);
            return value instanceof Boolean && (Boolean) value;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 距离下次允许 GC 还有多少秒(0 表示已就绪)。 */
    public long gcCooldownSeconds() {
        Object releaser = memoryReleaserInstance();
        if (releaser == null) {
            return 0L;
        }
        try {
            Object value = releaser.getClass().getMethod("cooldownRemainingSeconds").invoke(releaser);
            return value instanceof Number ? ((Number) value).longValue() : 0L;
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private Object memoryReleaserInstance() {
        Plugin target = targetPlugin();
        if (target == null) {
            return null;
        }
        try {
            Method accessor = target.getClass().getMethod("memoryReleaser");
            Object releaser = accessor.invoke(target);
            return releaser;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Class<?> perfClass() {
        Plugin target = targetPlugin();
        if (target == null) {
            return null;
        }
        try {
            return Class.forName("com.minecraftwork.entitycleaner.PerformanceMonitor",
                    true, target.getClass().getClassLoader());
        } catch (Throwable ignored) {
            return null;
        }
    }

    // ------------------------------------------------------------------ 性能快照

    /** 读取一次服务器性能快照;读不到返回 null。 */
    public Stats stats() {
        Class<?> type = perfClass();
        if (type == null) {
            return null;
        }
        try {
            Object snapshot = type.getMethod("capture").invoke(null);
            if (snapshot == null) {
                return null;
            }
            Class<?> sc = snapshot.getClass();
            return new Stats(
                    num(sc, snapshot, "tps1m", 20.0D),
                    num(sc, snapshot, "tps5m", 20.0D),
                    num(sc, snapshot, "tps15m", 20.0D),
                    num(sc, snapshot, "mspt", 0.0D),
                    (long) num(sc, snapshot, "usedBytes", 0.0D),
                    (long) num(sc, snapshot, "maxBytes", 0.0D),
                    (int) num(sc, snapshot, "loadedChunks", 0.0D),
                    (int) num(sc, snapshot, "entityCount", 0.0D),
                    (int) num(sc, snapshot, "playerCount", 0.0D));
        } catch (Throwable throwable) {
            PluginHook.reportFailure(plugin, "EntityCleaner 性能快照", throwable);
            return null;
        }
    }

    private static double num(Class<?> type, Object target, String name, double fallback) {
        try {
            Object value = type.getMethod(name).invoke(target);
            return value instanceof Number ? ((Number) value).doubleValue() : fallback;
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    public static String formatBytes(long bytes) {
        if (bytes <= 0L) {
            return "0 MB";
        }
        double mb = bytes / 1024.0D / 1024.0D;
        if (mb < 1024.0D) {
            return String.format("%.0f MB", mb);
        }
        return String.format("%.2f GB", mb / 1024.0D);
    }

    // ------------------------------------------------------------------ 指令转发

    /** 以玩家身份执行 /cleaner 子指令,权限与冷却由 EntityCleaner 判定。 */
    public boolean dispatch(Player player, String arguments) {
        if (!available()) {
            return false;
        }
        return Bukkit.dispatchCommand(player, "cleaner " + arguments);
    }

    /** 以控制台身份执行(用于自动优化开关这类管理动作)。 */
    public boolean dispatchConsole(String arguments) {
        if (!available()) {
            return false;
        }
        return Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "cleaner " + arguments);
    }
}
