package com.minecraftwork.guide.knowledge;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 一个地理知识点:基础知识 + 公式。
 *
 * <p>地理部分刻意比历史精简,但公式与最基础的知识必须齐全。</p>
 *
 * @param id       唯一标识
 * @param stage    学段(初中 / 高中)
 * @param topic    所属主题(用于分组与筛选)
 * @param title    标题
 * @param summary  一句话概括
 * @param points   基础知识清单
 * @param formulas 公式 / 关键判读规则清单
 */
public record GeographyEntry(
        String id,
        String stage,
        String topic,
        String title,
        String summary,
        List<String> points,
        List<String> formulas
) {

    public GeographyEntry {
        points = points == null ? List.of() : List.copyOf(points);
        formulas = formulas == null ? List.of() : List.copyOf(formulas);
    }

    /** 基础知识条数。 */
    public int pointCount() {
        return points.size();
    }

    /** 公式条数。 */
    public int formulaCount() {
        return formulas.size();
    }

    /** 带序号的知识点行,供聊天栏逐页阅读。 */
    public List<String> pointLines() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) {
            out.add("(" + (i + 1) + ") " + points.get(i));
        }
        return out;
    }

    /** 带序号的公式行,供聊天栏逐页阅读。 */
    public List<String> formulaLines() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < formulas.size(); i++) {
            out.add("(" + (i + 1) + ") " + formulas.get(i));
        }
        return out;
    }

    /** id 或标题是否匹配关键词(用于指令查找)。 */
    public boolean matches(String query) {
        if (query == null || query.isBlank()) {
            return false;
        }
        String lower = query.toLowerCase(Locale.ROOT);
        return id.toLowerCase(Locale.ROOT).equals(lower)
                || title.toLowerCase(Locale.ROOT).contains(lower);
    }
}
