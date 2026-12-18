package com.minecraftwork.guide.portable;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * 便携道具的类型。
 *
 * <p>{@code size = 0} 表示它不是容器(便携工作台直接用原版工作台界面)。</p>
 */
public enum PortableType {

    CRAFTING("crafting", "便携工作台", 0),
    TRASH("trash", "垃圾桶", 27),
    ENDER_CHEST("ender-chest", "便携末影箱", 27),
    BACKPACK_S("backpack-s", "小背包", 18),
    BACKPACK_M("backpack-m", "中背包", 27),
    BACKPACK_L("backpack-l", "大背包", 36),
    BACKPACK_XL("backpack-xl", "特大背包", 54);

    private final String id;
    private final String displayName;
    private final int size;

    PortableType(String id, String displayName, int size) {
        this.id = id;
        this.displayName = displayName;
        this.size = size;
    }

    public String id() {
        return id;
    }

    /** config.yml 里的键名,与 {@link #id()} 一致。 */
    public String key() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    /** 容器格数;0 表示不是容器。 */
    public int size() {
        return size;
    }

    public boolean isContainer() {
        return size > 0;
    }

    public boolean isBackpack() {
        return size > 0 && this != TRASH && this != ENDER_CHEST;
    }

    public static PortableType byId(String id) {
        if (id == null) {
            return null;
        }
        String key = id.trim();
        for (PortableType type : values()) {
            if (type.id.equalsIgnoreCase(key)) {
                return type;
            }
        }
        return null;
    }

    /** 便携容器的 InventoryHolder。 */
    public static final class Holder implements InventoryHolder {

        private final PortableType type;
        private final String backpackId;
        private Inventory inventory;

        public Holder(PortableType type, String backpackId) {
            this.type = type;
            this.backpackId = backpackId;
        }

        public PortableType type() {
            return type;
        }

        /** 背包实例的唯一 id;垃圾桶/工作台为 null。 */
        public String backpackId() {
            return backpackId;
        }

        public void attach(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
