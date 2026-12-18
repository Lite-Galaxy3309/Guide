package com.minecraftwork.guide.util;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;

/**
 * 消息读取与发送。
 *
 * <p>文本来自 config.yml 的 {@code messages} 段;缺失时回退到内置默认值,
 * 保证配置文件被玩家删改后仍然可用。</p>
 */
public final class Messages {

    private final GuidePlugin plugin;

    public Messages(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    private ConfigurationSection section() {
        return plugin.getConfig().getConfigurationSection("messages");
    }

    /** 读取一条原始文本(不含前缀),找不到时返回 key 本身。 */
    public String raw(String path) {
        String value = plugin.getConfig().getString("messages." + path);
        if (value == null) {
            // 允许直接传完整路径
            value = plugin.getConfig().getString(path);
        }
        if (value == null) {
            value = Defaults.get(path);
        }
        return value == null ? path : value;
    }

    /** 读取文本并替换占位符(服务器默认语言)。 */
    public String format(String path, Object... placeholders) {
        return Text.replace(raw(path), placeholders);
    }

    /**
     * 读取文本、先按 {@code who} 的语言翻译模板、再替换占位符。
     *
     * <p>顺序很重要:词典的键是<b>带 {name} 占位符的原文模板</b>。
     * 如果先替换再查表,键里就会混进 UUID、数字,永远查不到。</p>
     */
    public String format(CommandSender who, String path, Object... placeholders) {
        return Text.replace(plugin.lang().get(who, raw(path)), placeholders);
    }

    /** 读取一组 lore 行,兼容 YAML 列表与多行字符串。 */
    public List<String> lore(String path) {
        List<String> lines = plugin.getConfig().getStringList("messages." + path);
        if (lines.isEmpty() && plugin.getConfig().isString("messages." + path)) {
            lines = splitLines(plugin.getConfig().getString("messages." + path, ""));
        }
        if (lines.isEmpty()) {
            String fallback = Defaults.get(path);
            if (fallback != null) {
                lines = splitLines(fallback);
            }
        }
        return new ArrayList<>(lines);
    }

    private static List<String> splitLines(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        for (String line : raw.split("\\R")) {
            out.add(line);
        }
        return out;
    }

    public String prefix() {
        return plugin.getConfig().getString("messages.prefix", "&8[&bGuide&8] &r");
    }

    /** 发送带前缀的消息。 */
    public void send(CommandSender target, String path, Object... placeholders) {
        String body = format(target, path, placeholders);
        target.sendMessage(Text.component(prefix() + body));
    }

    /** 发送不带前缀的原始文本。 */
    public void sendRaw(CommandSender target, String text) {
        target.sendMessage(Text.component(plugin.lang().get(target, text)));
    }

    public void noPermission(CommandSender target) {
        send(target, "no-permission");
    }
}
