package com.minecraftwork.guide.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.ArrayList;
import java.util.List;

/**
 * 文本与颜色处理工具。
 *
 * <p>支持 {@code &} 传统颜色代码以及 {@code &#RRGGBB} 十六进制颜色,
 * 同时提供带可点击复制文本的坐标行构建。</p>
 */
public final class Text {

    /** Paper 的 Component 序列化器:以 &amp; 作为颜色字符,支持十六进制。 */
    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    private Text() {
    }

    /** 把 &amp; 颜色代码转换成组件(服务器默认语言)。 */
    public static Component component(String text) {
        return component(null, text);
    }

    /** 把 &amp; 颜色代码转换成组件,并按 {@code who} 的语言渲染;支持 {@code {}} 占位符。 */
    public static Component component(org.bukkit.command.CommandSender who, String text,
                                      Object... args) {
        return SERIALIZER.deserialize(text == null ? "" : Lang.translate(who, text, args));
    }

    /** 生成"点击复制到剪贴板"的可点击组件。 */
    public static Component copyable(String text, String copyValue) {
        return component(text).clickEvent(net.kyori.adventure.text.event.ClickEvent
                .copyToClipboard(copyValue));
    }

    /** 把列表里的每行都转换一次颜色代码(服务器默认语言)。 */
    public static List<String> color(List<String> lines) {
        return color(null, lines);
    }

    /** 把列表里的每行都转换一次颜色代码,并按 {@code who} 的语言渲染。 */
    public static List<String> color(org.bukkit.command.CommandSender who, List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            return new ArrayList<>();
        }
        List<String> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            out.add(color(who, line));
        }
        return out;
    }

    /**
     * 把 {@code &} 颜色代码转换成 {@code §} 段落符号(服务器默认语言)。
     *
     * <p><b>为什么必须转:</b>Bukkit 的 {@code ItemMeta#setDisplayName(String)}
     * 与 {@code setLore(List&lt;String&gt;)} 会把字符串 <b>原样</b> 存进物品 NBT,
     * 并不会翻译 {@code &} 代码 —— 只有 {@code §} 才会被客户端渲染成颜色。
     * 所以凡是交给这两个方法的文本(物品名、lore)都必须先经过这里,
     * 否则玩家看到的会是字面量 "&amp;7所在世界"。</p>
     *
     * <p>聊天栏文本不走这里 —— 那些是交给 Adventure 的
     * {@link #component(String)},由序列化器处理 {@code &}。</p>
     */
    public static String color(String text) {
        return color(null, text);
    }

    /** 把 {@code &} 换成 {@code §},并按 {@code who} 的语言渲染;支持 {@code {}} 占位符。 */
    public static String color(org.bukkit.command.CommandSender who, String text, Object... args) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        return org.bukkit.ChatColor.translateAlternateColorCodes('&',
                Lang.translate(who, text, args));
    }

    /** 去掉颜色代码,用于计算可见长度。 */
    public static String stripColor(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("(?i)[&\u00a7][0-9a-fk-orx]", "");
    }

    /** 占位符替换:replace("&7你好 {name}", "name", "Steve")。 */
    public static String replace(String text, Object... pairs) {
        if (text == null) {
            return "";
        }
        String out = text;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            out = out.replace("{" + pairs[i] + "}", String.valueOf(pairs[i + 1]));
        }
        return out;
    }
}
