package com.minecraftwork.guide.gui;

import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * 便民菜单的 InventoryHolder。
 *
 * <p>用 instanceof 识别界面,比比较标题字符串可靠;同时记录每个槽位对应的动作。</p>
 *
 * <p>动作分两种登记方式:</p>
 * <ul>
 *   <li>{@link #action(int, Runnable)} —— 不分鼠标键,点一下就执行</li>
 *   <li>{@link #action(int, ClickType, Runnable)} —— 区分左键/右键,
 *       例如家园列表"左键传送、右键删除"</li>
 * </ul>
 */
public final class GuideHolder implements InventoryHolder {

    /** 槽位 -> 点击动作(不分鼠标键)。 */
    private final Map<Integer, Runnable> actions = new HashMap<>();

    /** 槽位 -> 鼠标键 -> 动作。 */
    private final Map<Integer, Map<ClickType, Runnable>> typedActions = new HashMap<>();

    private Inventory inventory;

    public void attach(Inventory inventory) {
        this.inventory = inventory;
    }

    public void action(int slot, Runnable action) {
        if (action != null) {
            actions.put(slot, action);
        }
    }

    /** 登记一个区分鼠标键的动作。 */
    public void action(int slot, ClickType type, Runnable action) {
        if (action != null) {
            typedActions.computeIfAbsent(slot, key -> new EnumMap<>(ClickType.class)).put(type, action);
        }
    }

    public Runnable action(int slot) {
        return actions.get(slot);
    }

    /**
     * 取某个槽位在指定鼠标键下要执行的动作。
     *
     * <p>Shift 点击归一到普通左/右键;若该槽位登记了分键动作但没有匹配项,
     * 则退到左键动作,最后退到"不分鼠标键"的动作。</p>
     */
    public Runnable action(int slot, ClickType type) {
        Map<ClickType, Runnable> map = typedActions.get(slot);
        if (map != null && !map.isEmpty()) {
            Runnable direct = map.get(normalize(type));
            if (direct != null) {
                return direct;
            }
            Runnable left = map.get(ClickType.LEFT);
            if (left != null) {
                return left;
            }
            return map.values().iterator().next();
        }
        return actions.get(slot);
    }

    private static ClickType normalize(ClickType type) {
        return switch (type) {
            case LEFT, SHIFT_LEFT -> ClickType.LEFT;
            case RIGHT, SHIFT_RIGHT -> ClickType.RIGHT;
            default -> type;
        };
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
