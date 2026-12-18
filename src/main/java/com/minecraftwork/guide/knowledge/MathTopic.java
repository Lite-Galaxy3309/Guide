package com.minecraftwork.guide.knowledge;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 一个数学知识点:公式集合 + 经典题型。
 *
 * @param id       唯一标识
 * @param stage    学段(小学 / 初中 / 高中)
 * @param topic    所属主题(用于分组与筛选)
 * @param title    标题
 * @param summary  一句话概括
 * @param formulas 公式清单
 * @param problems 经典题型清单
 */
public record MathTopic(
        String id,
        String stage,
        String topic,
        String title,
        String summary,
        List<String> formulas,
        List<String> problems
) {

    public MathTopic {
        formulas = formulas == null ? List.of() : List.copyOf(formulas);
        problems = problems == null ? List.of() : List.copyOf(problems);
    }

    /** 公式条数。 */
    public int formulaCount() {
        return formulas.size();
    }

    /** 经典题型条数。 */
    public int problemCount() {
        return problems.size();
    }

    /** 带序号的公式行,供聊天栏逐页阅读。 */
    public List<String> formulaLines() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < formulas.size(); i++) {
            out.add("(" + (i + 1) + ") " + formulas.get(i));
        }
        return out;
    }

    /** 带序号的题型行,供聊天栏逐页阅读。 */
    public List<String> problemLines() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < problems.size(); i++) {
            out.add("[" + (i + 1) + "] " + problems.get(i));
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
