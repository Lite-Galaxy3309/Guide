package com.minecraftwork.guide.knowledge;

import java.util.ArrayList;
import java.util.List;

/**
 * 元素周期表的真实排布(分屏显示)。
 *
 * <p>现实中的周期表是 <b>18 列 × 7 周期</b>,外加单独拉出来的镧系、锕系两行。
 * 箱子菜单最多只有 <b>9 列 × 6 行 = 54 格</b>,而且<b>最下面一行要留给翻屏按钮</b>,
 * 所以真正能放元素的只有 <b>9 列 × 5 行 = 45 格</b>。</p>
 *
 * <p>因此这里不把元素压扁重排,而是按真实的族号与周期把表切成四屏,
 * 每个元素相对邻居的位置、以及各族各周期的先后顺序都和现实一致:</p>
 *
 * <pre>
 *   第 1 屏 1-9 族         第 2 屏 10-18 族        第 3 屏 第 6-7 周期
 *   ┌───────────────┐     ┌───────────────┐     ┌───────────────┐
 *   1  H  .  .  .  .        .  .  .  .  He       Cs Ba [镧] Hf …
 *   2  Li Be .  .  .        .  .  B  C  N …       .  .  .  .  Rn
 *   3  Na Mg .  .  .        .  .  Al Si P …       Fr Ra [锕] Rf …
 *   4  K  Ca Sc Ti V …      Ni Cu Zn Ga Ge …       .  .  .  .  Og
 *   5  Rb Sr Y  Zr Nb …     Pd Ag Cd In Sn …
 *   └───────────────┘     └───────────────┘     └───────────────┘
 *
 *   第 4 屏 镧系 / 锕系
 *   ┌───────────────┐
 *   La Ce Pr Nd Pm …  (57-65)
 *   Tb Dy Ho Er Tm …  (66-71)
 *   Ac Th Pa U  Np …  (89-97)
 *   Bk Cf Es Fm Md …  (98-103)
 *   └───────────────┘
 * </pre>
 *
 * <p>第 6、7 周期第 3 族在现实表里正是镧系/锕系的"占位",这里放跳转按钮,
 * 点一下直接翻到第 4 屏看那 30 个元素。</p>
 */
public final class PeriodicLayout {

    /** 每屏的列数。 */
    public static final int COLUMNS = 9;

    /** 每屏的行数。 */
    public static final int ROWS = 6;

    /** 每屏格子数(含最下面一行导航)。 */
    public static final int SLOTS = COLUMNS * ROWS;

    /** 留给元素的行数 —— 最后一行必须留给翻屏按钮。 */
    public static final int ELEMENT_ROWS = ROWS - 1;

    /** 可放元素的格子数(0-44)。 */
    public static final int ELEMENT_SLOTS = COLUMNS * ELEMENT_ROWS;

    /** 底部导航行的起始槽位(45)。 */
    public static final int NAV_ROW_START = ELEMENT_SLOTS;

    /**
     * 周期表的四屏。
     */
    public enum Page {

        /** 第 1 屏:第 1-5 周期,1-9 族。 */
        MAIN_LEFT("第 1-5 周期 · 1-9 族"),

        /** 第 2 屏:第 1-5 周期,10-18 族。 */
        MAIN_RIGHT("第 1-5 周期 · 10-18 族"),

        /** 第 3 屏:第 6-7 周期,1-18 族。 */
        LOWER("第 6-7 周期"),

        /** 第 4 屏:镧系(57-71)与锕系(89-103)。 */
        F_BLOCK("镧系 · 锕系");

        private final String label;

        Page(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        /** 按顺序取上一屏,第一屏返回 null。 */
        public Page previous() {
            return this == MAIN_LEFT ? null : values()[ordinal() - 1];
        }

        /** 按顺序取下一屏,最后一屏返回 null。 */
        public Page next() {
            return this == F_BLOCK ? null : values()[ordinal() + 1];
        }
    }

    /**
     * 元素在某一屏上的落点。
     *
     * @param page  所在屏
     * @param slot  该屏内的槽位下标(0-44,始终落在元素区,不会压到导航行)
     */
    public record Placed(Page page, int slot, Element element) {
    }

    private PeriodicLayout() {
    }

    /** 元素是否属于镧系(57-71)。 */
    public static boolean isLanthanide(int number) {
        return number >= 57 && number <= 71;
    }

    /** 元素是否属于锕系(89-103)。 */
    public static boolean isActinide(int number) {
        return number >= 89 && number <= 103;
    }

    /** 元素是否属于 f 区(镧系或锕系)。 */
    public static boolean isFBlock(int number) {
        return isLanthanide(number) || isActinide(number);
    }

    /**
     * 计算某个元素落在哪一屏、哪个槽位。
     *
     * <p>返回值保证 {@code slot < ELEMENT_SLOTS},不会占用底部导航行。</p>
     *
     * @return 落点;元素不属于任何一屏时返回 null
     */
    public static Placed place(Element element) {
        int number = element.number();
        int period = element.period();
        int group = element.group();

        // 镧系 / 锕系:单独一屏,上下各占两行
        if (isFBlock(number)) {
            int index = isLanthanide(number) ? number - 57 : number - 89;
            // 镧系占第 0-1 行,锕系占第 2-3 行
            int baseRow = isLanthanide(number) ? 0 : 2;
            int row = baseRow + index / COLUMNS;
            int column = index % COLUMNS;
            return new Placed(Page.F_BLOCK, row * COLUMNS + column, element);
        }

        // 第 1-5 周期:左右两屏各放一半族
        if (period >= 1 && period <= 5) {
            if (group >= 1 && group <= 9) {
                return new Placed(Page.MAIN_LEFT, (period - 1) * COLUMNS + (group - 1), element);
            }
            if (group >= 10 && group <= 18) {
                return new Placed(Page.MAIN_RIGHT, (period - 1) * COLUMNS + (group - 10), element);
            }
            return null;
        }

        // 第 6-7 周期:一屏放两个整周期,每个周期占两行(18 列 = 9 + 9)
        if (period == 6 || period == 7) {
            if (group >= 1 && group <= 18) {
                int row = (period - 6) * 2 + (group > 9 ? 1 : 0);
                int column = (group - 1) % COLUMNS;
                return new Placed(Page.LOWER, row * COLUMNS + column, element);
            }
        }
        return null;
    }

    /**
     * 现实周期表里第 6、7 周期第 3 族的位置 —— 那里其实是镧系/锕系的占位。
     *
     * @return 该槽位是否应放"镧系 / 锕系"跳转按钮
     */
    public static boolean isFBlockPlaceholder(Page page, int slot) {
        if (page != Page.LOWER) {
            return false;
        }
        // 第 6 周期(第 0 行)第 3 族(第 2 列)= 槽 2
        // 第 7 周期(第 2 行)第 3 族(第 2 列)= 槽 20
        return slot == 2 || slot == 2 * COLUMNS + 2;
    }

    /** 取出某一屏上的全部元素。 */
    public static List<Placed> elementsOn(Page page, List<Element> all) {
        List<Placed> out = new ArrayList<>();
        for (Element element : all) {
            Placed placed = place(element);
            if (placed != null && placed.page() == page) {
                out.add(placed);
            }
        }
        return out;
    }
}
