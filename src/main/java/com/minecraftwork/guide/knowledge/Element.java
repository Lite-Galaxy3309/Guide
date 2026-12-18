package com.minecraftwork.guide.knowledge;

import java.util.List;

/**
 * 一个化学元素的全部展示数据。
 *
 * <p>数据来自 jar 内 {@code knowledge/elements_*.yml},由
 * {@link KnowledgeLoader} 解析成这个记录类。</p>
 *
 * @param number           原子序数
 * @param symbol           元素符号,如 H
 * @param nameZh           中文名
 * @param nameEn           英文名
 * @param category         分类(碱金属/过渡金属/镧系……)
 * @param period           周期
 * @param group            族(镧系锕系为 3)
 * @param mass             相对原子质量
 * @param config           电子排布式
 * @param electronegativity 鲍林电负性
 * @param melting          熔点
 * @param boiling          沸点
 * @param density          密度
 * @param discoveredYear   发现年份
 * @param discoverer       发现者
 * @param story            背后的故事(可多段)
 */
public record Element(
        int number,
        String symbol,
        String nameZh,
        String nameEn,
        String category,
        int period,
        int group,
        String mass,
        String config,
        String electronegativity,
        String melting,
        String boiling,
        String density,
        String discoveredYear,
        String discoverer,
        String story
) {

    /** 分类对应的展示颜色代码。 */
    public String color() {
        return CategoryColor.of(category);
    }

    /** 故事按空行切分成段落。 */
    public List<String> storyParagraphs() {
        if (story == null || story.isBlank()) {
            return List.of();
        }
        List<String> out = new java.util.ArrayList<>();
        for (String block : story.split("\\R\\s*\\R")) {
            String trimmed = block.strip();
            if (!trimmed.isEmpty()) {
                out.add(trimmed);
            }
        }
        return out;
    }

    /** 元素分类到颜色的映射。 */
    public static final class CategoryColor {

        private CategoryColor() {
        }

        public static String of(String category) {
            if (category == null) {
                return "&f";
            }
            return switch (category) {
                case "碱金属" -> "&c";
                case "碱土金属" -> "&6";
                case "过渡金属" -> "&e";
                case "后过渡金属" -> "&a";
                case "类金属" -> "&2";
                case "非金属" -> "&b";
                case "卤素" -> "&d";
                case "稀有气体" -> "&9";
                case "镧系" -> "&5";
                case "锕系" -> "&4";
                default -> "&f";
            };
        }
    }
}
