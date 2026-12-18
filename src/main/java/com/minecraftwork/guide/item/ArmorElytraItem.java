package com.minecraftwork.guide.item;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * 「盔甲鞘翅」:外形与行为都是鞘翅(可滑翔、可烟花加速),但额外带胸甲的护甲值。
 *
 * <h2>为什么用鞘翅当底,而不是胸甲</h2>
 * <p>胸甲槽只能放一件物品,原版渲染也只会画一个模型 —— 穿胸甲就看不到鞘翅。
 * 想让玩家"看起来是鞘翅、又能滑翔、还能被烟花火箭加速",唯一稳的做法是
 * <b>物品本体用 {@link Material#ELYTRA}</b>(滑翔/烟花加速都是原版原生行为),
 * 再用 {@link ItemMeta#addAttributeModifier} 补上胸甲的护甲属性:</p>
 * <ul>
 *   <li>{@code GENERIC_ARMOR = 10} —— 和下界合金胸甲同数值</li>
 *   <li>{@code GENERIC_ARMOR_TOUGHNESS = 3}</li>
 *   <li>{@code GENERIC_KNOCKBACK_RESISTANCE = 0.1}</li>
 * </ul>
 * <p>这样护甲值是实打实计入的(受伤减免、耐久消耗都按胸甲算),
 * 同时鞘翅的滑翔与烟花加速完全不用自己模拟。</p>
 */
public final class ArmorElytraItem {

    private final GuidePlugin plugin;
    private final NamespacedKey tagKey;
    private final NamespacedKey recipeKey;
    private final UUID armorUuid = UUID.nameUUIDFromBytes("guide:armor_elytra_armor".getBytes(StandardCharsets.UTF_8));
    private final UUID toughnessUuid = UUID.nameUUIDFromBytes("guide:armor_elytra_toughness".getBytes(StandardCharsets.UTF_8));
    private final UUID knockbackUuid = UUID.nameUUIDFromBytes("guide:armor_elytra_knockback".getBytes(StandardCharsets.UTF_8));

    public ArmorElytraItem(GuidePlugin plugin) {
        this.plugin = plugin;
        final String base = plugin.setting("settings.armor-elytra-key", "guide:armor_elytra");
        final int colon = base.indexOf(':');
        final String namespace = colon > 0 ? base.substring(0, colon) : "guide";
        final String path = colon > 0 ? base.substring(colon + 1) : base;
        this.tagKey = new NamespacedKey(namespace.toLowerCase(java.util.Locale.ROOT),
                path.toLowerCase(java.util.Locale.ROOT));
        this.recipeKey = new NamespacedKey(namespace.toLowerCase(java.util.Locale.ROOT),
                (path + "_recipe").toLowerCase(java.util.Locale.ROOT));
    }

    /** 耐久机制是否开启(true = 飞行/受击会掉耐久)。 */
    public boolean durabilityEnabled() {
        return plugin.setting("settings.armor-elytra-durability", true);
    }

    /** 当前物品的原版耐久上限(鞘翅 432;旧版胸甲形态 592)。 */
    public int maxDurability(ItemStack item) {
        return item == null ? 432 : item.getType().getMaxDurability();
    }

    /** 已用掉的耐久(原版 damage 值)。 */
    public int used(ItemStack item) {
        if (item == null) {
            return 0;
        }
        final ItemMeta meta = item.getItemMeta();
        if (meta instanceof org.bukkit.inventory.meta.Damageable) {
            return ((org.bukkit.inventory.meta.Damageable) meta).getDamage();
        }
        return 0;
    }

    /**
     * 扣原版耐久;到上限就返回 true(调用方负责把物品清空)。
     * 飞行那条由原版自己扣,这里只负责"受到伤害"那一半。
     */
    public boolean damage(ItemStack item, int amount) {
        if (item == null || amount <= 0 || !durabilityEnabled()) {
            return false;
        }
        final ItemMeta meta = item.getItemMeta();
        if (!(meta instanceof org.bukkit.inventory.meta.Damageable)) {
            return false;
        }
        final org.bukkit.inventory.meta.Damageable damageable =
                (org.bukkit.inventory.meta.Damageable) meta;
        final int max = maxDurability(item);
        final int next = damageable.getDamage() + amount;
        if (max > 0 && next >= max) {
            return true;
        }
        damageable.setDamage(next);
        item.setItemMeta(meta);
        return false;
    }

    /** 按当前开关校正身上的物品:关掉机制 → 设为不可破坏(已扣的耐久不回满)。 */
    public void normalize(ItemStack item) {
        if (!isArmorElytra(item)) {
            return;
        }
        final ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        final boolean wantUnbreakable = !durabilityEnabled();
        if (meta.isUnbreakable() != wantUnbreakable) {
            meta.setUnbreakable(wantUnbreakable);
            item.setItemMeta(meta);
        }
    }

    public NamespacedKey tagKey() {
        return this.tagKey;
    }

    /** 解锁标记用的键(配方门槛)。 */
    public NamespacedKey unlockKey() {
        return new NamespacedKey(this.tagKey.getNamespace(), this.tagKey.getKey() + "_unlocked");
    }

    /** 造一件「盔甲鞘翅」。 */
    public ItemStack create() {
        final ItemStack item = new ItemStack(Material.ELYTRA);
        final ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(color(plugin.setting("settings.armor-elytra-name", "&b盔甲鞘翅")));
            final List<String> lore = new java.util.ArrayList<String>();
            lore.add(color(plugin.setting("settings.armor-elytra-lore-1", "&7穿在身上:滑翔 · 烟花火箭加速")));
            lore.add(color(plugin.setting("settings.armor-elytra-lore-2", "&8鞘翅与下界合金胸甲合二为一")));
            meta.setLore(lore);
            // 耐久机制开关:开 = 正常掉耐久(飞行/受击);关 = 不可破坏、永不掉耐久
            final boolean consume = durabilityEnabled();
            meta.setUnbreakable(!consume);
            if (consume) {
                meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
            }
            // 回到原版耐久:用鞘翅自带的 432 点,飞行由原版扣;
            // 只有"关掉耐久机制"时才设成不可破坏。
            meta.setUnbreakable(false);
            // 护甲属性:和下界合金胸甲一致
            addModifier(meta, Attribute.GENERIC_ARMOR, this.armorUuid, "guide_armor_elytra_armor",
                    plugin.getConfig().getDouble("settings.armor-elytra-armor", 10.0D));
            addModifier(meta, Attribute.GENERIC_ARMOR_TOUGHNESS, this.toughnessUuid, "guide_armor_elytra_toughness",
                    plugin.getConfig().getDouble("settings.armor-elytra-toughness", 3.0D));
            addModifier(meta, Attribute.GENERIC_KNOCKBACK_RESISTANCE, this.knockbackUuid,
                    "guide_armor_elytra_knockback",
                    plugin.getConfig().getDouble("settings.armor-elytra-knockback", 0.1D));
            meta.getPersistentDataContainer().set(this.tagKey, PersistentDataType.BYTE, Byte.valueOf((byte) 1));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static void addModifier(ItemMeta meta, Attribute attribute, UUID uuid, String name, double amount) {
        try {
            meta.addAttributeModifier(attribute, new AttributeModifier(
                    uuid, name, amount, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlot.CHEST));
        } catch (Throwable ignored) {
            // 属性名不可用时跳过,不影响物品本身可用
        }
    }

    private String color(String text) {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    /** 判断某个物品是不是「盔甲鞘翅」(旧版的胸甲形态也认)。 */
    public boolean isArmorElytra(ItemStack item) {
        if (item == null) {
            return false;
        }
        if (item.getType() != Material.ELYTRA && item.getType() != Material.NETHERITE_CHESTPLATE) {
            return false;
        }
        final ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(this.tagKey, PersistentDataType.BYTE);
    }

    /** 旧版(胸甲形态)的盔甲鞘翅,需要监听器模拟滑翔;新版的鞘翅形态不需要。 */
    public boolean isLegacyChestplate(ItemStack item) {
        return item != null && item.getType() == Material.NETHERITE_CHESTPLATE && isArmorElytra(item);
    }

    /** 玩家身上(胸甲槽)是不是穿着「盔甲鞘翅」。 */
    public boolean isWearing(Player player) {
        return player != null && isArmorElytra(player.getInventory().getChestplate());
    }

    /** 注册合成:鞘翅 + 下界合金胸甲 → 盔甲鞘翅。 */
    public void registerRecipe() {
        if (!plugin.setting("settings.armor-elytra-recipe", true)) {
            return;
        }
        try {
            plugin.getServer().removeRecipe(this.recipeKey);
            final ShapelessRecipe recipe = new ShapelessRecipe(this.recipeKey, create());
            recipe.addIngredient(new RecipeChoice.MaterialChoice(Material.ELYTRA));
            recipe.addIngredient(new RecipeChoice.MaterialChoice(Material.NETHERITE_CHESTPLATE));
            plugin.getServer().addRecipe(recipe);
        } catch (Throwable t) {
            plugin.getLogger().warning("注册「盔甲鞘翅」合成失败:" + t.getMessage());
        }
    }
}
