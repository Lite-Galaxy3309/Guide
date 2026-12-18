package com.minecraftwork.guide.tutorial;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 使用教程的内容来源。
 *
 * <p>内容放在 jar 内的 {@code tutorial.yml},结构只写一遍、文本分 {@code zh} / {@code en}
 * 两段,所以中英双语从第一天起就是完整的,不需要另建词典。</p>
 *
 * <p>数据目录下如果也有 {@code tutorial.yml},会整份覆盖内置版本——方便服务器自己改编。</p>
 */
public final class TutorialCatalog {

    /** 教程首页的一个分类。 */
    public record Category(String id, Material icon, int order,
                           String zhName, String enName,
                           String zhSummary, String enSummary) {
    }

    /** 一个教程条目;{@code zhLines} / {@code enLines} 就是聊天栏里的正文。 */
    public record Topic(String id, String category, Material icon,
                        String zhTitle, String enTitle,
                        List<String> zhLines, List<String> enLines) {
    }

    private final GuidePlugin plugin;

    private final List<Category> categories = new ArrayList<>();
    private final Map<String, Topic> topics = new LinkedHashMap<>();

    public TutorialCatalog(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    /* ------------------------------------------------------------------ 载入 */

    public void load() {
        categories.clear();
        topics.clear();

        YamlConfiguration yaml = read();
        if (yaml == null) {
            plugin.getLogger().warning("教程数据 tutorial.yml 为空或读取失败。");
            return;
        }

        for (Map<?, ?> raw : yaml.getMapList("categories")) {
            Category category = categoryOf(raw);
            if (category != null) {
                categories.add(category);
            }
        }
        categories.sort(Comparator.comparingInt(Category::order));

        for (Map<?, ?> raw : yaml.getMapList("topics")) {
            Topic topic = topicOf(raw);
            if (topic != null) {
                topics.put(topic.id(), topic);
            }
        }
        plugin.getLogger().info("使用教程已载入:" + categories.size() + " 个分类,"
                + topics.size() + " 个条目。");
    }

    private YamlConfiguration read() {
        File override = new File(plugin.getDataFolder(), "tutorial.yml");
        if (override.exists()) {
            return YamlConfiguration.loadConfiguration(override);
        }
        try (InputStream stream = plugin.getResource("tutorial.yml")) {
            if (stream == null) {
                return null;
            }
            return YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (Throwable throwable) {
            plugin.getLogger().warning("读取内置 tutorial.yml 失败: " + throwable);
            return null;
        }
    }

    private Category categoryOf(Map<?, ?> raw) {
        String id = text(raw, "id");
        if (id == null) {
            return null;
        }
        Map<?, ?> zh = map(raw, "zh");
        Map<?, ?> en = map(raw, "en");
        return new Category(id,
                material(text(raw, "icon"), Material.BOOK),
                (int) number(raw, "order", 99),
                text(zh, "name") == null ? id : text(zh, "name"),
                text(en, "name") == null ? text(zh, "name") : text(en, "name"),
                text(zh, "summary") == null ? "" : text(zh, "summary"),
                text(en, "summary") == null ? text(zh, "summary") : text(en, "summary"));
    }

    private Topic topicOf(Map<?, ?> raw) {
        String id = text(raw, "id");
        String category = text(raw, "category");
        if (id == null || category == null) {
            return null;
        }
        Map<?, ?> zh = map(raw, "zh");
        Map<?, ?> en = map(raw, "en");
        String zhTitle = text(zh, "title") == null ? id : text(zh, "title");
        String enTitle = text(en, "title") == null ? zhTitle : text(en, "title");
        List<String> zhLines = lines(zh);
        List<String> enLines = lines(en);
        if (enLines.isEmpty()) {
            enLines = zhLines;
        }
        return new Topic(id, category, material(text(raw, "icon"), Material.PAPER),
                zhTitle, enTitle, zhLines, enLines);
    }

    /* ------------------------------------------------------------------ 取值 */

    public List<Category> categories() {
        return List.copyOf(categories);
    }

    public Category category(String id) {
        for (Category category : categories) {
            if (category.id().equals(id)) {
                return category;
            }
        }
        return null;
    }

    public Topic topic(String id) {
        return topics.get(id);
    }

    /** 某个分类下的全部条目,按 yml 里的顺序。 */
    public List<Topic> topicsOf(String categoryId) {
        List<Topic> out = new ArrayList<>();
        for (Topic topic : topics.values()) {
            if (topic.category().equals(categoryId)) {
                out.add(topic);
            }
        }
        return out;
    }

    public int countOf(String categoryId) {
        return topicsOf(categoryId).size();
    }

    public int total() {
        return topics.size();
    }

    /* ------------------------------------------------------------------ 小工具 */

    private static String text(Map<?, ?> map, String key) {
        if (map == null) {
            return null;
        }
        Object value = map.get(key);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value);
        return text.isEmpty() ? null : text;
    }

    private static Map<?, ?> map(Map<?, ?> map, String key) {
        if (map == null) {
            return null;
        }
        Object value = map.get(key);
        return value instanceof Map<?, ?> nested ? nested : null;
    }

    private static double number(Map<?, ?> map, String key, double fallback) {
        if (map == null) {
            return fallback;
        }
        Object value = map.get(key);
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        try {
            return value == null ? fallback : Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static List<String> lines(Map<?, ?> map) {
        if (map == null) {
            return List.of();
        }
        Object value = map.get("lines");
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<String> out = new ArrayList<>(list.size());
        for (Object element : list) {
            out.add(element == null ? "" : String.valueOf(element));
        }
        return out;
    }

    private static Material material(String name, Material fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        Material material = Material.matchMaterial(name.trim().toUpperCase(java.util.Locale.ROOT));
        return material == null || !material.isItem() ? fallback : material;
    }
}
