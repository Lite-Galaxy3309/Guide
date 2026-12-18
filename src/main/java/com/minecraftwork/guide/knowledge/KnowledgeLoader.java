package com.minecraftwork.guide.knowledge;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识库加载器。
 *
 * <p>从 jar 内的 {@code knowledge/} 目录读取以下数据:</p>
 * <ul>
 *   <li>{@code elements_1_59.yml} + {@code elements_60_118.yml} —— 元素周期表</li>
 *   <li>{@code history_cn.yml} —— 中国历史</li>
 *   <li>{@code history_world.yml} —— 世界历史</li>
 *   <li>{@code math_primary.yml} + {@code math_middle.yml} + {@code math_high.yml}
 *       —— 数学公式与经典题型(小学到高中)</li>
 *   <li>{@code geography.yml} —— 地理基础知识与公式(初中到高中)</li>
 *   <li>{@code minecraft.yml} —— Minecraft 攻略与基础信息</li>
 *   <li>{@code ba_world.yml} + {@code ba_academy.yml} + {@code ba_story.yml}
 *       + {@code ba_characters_1.yml} + {@code ba_characters_2.yml} —— 蔚蓝档案资料</li>
 * </ul>
 *
 * <p>全部在启用时一次性读进内存;读取失败不会让插件崩掉,只会让对应分区显示为空,
 * 并在控制台给出警告。这样即使某个数据文件损坏,便民菜单的其它功能照常可用。</p>
 */
public final class KnowledgeLoader {

    private final GuidePlugin plugin;

    private final List<Element> elements = new ArrayList<>();
    private final Map<Integer, Element> byNumber = new LinkedHashMap<>();
    private final List<HistoryEntry> chinaHistory = new ArrayList<>();
    private final List<HistoryEntry> worldHistory = new ArrayList<>();
    private final List<MathTopic> mathTopics = new ArrayList<>();
    private final List<GeographyEntry> geographyTopics = new ArrayList<>();
    private final List<GameEntry> minecraftTopics = new ArrayList<>();
    private final List<GameEntry> baEntries = new ArrayList<>();

    public KnowledgeLoader(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    /** 载入全部知识数据。 */
    public void load() {
        elements.clear();
        byNumber.clear();
        chinaHistory.clear();
        worldHistory.clear();
        mathTopics.clear();
        geographyTopics.clear();
        minecraftTopics.clear();
        baEntries.clear();

        loadElements("knowledge/elements_1_59.yml");
        loadElements("knowledge/elements_60_118.yml");
        elements.sort(Comparator.comparingInt(Element::number));
        for (Element element : elements) {
            byNumber.put(element.number(), element);
        }

        chinaHistory.addAll(loadHistory("knowledge/history_cn.yml"));
        worldHistory.addAll(loadHistory("knowledge/history_world.yml"));

        mathTopics.addAll(loadMath("knowledge/math_primary.yml"));
        mathTopics.addAll(loadMath("knowledge/math_middle.yml"));
        mathTopics.addAll(loadMath("knowledge/math_high.yml"));
        geographyTopics.addAll(loadGeography("knowledge/geography.yml"));

        minecraftTopics.addAll(loadGame("knowledge/minecraft.yml", "topics"));
        baEntries.addAll(loadGame("knowledge/ba_world.yml", "entries"));
        baEntries.addAll(loadGame("knowledge/ba_academy.yml", "entries"));
        baEntries.addAll(loadGame("knowledge/ba_story.yml", "entries"));
        baEntries.addAll(loadGame("knowledge/ba_characters_1.yml", "entries"));
        baEntries.addAll(loadGame("knowledge/ba_characters_2.yml", "entries"));
        baEntries.addAll(loadGame("knowledge/ba_characters_3.yml", "entries"));
        baEntries.addAll(loadGame("knowledge/ba_characters_4.yml", "entries"));
        baEntries.addAll(loadGame("knowledge/ba_characters_5.yml", "entries"));
        baEntries.addAll(loadGame("knowledge/ba_characters_6.yml", "entries"));

        plugin.getLogger().info("知识库已载入:元素 " + elements.size()
                + " 个,中国史 " + chinaHistory.size()
                + " 条,世界史 " + worldHistory.size()
                + " 条,数学 " + mathTopics.size()
                + " 节,地理 " + geographyTopics.size()
                + " 节,Minecraft " + minecraftTopics.size()
                + " 条,蔚蓝档案 " + baEntries.size() + " 条。");
    }

    // ------------------------------------------------------------------ 元素

    private void loadElements(String resource) {
        YamlConfiguration yaml = read(resource);
        if (yaml == null) {
            return;
        }
        List<Map<?, ?>> raw = yaml.getMapList("elements");
        if (raw.isEmpty()) {
            // 兼容写成 sections 的情况
            ConfigurationSection section = yaml.getConfigurationSection("elements");
            if (section != null) {
                for (String key : section.getKeys(false)) {
                    ConfigurationSection child = section.getConfigurationSection(key);
                    if (child != null) {
                        Element element = parseElement(child);
                        if (element != null) {
                            elements.add(element);
                        }
                    }
                }
            }
            if (elements.isEmpty()) {
                plugin.getLogger().warning("元素数据 " + resource + " 为空或格式不正确。");
            }
            return;
        }
        for (Map<?, ?> map : raw) {
            Element element = parseElement(map);
            if (element != null) {
                elements.add(element);
            }
        }
    }

    private Element parseElement(Map<?, ?> map) {
        try {
            return new Element(
                    asInt(map.get("number")),
                    asString(map.get("symbol")),
                    asString(map.get("name-zh")),
                    asString(map.get("name-en")),
                    asString(map.get("category")),
                    asInt(map.get("period")),
                    asInt(map.get("group")),
                    asString(map.get("mass")),
                    asString(map.get("config")),
                    asString(map.get("electronegativity")),
                    asString(map.get("melting")),
                    asString(map.get("boiling")),
                    asString(map.get("density")),
                    asString(map.get("discovered-year")),
                    asString(map.get("discoverer")),
                    asString(map.get("story")));
        } catch (Throwable throwable) {
            plugin.getLogger().warning("解析元素数据失败: " + throwable);
            return null;
        }
    }

    private Element parseElement(ConfigurationSection section) {
        return new Element(
                section.getInt("number"),
                section.getString("symbol", ""),
                section.getString("name-zh", ""),
                section.getString("name-en", ""),
                section.getString("category", ""),
                section.getInt("period"),
                section.getInt("group"),
                section.getString("mass", ""),
                section.getString("config", ""),
                section.getString("electronegativity", ""),
                section.getString("melting", ""),
                section.getString("boiling", ""),
                section.getString("density", ""),
                section.getString("discovered-year", ""),
                section.getString("discoverer", ""),
                section.getString("story", ""));
    }

    // ------------------------------------------------------------------ 历史

    private List<HistoryEntry> loadHistory(String resource) {
        List<HistoryEntry> out = new ArrayList<>();
        YamlConfiguration yaml = read(resource);
        if (yaml == null) {
            return out;
        }
        List<Map<?, ?>> raw = yaml.getMapList("entries");
        if (raw.isEmpty()) {
            plugin.getLogger().warning("历史数据 " + resource + " 为空或格式不正确。");
            return out;
        }
        for (Map<?, ?> map : raw) {
            try {
                out.add(new HistoryEntry(
                        asString(map.get("id")),
                        asString(map.get("title")),
                        asString(map.get("era")),
                        asString(map.get("years")),
                        asString(map.get("summary")),
                        asString(map.get("body"))));
            } catch (Throwable throwable) {
                plugin.getLogger().warning("解析历史条目失败: " + throwable);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ 数学

    private List<MathTopic> loadMath(String resource) {
        List<MathTopic> out = new ArrayList<>();
        YamlConfiguration yaml = read(resource);
        if (yaml == null) {
            return out;
        }
        List<Map<?, ?>> raw = yaml.getMapList("topics");
        if (raw.isEmpty()) {
            plugin.getLogger().warning("数学数据 " + resource + " 为空或格式不正确。");
            return out;
        }
        for (Map<?, ?> map : raw) {
            try {
                out.add(new MathTopic(
                        asString(map.get("id")),
                        asString(map.get("stage")),
                        asString(map.get("topic")),
                        asString(map.get("title")),
                        asString(map.get("summary")),
                        asStringList(map.get("formulas")),
                        asStringList(map.get("problems"))));
            } catch (Throwable throwable) {
                plugin.getLogger().warning("解析数学条目失败: " + throwable);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ 地理

    private List<GeographyEntry> loadGeography(String resource) {
        List<GeographyEntry> out = new ArrayList<>();
        YamlConfiguration yaml = read(resource);
        if (yaml == null) {
            return out;
        }
        List<Map<?, ?>> raw = yaml.getMapList("topics");
        if (raw.isEmpty()) {
            plugin.getLogger().warning("地理数据 " + resource + " 为空或格式不正确。");
            return out;
        }
        for (Map<?, ?> map : raw) {
            try {
                out.add(new GeographyEntry(
                        asString(map.get("id")),
                        asString(map.get("stage")),
                        asString(map.get("topic")),
                        asString(map.get("title")),
                        asString(map.get("summary")),
                        asStringList(map.get("points")),
                        asStringList(map.get("formulas"))));
            } catch (Throwable throwable) {
                plugin.getLogger().warning("解析地理条目失败: " + throwable);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ 游戏知识

    /**
     * 载入一份游戏知识数据(Minecraft 攻略或蔚蓝档案资料)。
     *
     * @param resource 资源路径
     * @param key      顶层列表键名,攻略用 {@code topics},档案用 {@code entries}
     */
    private List<GameEntry> loadGame(String resource, String key) {
        List<GameEntry> out = new ArrayList<>();
        YamlConfiguration yaml = read(resource);
        if (yaml == null) {
            return out;
        }
        List<Map<?, ?>> raw = yaml.getMapList(key);
        if (raw.isEmpty()) {
            plugin.getLogger().warning("游戏数据 " + resource + " 为空或格式不正确。");
            return out;
        }
        for (Map<?, ?> map : raw) {
            try {
                String id = asString(map.get("id"));
                if (id.isBlank()) {
                    continue;
                }
                // 攻略数据用 points,档案数据用 facts,两者都接受
                List<String> facts = asStringList(map.get("facts"));
                if (facts.isEmpty()) {
                    facts = asStringList(map.get("points"));
                }
                out.add(new GameEntry(
                        id,
                        asString(map.get("category")),
                        asString(map.get("title")),
                        asString(map.get("subtitle")),
                        asString(map.get("summary")),
                        facts,
                        asString(map.get("body"))));
            } catch (Throwable throwable) {
                plugin.getLogger().warning("解析游戏条目失败: " + throwable);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ 工具

    /** 把 YAML 里的列表字段安全地转成字符串列表。 */
    private static List<String> asStringList(Object value) {
        List<String> out = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item == null) {
                    continue;
                }
                String text = String.valueOf(item).strip();
                if (!text.isEmpty()) {
                    out.add(text);
                }
            }
        } else if (value != null) {
            // 容错:写成了单个字符串而不是列表
            String text = String.valueOf(value).strip();
            if (!text.isEmpty()) {
                out.add(text);
            }
        }
        return out;
    }

    private YamlConfiguration read(String resource) {
        InputStream in = plugin.getResource(resource);
        if (in == null) {
            plugin.getLogger().warning("找不到知识数据文件: " + resource);
            return null;
        }
        try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(reader);
        } catch (Throwable throwable) {
            plugin.getLogger().warning("读取 " + resource + " 失败: " + throwable);
            return null;
        }
    }

    private static String asString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static int asInt(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value == null) {
            return 0;
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    // ------------------------------------------------------------------ 查询

    /** 全部元素(按原子序数排序)。 */
    public List<Element> elements() {
        return elements;
    }

    /** 按原子序数取元素,不存在返回 null。 */
    public Element byNumber(int number) {
        return byNumber.get(number);
    }

    public List<HistoryEntry> chinaHistory() {
        return chinaHistory;
    }

    public List<HistoryEntry> worldHistory() {
        return worldHistory;
    }

    /** 按 id 查历史条目。 */
    public HistoryEntry historyById(String id) {
        for (HistoryEntry entry : chinaHistory) {
            if (entry.id().equals(id)) {
                return entry;
            }
        }
        for (HistoryEntry entry : worldHistory) {
            if (entry.id().equals(id)) {
                return entry;
            }
        }
        return null;
    }

    /** 知识库是否可用。 */
    public boolean hasElements() {
        return !elements.isEmpty();
    }

    public boolean hasHistory() {
        return !chinaHistory.isEmpty() || !worldHistory.isEmpty();
    }

    // ------------------------------------------------------------------ 查询:数学 / 地理

    /** 全部数学知识点。 */
    public List<MathTopic> mathTopics() {
        return mathTopics;
    }

    /** 指定学段的数学知识点;stage 为 null 时返回全部。 */
    public List<MathTopic> mathByStage(String stage) {
        if (stage == null) {
            return mathTopics;
        }
        List<MathTopic> out = new ArrayList<>();
        for (MathTopic topic : mathTopics) {
            if (stage.equals(topic.stage())) {
                out.add(topic);
            }
        }
        return out;
    }

    /** 按 id 或标题查数学知识点。 */
    public MathTopic mathById(String id) {
        for (MathTopic topic : mathTopics) {
            if (topic.id().equals(id)) {
                return topic;
            }
        }
        return null;
    }

    /** 按关键词模糊查数学知识点(标题包含即可)。 */
    public MathTopic mathByQuery(String query) {
        MathTopic exact = mathById(query);
        if (exact != null) {
            return exact;
        }
        for (MathTopic topic : mathTopics) {
            if (topic.matches(query)) {
                return topic;
            }
        }
        return null;
    }

    /** 全部地理知识点。 */
    public List<GeographyEntry> geographyTopics() {
        return geographyTopics;
    }

    /** 指定学段的地理知识点;stage 为 null 时返回全部。 */
    public List<GeographyEntry> geographyByStage(String stage) {
        if (stage == null) {
            return geographyTopics;
        }
        List<GeographyEntry> out = new ArrayList<>();
        for (GeographyEntry entry : geographyTopics) {
            if (stage.equals(entry.stage())) {
                out.add(entry);
            }
        }
        return out;
    }

    /** 按 id 查地理知识点。 */
    public GeographyEntry geographyById(String id) {
        for (GeographyEntry entry : geographyTopics) {
            if (entry.id().equals(id)) {
                return entry;
            }
        }
        return null;
    }

    /** 按关键词模糊查地理知识点。 */
    public GeographyEntry geographyByQuery(String query) {
        GeographyEntry exact = geographyById(query);
        if (exact != null) {
            return exact;
        }
        for (GeographyEntry entry : geographyTopics) {
            if (entry.matches(query)) {
                return entry;
            }
        }
        return null;
    }

    /** 数学数据是否可用。 */
    public boolean hasMath() {
        return !mathTopics.isEmpty();
    }

    /** 地理数据是否可用。 */
    public boolean hasGeography() {
        return !geographyTopics.isEmpty();
    }

    // ------------------------------------------------------------------ 查询:游戏知识

    /** 全部 Minecraft 攻略条目。 */
    public List<GameEntry> minecraftTopics() {
        return minecraftTopics;
    }

    /** 指定分类的 Minecraft 攻略条目;category 为 null 时返回全部。 */
    public List<GameEntry> minecraftByCategory(String category) {
        return filterByCategory(minecraftTopics, category);
    }

    /** 按 id 或标题查 Minecraft 攻略条目。 */
    public GameEntry minecraftById(String id) {
        return findById(minecraftTopics, id);
    }

    /** 按关键词模糊查 Minecraft 攻略条目。 */
    public GameEntry minecraftByQuery(String query) {
        return findByQuery(minecraftTopics, query);
    }

    /** Minecraft 攻略分类(按数据中首次出现的顺序)。 */
    public List<String> minecraftCategories() {
        return categoriesOf(minecraftTopics);
    }

    /** 全部蔚蓝档案条目。 */
    public List<GameEntry> baEntries() {
        return baEntries;
    }

    /** 指定分类的蔚蓝档案条目;category 为 null 时返回全部。 */
    public List<GameEntry> baByCategory(String category) {
        return filterByCategory(baEntries, category);
    }

    /** 按 id 或标题查蔚蓝档案条目。 */
    public GameEntry baById(String id) {
        return findById(baEntries, id);
    }

    /** 按关键词模糊查蔚蓝档案条目。 */
    public GameEntry baByQuery(String query) {
        return findByQuery(baEntries, query);
    }

    /** 蔚蓝档案分类(按数据中首次出现的顺序)。 */
    public List<String> baCategories() {
        return categoriesOf(baEntries);
    }

    /** Minecraft 攻略数据是否可用。 */
    public boolean hasMinecraft() {
        return !minecraftTopics.isEmpty();
    }

    /** 蔚蓝档案数据是否可用。 */
    public boolean hasBlueArchive() {
        return !baEntries.isEmpty();
    }

    /** 游戏知识是否可用。 */
    public boolean hasGame() {
        return hasMinecraft() || hasBlueArchive();
    }

    // ------------------------------------------------------------------ 游戏知识内部工具

    private static List<GameEntry> filterByCategory(List<GameEntry> source, String category) {
        if (category == null || category.isBlank()) {
            return source;
        }
        List<GameEntry> out = new ArrayList<>();
        for (GameEntry entry : source) {
            if (category.equals(entry.category())) {
                out.add(entry);
            }
        }
        return out;
    }

    private static GameEntry findById(List<GameEntry> source, String id) {
        for (GameEntry entry : source) {
            if (entry.id().equalsIgnoreCase(id)) {
                return entry;
            }
        }
        return null;
    }

    private static GameEntry findByQuery(List<GameEntry> source, String query) {
        GameEntry exact = findById(source, query);
        if (exact != null) {
            return exact;
        }
        for (GameEntry entry : source) {
            if (entry.matches(query)) {
                return entry;
            }
        }
        return null;
    }

    /** 按出现顺序收集去重后的分类名。 */
    private static List<String> categoriesOf(List<GameEntry> source) {
        List<String> out = new ArrayList<>();
        for (GameEntry entry : source) {
            String category = entry.category();
            if (!category.isBlank() && !out.contains(category)) {
                out.add(category);
            }
        }
        return out;
    }
}
