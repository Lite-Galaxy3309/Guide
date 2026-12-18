package com.minecraftwork.guide.knowledge;

import com.minecraftwork.guide.util.Lang;
import com.minecraftwork.guide.util.Text;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 长文本聊天栏分页输出。
 *
 * <p>箱子菜单的 lore 只能放十几行,历史正文动辄上千字,因此正文走聊天栏分页。
 * 用 {@code /guide page <n>} 或点击消息里的翻页按钮切换。</p>
 */
public final class ChatPager {

    /** 默认每页行数;实际值由 config.yml 的 knowledge.lines-per-page 决定。 */
    public static final int DEFAULT_LINES_PER_PAGE = 8;

    /** 一个玩家当前的阅读会话。 */
    public record Session(String title, List<String> lines, int page) {
    }

    private final Map<UUID, Session> sessions = new HashMap<>();

    /** 每页行数。 */
    private int linesPerPage = DEFAULT_LINES_PER_PAGE;

    /** 设置每页行数(至少 3 行)。 */
    public void linesPerPage(int value) {
        this.linesPerPage = Math.max(3, value);
    }

    public int linesPerPage() {
        return linesPerPage;
    }

    /** 开始一次分页阅读,并显示第一页。 */
    public void start(Player player, String title, List<String> lines) {
        Session session = new Session(title, List.copyOf(lines), 0);
        sessions.put(player.getUniqueId(), session);
        if (englishOnly(player)) {
            player.sendMessage(Text.component(player,
                    "&7Note: knowledge body text is only available in Chinese."));
        }
        show(player, session);
    }

    /** 这名玩家是否选成了纯英文模式(正文只有中文时才需要提示)。 */
    private static boolean englishOnly(Player player) {
        Lang lang = Lang.instance();
        return lang != null && Lang.EN.equals(lang.languageOf(player));
    }

    /** 翻到指定页。 */
    public boolean goTo(Player player, int page) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null) {
            return false;
        }
        int total = totalPages(session);
        if (page < 0 || page >= total) {
            return false;
        }
        Session updated = new Session(session.title(), session.lines(), page);
        sessions.put(player.getUniqueId(), updated);
        show(player, updated);
        return true;
    }

    /** 下一页 / 上一页。 */
    public boolean next(Player player) {
        Session session = sessions.get(player.getUniqueId());
        return session != null && goTo(player, session.page() + 1);
    }

    public boolean previous(Player player) {
        Session session = sessions.get(player.getUniqueId());
        return session != null && goTo(player, session.page() - 1);
    }

    /** 当前是否有阅读会话。 */
    public boolean has(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    /** 结束阅读。 */
    public void clear(Player player) {
        sessions.remove(player.getUniqueId());
    }

    /** 某个会话的总页数。 */
    public int totalPages(Session session) {
        return Math.max(1, (int) Math.ceil(session.lines().size() / (double) linesPerPage));
    }

    /** 渲染一页。 */
    private void show(Player player, Session session) {
        int perPage = linesPerPage;
        int total = totalPages(session);
        int page = Math.min(session.page(), total - 1);
        int from = page * perPage;
        int to = Math.min(from + perPage, session.lines().size());

        player.sendMessage(Text.component(player, "&8&m--------&r &b{} &8&m--------",
                session.title()));
        for (int i = from; i < to; i++) {
            player.sendMessage(Text.component(player, session.lines().get(i)));
        }
        player.sendMessage(Text.component(player, "&8&m----------------------------------------"));

        if (total <= 1) {
            return;
        }
        // 页码 + 可点击的翻页按钮
        player.sendMessage(Text.component(player, "&7第 &f{} &7/ &f{} &7页", page + 1, total));
        if (page > 0) {
            player.sendMessage(Text.component(player, "&8[&e← 上一页&8]")
                    .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/guide page " + page)));
        }
        if (page + 1 < total) {
            player.sendMessage(Text.component(player, "&8[&e下一页 →&8]")
                    .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/guide page " + (page + 2))));
        }
        player.sendMessage(Text.component(player, "&8[&c结束阅读&8]")
                .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/guide page stop")));
    }

    /**
     * 把正文按句子边界切成适合聊天栏的行。
     *
     * <p>直接把整段丢进聊天栏会撑爆一行,所以按标点断句,再合并成不超过
     * {@code maxWidth} 个字符的行。</p>
     */
    public static List<String> wrap(List<String> paragraphs, int maxWidth) {
        List<String> out = new ArrayList<>();
        for (String paragraph : paragraphs) {
            if (paragraph == null || paragraph.isBlank()) {
                continue;
            }
            StringBuilder line = new StringBuilder();
            // 先按中文标点断句,再逐句累加
            String[] sentences = paragraph.split("(?<=[。!?;:])");
            for (String sentence : sentences) {
                String piece = sentence.strip();
                if (piece.isEmpty()) {
                    continue;
                }
                if (line.length() > 0 && line.length() + piece.length() > maxWidth) {
                    out.add("&f" + line);
                    line.setLength(0);
                }
                // 单句本身就超长时硬切
                while (piece.length() > maxWidth) {
                    if (line.length() > 0) {
                        out.add("&f" + line);
                        line.setLength(0);
                    }
                    out.add("&f" + piece.substring(0, maxWidth));
                    piece = piece.substring(maxWidth);
                }
                line.append(piece);
            }
            if (line.length() > 0) {
                out.add("&f" + line);
            }
            // 段落之间留一个空行
            out.add("");
        }
        // 去掉末尾多余空行
        while (!out.isEmpty() && out.get(out.size() - 1).isEmpty()) {
            out.remove(out.size() - 1);
        }
        return out;
    }
}
