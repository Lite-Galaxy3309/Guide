package com.minecraftwork.guide.knowledge;

import java.util.List;

/**
 * 一条历史条目(中国史或世界史)。
 *
 * @param id      唯一标识
 * @param title   标题
 * @param era     所属大时代(用于分组)
 * @param years   起止年代
 * @param summary 一句话概括
 * @param body    详细正文(可多段)
 */
public record HistoryEntry(
        String id,
        String title,
        String era,
        String years,
        String summary,
        String body
) {

    /** 正文按空行切分成段落。 */
    public List<String> bodyParagraphs() {
        if (body == null || body.isBlank()) {
            return List.of();
        }
        List<String> out = new java.util.ArrayList<>();
        for (String block : body.split("\\R\\s*\\R")) {
            String trimmed = block.strip();
            if (!trimmed.isEmpty()) {
                out.add(trimmed);
            }
        }
        return out;
    }

    /** 估算阅读时长(分钟),按中文每分钟 300 字。 */
    public int readingMinutes() {
        int length = body == null ? 0 : body.length();
        return Math.max(1, (int) Math.ceil(length / 300.0D));
    }
}
