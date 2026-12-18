package com.minecraftwork.guide.item;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.util.Text;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 便民铃铛的创建、识别与归属判定。
 *
 * <p>铃铛上的"特殊 NBT"使用 Paper 的 {@link PersistentDataContainer}
 * (即物品的 {@code minecraft:custom_data} / NBT 复合标签)写入两个键:</p>
 * <ul>
 *   <li>{@code <bell-key>:owner} —— 领取者的 UUID,字符串。用于判断归属。</li>
 *   <li>{@code <bell-key>:tag}   —— 固定标记串,用于识别"这是本插件的铃铛"。</li>
 * </ul>
 *
 * <p>用 PDC 而不是老的 NBT-API,是因为 Paper 1.20.1 原生支持、
 * 且数据会随物品一起持久化到存档与 NBT 中,无需额外依赖。</p>
 */
public final class BellItem {

    private final GuidePlugin plugin;
    private final NamespacedKey ownerKey;
    private final NamespacedKey tagKey;

    public BellItem(GuidePlugin plugin) {
        this.plugin = plugin;
        // 注意:配置里这两项位于 settings: 段下,不是根节点
        String base = plugin.setting("settings.bell-key", "guide:menu_bell");
        this.ownerKey = keyFor(base, "owner");
        this.tagKey = keyFor(base, "tag");
    }

    /** 把 {@code guide:menu_bell} 展开成 {@code guide:menu_bell_owner} 这样的键。 */
    private static NamespacedKey keyFor(String base, String suffix) {
        String normalized = base == null || base.isBlank() ? "guide:menu_bell" : base.trim();
        int colon = normalized.indexOf(':');
        String namespace = colon > 0 ? normalized.substring(0, colon) : "guide";
        String path = colon > 0 ? normalized.substring(colon + 1) : normalized;
        return new NamespacedKey(namespace.toLowerCase(java.util.Locale.ROOT),
                (path + "_" + suffix).toLowerCase(java.util.Locale.ROOT));
    }

    /** 期望的标记串,从配置读取。 */
    private String expectedTag() {
        return plugin.setting("settings.bell-tag", "bianmin-menu-v1");
    }

    // ------------------------------------------------------------------ 创建

    /** 为指定玩家创建一枚铃铛(数量 1),文字按 {@code to} 的语言渲染。 */
    public ItemStack create(UUID owner, CommandSender to) {
        ItemStack item = new ItemStack(Material.BELL);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        meta.setDisplayName(Text.color(to, plugin.setting("bell.name", "&6便民铃铛")));
        meta.setLore(Text.color(to, bellLore()));
        meta.addItemFlags(ItemFlag.values());

        PersistentDataContainer container = meta.getPersistentDataContainer();
        container.set(ownerKey, PersistentDataType.STRING, owner.toString());
        container.set(tagKey, PersistentDataType.STRING, expectedTag());

        item.setItemMeta(meta);
        return item;
    }

    // ------------------------------------------------------------------ 识别

    /** 是否为本插件的铃铛(只校验标记,不校验归属)。 */
    public boolean isGuideBell(ItemStack item) {
        if (item == null || item.getType() != Material.BELL || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        String tag = meta.getPersistentDataContainer().get(tagKey, PersistentDataType.STRING);
        return expectedTag().equals(tag);
    }

    /** 取出铃铛绑定的所有者 UUID;不是本插件的铃铛或数据缺失时返回 null。 */
    public UUID ownerOf(ItemStack item) {
        if (!isGuideBell(item)) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        String raw = meta.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        if (raw == null) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /** 该物品是否是"这个玩家的"铃铛。 */
    public boolean belongsTo(ItemStack item, Player player) {
        UUID owner = ownerOf(item);
        return owner != null && owner.equals(player.getUniqueId());
    }

    /** 玩家能否使用这枚铃铛(是自己的,或者配置允许使用他人铃铛)。 */
    public boolean canUse(ItemStack item, Player player) {
        if (!isGuideBell(item)) {
            return false;
        }
        if (belongsTo(item, player)) {
            return true;
        }
        return plugin.setting("settings.allow-others-bell", false) && ownerOf(item) == null;
    }

    // ------------------------------------------------------------------ 背包检索

    /**
     * 修复旧版遗留铃铛的名字与说明。
     *
     * <p>早期构建忘记把 {@code &} 代码翻译成 {@code §},这些铃铛的 NBT 里
     * 存的是字面量 "&amp;7手持此铃铛..."。物品文本一旦写进 NBT 就不会自动更新,
     * 所以在这里按当前配置重写一遍,让老铃铛自愈。</p>
     *
     * @return true 表示确实修好了某个槽位
     */
    public boolean refreshDisplay(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        boolean changed = false;
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (!belongsTo(item, player)) {
                continue;
            }
            ItemMeta meta = item.getItemMeta();
            if (meta == null) {
                continue;
            }
            String expectedName = Text.color(player, plugin.setting("bell.name", "&6便民铃铛"));
            List<String> expectedLore = Text.color(player, bellLore());

            if (expectedName.equals(meta.getDisplayName())
                    && expectedLore.equals(meta.getLore())) {
                continue;
            }
            meta.setDisplayName(expectedName);
            meta.setLore(expectedLore);
            item.setItemMeta(meta);
            contents[slot] = item;
            changed = true;
        }
        if (changed) {
            player.getInventory().setContents(contents);
        }
        return changed;
    }

    /** 铃铛物品说明,优先读配置,缺失时用内置默认。 */
    private List<String> bellLore() {
        List<String> lore = plugin.getConfig().getStringList("bell.lore");
        if (lore.isEmpty()) {
            return defaultLore();
        }
        return new ArrayList<>(lore);
    }

    /** 玩家背包(含副手)里是否已有自己的铃铛。 */
    public boolean hasBell(Player player) {
        return findOwnedSlot(player) >= 0;
    }

    /**
     * 找到属于自己的铃铛所在槽位。
     *
     * @return 槽位下标;没找到返回 -1
     */
    public int findOwnedSlot(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (belongsTo(item, player)) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * 给玩家发放铃铛。
     *
     * @param force true 时即使已有铃铛也再给一枚
     * @return true 表示发放成功
     */
    public boolean give(Player player, boolean force) {
        if (!force && hasBell(player)) {
            return false;
        }
        ItemStack bell = create(player.getUniqueId(), player);
        java.util.Map<Integer, ItemStack> leftover = player.getInventory().addItem(bell);
        if (!leftover.isEmpty()) {
            // 背包放不下,直接掉在脚下,避免凭空消失
            for (ItemStack remaining : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), remaining);
            }
        }
        if (plugin.setting("settings.play-sounds", true)) {
            player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, 0.8F, 1.4F);
        }
        return true;
    }

    /** 铃铛的物品说明。 */
    private List<String> defaultLore() {
        List<String> lore = new ArrayList<>();
        lore.add("&7手持此铃铛 &f右键 &7即可打开便民菜单。");
        lore.add("&7铃铛已与你绑定,别人捡到也用不了。");
        lore.add("");
        lore.add("&8· 服务器信息");
        lore.add("&8· 合成配方查询");
        lore.add("&8· 个人坐标与信息");
        return lore;
    }

    /** 供菜单展示用的图标(不绑定归属,仅作视觉)。 */
    public ItemStack displayIcon() {
        ItemStack item = new ItemStack(Material.BELL);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Text.color(plugin.setting("bell.name", "&6便民铃铛")));
            meta.setLore(Text.color(bellLore()));
            meta.addItemFlags(ItemFlag.values());
            item.setItemMeta(meta);
        }
        return item;
    }
}
