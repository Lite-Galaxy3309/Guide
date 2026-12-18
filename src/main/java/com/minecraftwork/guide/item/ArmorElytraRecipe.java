package com.minecraftwork.guide.item;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;
import org.bukkit.enchantments.Enchantment;

import java.util.HashMap;
import java.util.Map;

/**
 * 「盔甲鞘翅」的合成与附魔规则。
 *
 * <h2>合成(按服务器自己的配方)</h2>
 * <pre>
 *   紫水晶碎片   钻石     回响碎片
 *   鞘翅        下界合金胸甲  鞘翅
 *   下界合金锭   红石     下界合金锭
 * </pre>
 *
 * <h2>附魔</h2>
 * <p>鞘翅在原版只吃"耐久/经验修补",保护、荆棘这些会被 {@code canEnchant} 拦掉。
 * 这里在铁砧里<b>绕过原版判定</b>:只要有一边是我们的盔甲鞘翅,就把两边的附魔
 * 直接合并写进结果物品,于是保护/荆棘/爆炸保护等全部能打上去、并且真实生效。</p>
 */
public final class ArmorElytraRecipe implements Listener {

    private final GuidePlugin plugin;
    private final NamespacedKey recipeKey;

    public ArmorElytraRecipe(GuidePlugin plugin) {
        this.plugin = plugin;
        final String base = plugin.setting("settings.armor-elytra-key", "guide:armor_elytra");
        final int colon = base.indexOf(':');
        final String namespace = colon > 0 ? base.substring(0, colon) : "guide";
        final String path = colon > 0 ? base.substring(colon + 1) : base;
        this.recipeKey = new NamespacedKey(namespace.toLowerCase(java.util.Locale.ROOT),
                (path + "_craft").toLowerCase(java.util.Locale.ROOT));
    }

    /** 注册有序合成。 */
    public void register() {
        if (!plugin.setting("settings.armor-elytra-recipe", true)) {
            return;
        }
        try {
            plugin.getServer().removeRecipe(this.recipeKey);
            final ShapedRecipe recipe = new ShapedRecipe(this.recipeKey, plugin.armorElytra().create());
            recipe.shape("ABC", "DEF", "GHI");
            recipe.setIngredient('A', Material.AMETHYST_SHARD);
            recipe.setIngredient('B', Material.DIAMOND);
            recipe.setIngredient('C', Material.ECHO_SHARD);
            recipe.setIngredient('D', Material.ELYTRA);
            recipe.setIngredient('E', Material.NETHERITE_CHESTPLATE);
            recipe.setIngredient('F', Material.ELYTRA);
            recipe.setIngredient('G', Material.NETHERITE_INGOT);
            recipe.setIngredient('H', Material.REDSTONE);
            recipe.setIngredient('I', Material.NETHERITE_INGOT);
            plugin.getServer().addRecipe(recipe);
        } catch (Throwable t) {
            plugin.getLogger().warning("注册「盔甲鞘翅」合成失败:" + t.getMessage());
        }
    }

    /**
     * 合成前的解锁检查(<b>强制拦截</b>)。
     *
     * <p>解锁状态直接用原版的"配方已解锁"标记,所以：</p>
     * <ul>
     *   <li>没解锁 → 结果清空,摆对了也合不出来;</li>
     *   <li>解锁方式两种:原版命令 {@code /recipe give <玩家> guide:armor_elytra_craft},
     *       或权限 {@code guide.armor-elytra.bypass}(管理员/测试用)。</li>
     * </ul>
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        final CraftingInventory inventory = event.getInventory();
        final ItemStack result = inventory.getResult();
        if (!plugin.armorElytra().isArmorElytra(result)) {
            return;
        }
        if (!(event.getView().getPlayer() instanceof Player)) {
            return;
        }
        final Player player = (Player) event.getView().getPlayer();
        // 和便携道具同一套解锁:管理员永远放行,其他人必须在解锁页面付等级解锁
        if (plugin.portable().unlock().isUnlocked(player, "armor-elytra")) {
            // 解锁后顺手让原版配方书也认这个配方
            player.discoverRecipe(this.recipeKey);
            return;
        }
        inventory.setResult(null);
        player.sendMessage(ChatColor.RED + "你还没有解锁「盔甲鞘翅」的配方。");
    }

    /** 铁砧:允许把任意胸甲附魔打到盔甲鞘翅上(绕过原版 canEnchant)。 */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        final AnvilInventory inventory = event.getInventory();
        final ItemStack left = inventory.getItem(0);
        final ItemStack right = inventory.getItem(1);
        final boolean leftIsOurs = plugin.armorElytra().isArmorElytra(left);
        final boolean rightIsOurs = plugin.armorElytra().isArmorElytra(right);
        if (!leftIsOurs && !rightIsOurs) {
            return;
        }
        final ItemStack base = leftIsOurs ? left.clone() : right.clone();
        final ItemStack other = leftIsOurs ? right : left;
        if (other == null || other.getType() == Material.AIR) {
            return;
        }
        final Map<Enchantment, Integer> merged = new HashMap<Enchantment, Integer>();
        collect(base, merged);
        collect(other, merged);
        final ItemMeta meta = base.getItemMeta();
        if (meta == null) {
            return;
        }
        for (Enchantment enchantment : meta.getEnchants().keySet()) {
            meta.removeEnchant(enchantment);
        }
        for (Map.Entry<Enchantment, Integer> entry : merged.entrySet()) {
            meta.addEnchant(entry.getKey(), entry.getValue().intValue(), true);
        }
        if (meta instanceof Repairable) {
            ((Repairable) meta).setRepairCost(Math.max(0,
                    ((Repairable) meta).getRepairCost() - 1));
        }
        base.setItemMeta(meta);
        event.setResult(base);
    }

    private static void collect(ItemStack item, Map<Enchantment, Integer> out) {
        if (item == null) {
            return;
        }
        for (Map.Entry<Enchantment, Integer> entry : item.getEnchantments().entrySet()) {
            final Integer current = out.get(entry.getKey());
            final int level = entry.getValue().intValue();
            if (current == null || level > current.intValue()) {
                out.put(entry.getKey(), Integer.valueOf(level));
            }
        }
    }
}
