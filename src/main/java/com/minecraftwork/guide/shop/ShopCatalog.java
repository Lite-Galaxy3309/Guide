package com.minecraftwork.guide.shop;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 经验商店的商品目录。
 *
 * <p>三层细分:</p>
 * <ol>
 *   <li><b>分类</b>({@code category}):建筑方块 / 矿物与材料 / 工具与装备 /
 *       食物与酿造 / 红石与机械 / 其他 —— 决定玩家在菜单里从哪个入口进</li>
 *   <li><b>使用途径</b>({@code usage}):建筑 / 装饰 / 挖掘 / 战斗 / 穿戴 /
 *       食用 / 酿造 / 红石 / 材料 / 杂项 —— 同类里再分组,商品排列与 lore 都按它走</li>
 *   <li><b>稀有度档位</b>({@code grade},1~8):决定价格、一次给几个、
 *       以及解锁所需的游玩时长与分数</li>
 * </ol>
 *
 * <p>三层全部读 config.yml:{@code shop.tiers} 配档位,{@code shop.rarity}
 * 配物品 -&gt; 档位,{@code shop.exclude-suffixes/prefixes} 决定哪些衍生品不上架
 * (这样商品数量大约减半)。</p>
 *
 * <p>两条硬规则写死在代码里,因为和安全相关:非生存物品(命令方块/屏障/刷怪笼/
 * 虫蚀方块……)永不上架;全世界唯一的纪念品(龙蛋)永不上架 —— 上架等于无限供应。</p>
 */
public final class ShopCatalog {

    public record Entry(Material material, int grade, String gradeName, int price, int amount,
                        int unlockHours, int unlockScore, String category, String usage,
                        Enchantment enchant, int enchantLevel) {
    }

    private record Grade(int price, int amount, int hours, int score, String name) {
    }

    /** 非生存物品:永远不上架。 */
    private static final Set<Material> NOT_SURVIVAL = EnumSet.of(
            Material.BARRIER,
            Material.LIGHT,
            Material.STRUCTURE_BLOCK,
            Material.STRUCTURE_VOID,
            Material.JIGSAW,
            Material.COMMAND_BLOCK,
            Material.CHAIN_COMMAND_BLOCK,
            Material.REPEATING_COMMAND_BLOCK,
            Material.COMMAND_BLOCK_MINECART,
            Material.DEBUG_STICK,
            Material.KNOWLEDGE_BOOK,
            Material.SPAWNER,
            Material.BEDROCK,
            Material.END_PORTAL_FRAME,
            Material.PETRIFIED_OAK_SLAB,
            Material.REINFORCED_DEEPSLATE,
            Material.BUDDING_AMETHYST,
            Material.CHORUS_PLANT,
            Material.PLAYER_HEAD,
            Material.PISTON_HEAD,
            Material.FROGSPAWN,
            Material.BUNDLE,
            Material.INFESTED_STONE,
            Material.INFESTED_COBBLESTONE,
            Material.INFESTED_STONE_BRICKS,
            Material.INFESTED_MOSSY_STONE_BRICKS,
            Material.INFESTED_CRACKED_STONE_BRICKS,
            Material.INFESTED_CHISELED_STONE_BRICKS,
            Material.INFESTED_DEEPSLATE);

    /**
     * 全世界唯一 / 极稀缺的纪念品,以及「原版拿不到有用形态」的物品,不按普通商品卖。
     *
     * <p>附魔书:普通材质发出来的是<b>空书</b>(没有任何附魔,贴不上任何东西)。
     * 真正的附魔书由 {@link #buildEnchantedBooks()} 单独生成,带存储附魔。</p>
     */
    private static final Set<Material> NOT_SELLABLE = EnumSet.of(
            Material.DRAGON_EGG,
            Material.ENCHANTED_BOOK);

    /** 配置缺失时的兜底档位:price, amount, hours, score。 */
    private static final int[][] FALLBACK_TIERS = {
            {200, 16, 0, 0},
            {500, 8, 5, 50},
            {1500, 4, 25, 300},
            {3000, 2, 75, 1000},
            {5000, 1, 200, 3000},
            {8000, 1, 500, 8000},
            {12000, 1, 1000, 20000},
            {15000, 1, 2000, 50000}
    };

    private static final String[] FALLBACK_NAMES = {
            "常见", "常见·进阶", "罕见", "稀有", "稀有·核心", "史诗", "顶级", "传说"
    };

    /** 使用途径的固定顺序,菜单里按这个排。 */
    private static final List<String> USAGE_ORDER = List.of(
            "建筑", "装饰", "材料", "挖掘", "战斗", "穿戴", "食用", "酿造", "红石", "杂项");

    private final GuidePlugin plugin;

    private final List<Grade> grades = new ArrayList<>();
    private final Map<String, Integer> rarity = new LinkedHashMap<>();
    private final List<String> excludeSuffixes = new ArrayList<>();
    private final List<String> excludePrefixes = new ArrayList<>();

    private final Map<Material, Entry> byMaterial = new LinkedHashMap<>();
    private final Map<String, List<Entry>> byCategory = new LinkedHashMap<>();

    public ShopCatalog(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    /* ------------------------------------------------------------------ 载入 */

    public void load() {
        grades.clear();
        rarity.clear();
        excludeSuffixes.clear();
        excludePrefixes.clear();
        byMaterial.clear();
        byCategory.clear();

        FileConfiguration config = plugin.getConfig();
        loadGrades(config);
        loadRarity(config);
        excludeSuffixes.addAll(config.getStringList("shop.exclude-suffixes"));
        excludePrefixes.addAll(config.getStringList("shop.exclude-prefixes"));

        build();

        plugin.getLogger().info("经验商店目录已载入:" + byMaterial.size() + " 件商品,"
                + byCategory.size() + " 个分类," + grades.size() + " 个稀有度档位。");
    }

    private void loadGrades(FileConfiguration config) {
        List<Map<?, ?>> raw = config.getMapList("shop.tiers");
        for (Map<?, ?> map : raw) {
            Object rawName = map.get("name");
            String name = rawName == null ? ("档" + (grades.size() + 1)) : String.valueOf(rawName);
            grades.add(new Grade(
                    intOf(map.get("price"), 200),
                    intOf(map.get("amount"), 16),
                    intOf(map.get("hours"), 0),
                    intOf(map.get("score"), 0),
                    name));
        }
        if (grades.isEmpty()) {
            plugin.getLogger().warning("shop.tiers 没有配置,使用内置兜底档位。");
            for (int index = 0; index < FALLBACK_TIERS.length; index++) {
                int[] row = FALLBACK_TIERS[index];
                grades.add(new Grade(row[0], row[1], row[2], row[3], FALLBACK_NAMES[index]));
            }
        }
    }

    private void loadRarity(FileConfiguration config) {
        ConfigurationSection section = config.getConfigurationSection("shop.rarity");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            rarity.put(key.trim().toUpperCase(Locale.ROOT), section.getInt(key, 1));
        }
    }

    private static int intOf(Object value, int fallback) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value != null) {
            try {
                return Integer.parseInt(value.toString().trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    /* ------------------------------------------------------------------ 构建 */

    private void build() {
        for (Material material : Material.values()) {
            if (!material.isItem() || material.isAir() || material.isLegacy()) {
                continue;
            }
            if (NOT_SURVIVAL.contains(material) || NOT_SELLABLE.contains(material)) {
                continue;
            }
            String name = material.name();
            if (name.endsWith("_SPAWN_EGG") || name.startsWith("INFESTED_") || name.endsWith("_PLANT")) {
                continue;
            }
            if (isDerivedVariant(name)) {
                continue;
            }

            int gradeIndex = gradeIndexFor(material, name);
            Grade grade = grades.get(gradeIndex);
            int amount = Math.max(1, Math.min(grade.amount(),
                    Math.max(1, material.getMaxStackSize())));
            String category = categoryOf(material);

            Entry entry = new Entry(material, gradeIndex + 1, grade.name(),
                    Math.max(1, grade.price()), amount,
                    Math.max(0, grade.hours()), Math.max(0, grade.score()),
                    category, usageOf(material, name, category), null, 0);
            byMaterial.put(material, entry);
            byCategory.computeIfAbsent(category, key -> new ArrayList<>()).add(entry);
        }

        buildEnchantedBooks();

        for (List<Entry> list : byCategory.values()) {
            list.sort(ORDER);
        }
    }

    /* ------------------------------------------------------------------ 附魔书 */

    /** 附魔书单独成一个区,内部再按 一级~五级 分区。 */
    public static final String ENCHANT_CATEGORY = "附魔书";

    /** 等级 -> 该等级的附魔书。 */
    private final Map<Integer, List<Entry>> enchantByLevel = new LinkedHashMap<>();

    /** 这些附魔在同等级里更值钱(升一档)。 */
    private static final Set<String> STRONG_ENCHANTS = Set.of(
            "mending", "fortune", "silk_touch", "looting", "efficiency",
            "sharpness", "protection", "unbreaking", "power", "infinity",
            "feather_falling", "respiration", "swift_sneak");

    private void buildEnchantedBooks() {
        enchantByLevel.clear();
        for (Enchantment enchantment : Enchantment.values()) {
            if (enchantment == null) {
                continue;
            }
            String key;
            try {
                key = enchantment.getKey().getKey().toLowerCase(Locale.ROOT);
            } catch (Throwable throwable) {
                continue;
            }
            // 诅咒不上架
            if (key.contains("curse")) {
                continue;
            }
            int max = Math.max(1, enchantment.getMaxLevel());
            for (int level = 1; level <= Math.min(5, max); level++) {
                int grade = enchantGrade(key, level);
                Grade g = grades.get(clampGrade(grade - 1));
                Entry entry = new Entry(Material.ENCHANTED_BOOK, grade, g.name(),
                        Math.max(1, g.price()), 1,
                        Math.max(0, g.hours()), Math.max(0, g.score()),
                        ENCHANT_CATEGORY, "附魔", enchantment, level);
                enchantByLevel.computeIfAbsent(level, k -> new ArrayList<>()).add(entry);
            }
        }
        for (List<Entry> list : enchantByLevel.values()) {
            list.sort(Comparator.comparingInt(Entry::grade)
                    .thenComparing(e -> e.enchant().getKey().getKey()));
        }
    }

    private static int enchantGrade(String key, int level) {
        int grade = level + 1;                 // 一级 -> 2 档,五级 -> 6 档
        if (STRONG_ENCHANTS.contains(key)) {
            grade += 1;
        }
        return Math.max(1, Math.min(8, grade));
    }

    /** 出现过的一级~五级,升序。 */
    public List<Integer> enchantLevels() {
        List<Integer> levels = new ArrayList<>(enchantByLevel.keySet());
        Collections.sort(levels);
        return levels;
    }

    public List<Entry> byEnchantLevel(int level) {
        return Collections.unmodifiableList(enchantByLevel.getOrDefault(level, new ArrayList<>()));
    }

    public int enchantCount(int level) {
        List<Entry> list = enchantByLevel.get(level);
        return list == null ? 0 : list.size();
    }

    public List<Entry> allEnchants() {
        List<Entry> result = new ArrayList<>();
        for (List<Entry> list : enchantByLevel.values()) {
            result.addAll(list);
        }
        return result;
    }

    /** 附魔书在界面上的名字,例如「锋利 V」。 */
    public static String enchantName(Entry entry) {
        String key = entry.enchant().getKey().getKey().replace('_', ' ');
        String level = switch (entry.enchantLevel()) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(entry.enchantLevel());
        };
        return key + " " + level;
    }

    /** 稀有度 → 使用途径 → 名字。 */
    private static final Comparator<Entry> ORDER = Comparator
            .comparingInt(Entry::grade)
            .thenComparingInt(entry -> {
                int index = USAGE_ORDER.indexOf(entry.usage());
                return index < 0 ? USAGE_ORDER.size() : index;
            })
            .thenComparing(entry -> entry.material().name());

    /** 能从别的商品合成出来的衍生品,不单独卖。 */
    private boolean isDerivedVariant(String name) {
        for (String suffix : excludeSuffixes) {
            if (suffix != null && !suffix.isBlank()
                    && name.endsWith(suffix.trim().toUpperCase(Locale.ROOT))) {
                return true;
            }
        }
        for (String prefix : excludePrefixes) {
            if (prefix != null && !prefix.isBlank()
                    && name.startsWith(prefix.trim().toUpperCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private int gradeIndexFor(Material material, String name) {
        Integer configured = rarity.get(name);
        if (configured == null) {
            configured = rarity.get("MINECRAFT:" + name);
        }
        if (configured != null) {
            return clampGrade(configured - 1);
        }
        return material.isBlock() ? 0 : 1;
    }

    private int clampGrade(int index) {
        int max = Math.max(1, grades.size()) - 1;
        return Math.max(0, Math.min(index, max));
    }

    /* ------------------------------------------------------------------ 分类 */

    private static String categoryOf(Material material) {
        String name = material.name();
        if (isTool(name) || isArmor(name)) {
            return "工具与装备";
        }
        if (material.isEdible() || isBrewing(name)) {
            return "食物与酿造";
        }
        if (isRedstone(name)) {
            return "红石与机械";
        }
        if (name.contains("INGOT") || name.contains("NUGGET") || name.contains("SCRAP")
                || name.contains("SHARD") || name.contains("GEM")
                || name.contains("DIAMOND") || name.contains("EMERALD")
                || name.contains("REDSTONE") || name.contains("LAPIS")
                || name.contains("AMETHYST") || name.contains("QUARTZ")
                || name.contains("COAL") || name.contains("STICK")
                || name.contains("STRING") || name.contains("LEATHER")
                || name.contains("BONE") || name.contains("FEATHER")) {
            return "矿物与材料";
        }
        if (material.isBlock()) {
            return "建筑方块";
        }
        return "其他";
    }

    /** 使用途径:同类物品再细分,决定组内分组与 lore 显示。 */
    private static String usageOf(Material material, String name, String category) {
        switch (category) {
            case "工具与装备" -> {
                if (isWeapon(name)) {
                    return "战斗";
                }
                if (isArmor(name)) {
                    return "穿戴";
                }
                return "挖掘";
            }
            case "食物与酿造" -> {
                return material.isEdible() ? "食用" : "酿造";
            }
            case "红石与机械" -> {
                return "红石";
            }
            case "矿物与材料" -> {
                return "材料";
            }
            case "建筑方块" -> {
                return isDecorative(name) ? "装饰" : "建筑";
            }
            default -> {
                return "杂项";
            }
        }
    }

    private static boolean isWeapon(String name) {
        return name.endsWith("_SWORD") || name.endsWith("_AXE")
                || name.equals("BOW") || name.equals("CROSSBOW")
                || name.equals("TRIDENT") || name.equals("SHIELD");
    }

    private static boolean isTool(String name) {
        return name.endsWith("_SWORD") || name.endsWith("_PICKAXE") || name.endsWith("_AXE")
                || name.endsWith("_SHOVEL") || name.endsWith("_HOE")
                || name.equals("BOW") || name.equals("CROSSBOW")
                || name.equals("SHIELD") || name.equals("TRIDENT")
                || name.equals("FISHING_ROD") || name.equals("FLINT_AND_STEEL")
                || name.equals("SHEARS");
    }

    private static boolean isArmor(String name) {
        return name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE")
                || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS")
                || name.equals("ELYTRA") || name.equals("TURTLE_HELMET");
    }

    private static boolean isDecorative(String name) {
        return name.contains("FLOWER") || name.contains("POT") || name.contains("CANDLE")
                || name.contains("LANTERN") || name.contains("TORCH") || name.contains("BANNER")
                || name.contains("CARPET") || name.contains("GLASS") || name.contains("WOOL")
                || name.contains("TERRACOTTA") || name.contains("CONCRETE")
                || name.contains("LEAVES") || name.contains("SAPLING")
                || name.contains("CORAL") || name.contains("AMETHYST")
                || name.contains("CANDLE_CAKE") || name.contains("SKULL")
                || name.contains("HEAD") || name.contains("PAINTING")
                || name.contains("ITEM_FRAME") || name.contains("SIGN");
    }

    private static boolean isRedstone(String name) {
        return name.contains("REDSTONE") || name.equals("REPEATER") || name.equals("COMPARATOR")
                || name.contains("PISTON") || name.equals("OBSERVER")
                || name.equals("DAYLIGHT_DETECTOR") || name.equals("DISPENSER")
                || name.equals("DROPPER") || name.equals("HOPPER") || name.contains("RAIL")
                || name.equals("TNT") || name.equals("LEVER")
                || name.equals("TRIPWIRE_HOOK") || name.equals("TARGET")
                || name.equals("LECTERN") || name.equals("LIGHTNING_ROD");
    }

    private static boolean isBrewing(String name) {
        return name.equals("POTION") || name.equals("SPLASH_POTION") || name.equals("LINGERING_POTION")
                || name.equals("GLASS_BOTTLE") || name.equals("BLAZE_POWDER")
                || name.equals("FERMENTED_SPIDER_EYE") || name.equals("GHAST_TEAR")
                || name.equals("MAGMA_CREAM") || name.equals("GLISTERING_MELON_SLICE")
                || name.equals("SPIDER_EYE") || name.equals("BREWING_STAND")
                || name.equals("CAULDRON") || name.equals("DRAGON_BREATH")
                || name.equals("NETHER_WART") || name.equals("RABBIT_FOOT")
                || name.equals("PHANTOM_MEMBRANE");
    }

    /* ------------------------------------------------------------------ 查询 */

    public List<String> categories() {
        return new ArrayList<>(byCategory.keySet());
    }

    public List<Entry> byCategory(String category) {
        return Collections.unmodifiableList(byCategory.getOrDefault(category, new ArrayList<>()));
    }

    /** 某分类下某个使用途径的商品。 */
    public List<Entry> byUsage(String category, String usage) {
        List<Entry> result = new ArrayList<>();
        for (Entry entry : byCategory(category)) {
            if (entry.usage().equals(usage)) {
                result.add(entry);
            }
        }
        return result;
    }

    /** 某分类下出现过的使用途径,按固定顺序。 */
    public List<String> usagesIn(String category) {
        Set<String> present = new LinkedHashSet<>();
        for (Entry entry : byCategory(category)) {
            present.add(entry.usage());
        }
        List<String> ordered = new ArrayList<>();
        for (String usage : USAGE_ORDER) {
            if (present.remove(usage)) {
                ordered.add(usage);
            }
        }
        ordered.addAll(present);
        return ordered;
    }

    public Entry byMaterial(Material material) {
        return byMaterial.get(material);
    }

    public List<Entry> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return Collections.emptyList();
        }
        String needle = keyword.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        List<Entry> result = new ArrayList<>();
        for (Entry entry : byMaterial.values()) {
            String name = entry.material().name().toLowerCase(Locale.ROOT);
            if (name.contains(needle)
                    || entry.category().contains(needle)
                    || entry.usage().contains(needle)) {
                result.add(entry);
            }
        }
        result.sort(ORDER);
        return result;
    }

    public List<Entry> all() {
        List<Entry> result = new ArrayList<>(byMaterial.values());
        result.sort(ORDER);
        return result;
    }

    public int total() {
        return byMaterial.size();
    }

    public int countIn(String category) {
        List<Entry> list = byCategory.get(category);
        return list == null ? 0 : list.size();
    }

    public int gradeCount() {
        return grades.size();
    }

    public String gradeName(int grade) {
        return grades.get(clampGrade(grade - 1)).name();
    }
}
