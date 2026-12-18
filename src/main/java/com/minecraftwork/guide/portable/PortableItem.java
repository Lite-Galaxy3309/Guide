package com.minecraftwork.guide.portable;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 便携道具物品:统一用「玩家头颅」当载体,贴图走 Base64 的 textures 属性。
 *
 * <p>物品靠 PDC 识别,所以普通玩家头颅不会被误认;背包还额外带一个实例 UUID,
 * 用来把「这一个背包」的物品内容和别的背包区分开。</p>
 */
public final class PortableItem {

    /** 背包(小/中/大/特大共用同一个贴图)。 */
    private static final String HEAD_BACKPACK =
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUv"
                    + "NGNiM2FjZGMxMWNhNzQ3YmY3MTBlNTlmNGM4ZTliM2Q5NDlmZGQzNjRjNjg2OTgzMWNhODc4ZjA3NjNkMTc4NyJ9fX0=";

    /** 便携工作台。 */
    private static final String HEAD_CRAFTING =
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUv"
                    + "NGMzNjA0NTIwOGY5YjVkZGNmOGM0NDMzZTQyNGIxY2ExN2I5NGY2Yjk2MjAyZmIxZTUyNzBlZThkNTM4ODFiMSJ9fX0=";

    /** 垃圾桶。 */
    private static final String HEAD_TRASH =
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUv"
                    + "NGVkNjc5OTE0OTc4OGI5ZTkwMTY4MTFkM2EzZDBlZDFmNTUyNTMwZDY3Zjk4Njk0NTAzMmQ2ZTQzOWZhODk5ZCJ9fX0=";

    /** 便携末影箱。 */
    private static final String HEAD_ENDER =
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUv"
                    + "ODdhY2I4Yjk5ZDQ3OGJhMzUwNTNlOWYyMTJhY2I1YzU1Y2MxNDQ4NDA0NjhmZDAyNDJiMzlmNWJkNzVhY2I0MSJ9fX0=";

    private final GuidePlugin plugin;
    private final NamespacedKey typeKey;
    private final NamespacedKey idKey;
    private final NamespacedKey nameKey;

    public PortableItem(GuidePlugin plugin) {
        this.plugin = plugin;
        this.typeKey = new NamespacedKey(plugin, "portable_type");
        this.idKey = new NamespacedKey(plugin, "portable_id");
        this.nameKey = new NamespacedKey(plugin, "portable_name");
    }

    /* ------------------------------------------------------------------ 造物 */

    public ItemStack create(PortableType type) {
        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta raw = stack.getItemMeta();
        if (!(raw instanceof SkullMeta meta)) {
            return stack;
        }

        meta.setPlayerProfile(profile(textureOf(type)));
        meta.setDisplayName(Text.color(nameOf(type)));
        meta.setLore(Text.color(loreOf(type)));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS,
                ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_DYE);

        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, type.id());
        if (type.isBackpack()) {
            meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING,
                    UUID.randomUUID().toString());
        }

        stack.setItemMeta(meta);
        return stack;
    }

    private static PlayerProfile profile(String base64) {
        // 用贴图串本身派生一个稳定 UUID,避免所有头颅共用一个身份
        UUID uuid = UUID.nameUUIDFromBytes(base64.getBytes(StandardCharsets.UTF_8));
        PlayerProfile profile = Bukkit.createProfileExact(uuid, "Portable");
        profile.setProperty(new ProfileProperty("textures", base64));
        return profile;
    }

    private static String textureOf(PortableType type) {
        return switch (type) {
            case CRAFTING -> HEAD_CRAFTING;
            case TRASH -> HEAD_TRASH;
            case ENDER_CHEST -> HEAD_ENDER;
            default -> HEAD_BACKPACK;
        };
    }

    /**
     * 把物品的背包实例 id 换成一个新的。
     *
     * <p>用来防复制:每次打开背包都换新 id 并把内容迁过去,复制品手里还是旧 id,
     * 而旧 id 的数据已经被搬走,所以两个物品永远不会指向同一份存储。</p>
     */
    public ItemStack withNewId(ItemStack stack, String newId) {
        if (stack == null) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, newId);
        ItemStack copy = stack.clone();
        copy.setItemMeta(meta);
        return copy;
    }

    /* ------------------------------------------------------------------ 识别 */

    public PortableType typeOf(ItemStack stack) {
        if (stack == null || stack.getType() != Material.PLAYER_HEAD || !stack.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return null;
        }
        String id = meta.getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
        return PortableType.byId(id);
    }

    /** 背包实例的 uuid 字符串;不是背包或没写过则返回 null。 */
    public String backpackIdOf(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return null;
        }
        return meta.getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
    }

    /* ------------------------------------------------------------------ 文案 */

    private String nameOf(PortableType type) {
        return plugin.getConfig().getString("portable.names." + type.key(),
                "&6" + type.displayName());
    }

    private List<String> loreOf(PortableType type) {
        List<String> lore = plugin.getConfig().getStringList("portable.lore." + type.key());
        if (lore.isEmpty()) {
            lore = plugin.getConfig().getStringList("portable.lore.backpack");
        }
        if (lore.isEmpty()) {
            lore = new ArrayList<>();
            lore.add("&7右键空气或方块打开");
        }
        return lore;
    }

    /* ------------------------------------------------------------------ 命名 */

    /** 背包的自定义名字;没命名过返回 null。 */
    public String nameOf(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return null;
        }
        String name = meta.getPersistentDataContainer().get(nameKey, PersistentDataType.STRING);
        return name == null || name.isBlank() ? null : name;
    }

    /** 写入背包名字,同时刷新物品显示名。 */
    public ItemStack withName(ItemStack stack, String rawName) {
        if (stack == null) {
            return null;
        }
        String name = sanitize(rawName);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.getPersistentDataContainer().set(nameKey, PersistentDataType.STRING, name);
        meta.setDisplayName(Text.color("&6" + name));
        ItemStack copy = stack.clone();
        copy.setItemMeta(meta);
        return copy;
    }

    /** 名字只留可显示字符:去掉颜色码与尖括号(防止串到 MiniMessage / 乱码),并限长。 */
    public String sanitize(String raw) {
        if (raw == null) {
            return "";
        }
        String cleaned = raw.replaceAll("[&§<>]", "").trim();
        int max = Math.max(4, plugin.getConfig().getInt("portable.backpack-name-max-length", 24));
        if (cleaned.length() > max) {
            cleaned = cleaned.substring(0, max);
        }
        return cleaned;
    }

    /** 界面标题:有自定义名字就用名字。 */
    public String titleOf(PortableType type, String customName) {
        if (customName != null && !customName.isBlank()) {
            return "&8" + customName;
        }
        return titleOf(type);
    }

    /** 界面标题。 */
    public String titleOf(PortableType type) {
        return plugin.getConfig().getString("portable.titles." + type.key(),
                "&8" + type.displayName());
    }
}
