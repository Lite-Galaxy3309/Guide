package com.minecraftwork.guide.knowledge;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 一条游戏知识条目(Minecraft 攻略 / 蔚蓝档案资料)。
 *
 * <p>两类内容结构一致,所以共用这一个记录类型:
 * 都是「一个分类 + 一个标题 + 若干关键信息 + 一段详细正文」。</p>
 *
 * @param id       唯一标识
 * @param category 所属分类(用于分组与筛选)
 * @param title    标题
 * @param subtitle 副标题(英文名 / 罗马音),没有则为空串
 * @param summary  一句话概括
 * @param facts    关键信息清单
 * @param body     详细正文(可多段)
 */
public record GameEntry(
        String id,
        String category,
        String title,
        String subtitle,
        String summary,
        List<String> facts,
        String body
) {

    public GameEntry {
        facts = facts == null ? List.of() : List.copyOf(facts);
        subtitle = subtitle == null ? "" : subtitle;
        body = body == null ? "" : body;
    }

    /** 关键信息条数。 */
    public int factCount() {
        return facts.size();
    }

    /** 正文字数。 */
    public int bodyLength() {
        return body.length();
    }

    /** 正文按空行切分成段落。 */
    public List<String> bodyParagraphs() {
        if (body.isBlank()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String block : body.split("\\R\\s*\\R")) {
            String trimmed = block.strip();
            if (!trimmed.isEmpty()) {
                out.add(trimmed);
            }
        }
        return out;
    }

    /** 带序号的关键信息行,供聊天栏逐页阅读。 */
    public List<String> factLines() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < facts.size(); i++) {
            out.add("(" + (i + 1) + ") " + facts.get(i));
        }
        return out;
    }

    /** 估算阅读时长(分钟),按中文每分钟 300 字。 */
    public int readingMinutes() {
        return Math.max(1, (int) Math.ceil(body.length() / 300.0D));
    }

    /** id 或标题是否匹配关键词(用于指令查找)。 */
    public boolean matches(String query) {
        if (query == null || query.isBlank()) {
            return false;
        }
        String lower = query.toLowerCase(Locale.ROOT);
        return id.toLowerCase(Locale.ROOT).equals(lower)
                || title.toLowerCase(Locale.ROOT).contains(lower)
                || subtitle.toLowerCase(Locale.ROOT).contains(lower);
    }
}
