package com.minecraftwork.guide.portable;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;

import java.util.ArrayList;
import java.util.List;

/**
 * 便携道具的合成配方。
 *
 * <pre>
 * 垃圾桶          便携工作台        便携末影箱
 *  铁 铁 铁        紫 钻 紫          末影 紫 末影
 *  铁 岩 铁        铁 台 铁          钻  箱 钻
 *  铁 铁 铁        紫 钻 紫          末影 紫 末影
 *
 * 小背包            中/大/特大背包(升级)
 *  线 皮 线          紫(或钻/合金) 皮 紫
 *  线 箱 线          钻      前一档  钻
 *  皮 皮 皮          皮      皮      皮
 * </pre>
 *
 * <p><b>背包的升级链</b>:小背包中央是箱子;中背包中央是「小背包」,大背包中央是「中背包」,
 * 特大背包中央是「大背包」。</p>
 *
 * <p>背包是带 PDC 的玩家头颅,没法用普通材料精确匹配(每只背包的实例 id 都不同),
 * 所以配方中央统一声明成 {@code PLAYER_HEAD},真正的「必须是前一档背包」在
 * {@link PrepareItemCraftEvent} 里按 PDC 校验,不匹配就把结果置空。</p>
 *
 * <p>升级时被吃掉的那只背包里的东西会<b>迁移</b>到成品上,不会掉。</p>
 */
public final class PortableRecipe implements Listener {

    private final GuidePlugin plugin;
    private final PortableItem item;
    private final PortableManager manager;
    private final List<NamespacedKey> keys = new ArrayList<>();

    public PortableRecipe(GuidePlugin plugin, PortableItem item, PortableManager manager) {
        this.plugin = plugin;
        this.item = item;
        this.manager = manager;
    }

    /* ------------------------------------------------------------------ 注册 */

    public void register() {
        unregister();
        if (!plugin.getConfig().getBoolean("portable.recipes-enabled", true)) {
            return;
        }

        // 垃圾桶:中间一个岩浆桶,围上八个铁锭
        add(PortableType.TRASH, new String[]{"III", "ILI", "III"},
                new char[]{'I', 'L'},
                new Material[]{Material.IRON_INGOT, Material.LAVA_BUCKET});

        // 便携工作台:中间工作台,四角紫水晶,上下钻石,左右铁锭
        add(PortableType.CRAFTING, new String[]{"ADA", "ICI", "ADA"},
                new char[]{'A', 'D', 'I', 'C'},
                new Material[]{Material.AMETHYST_SHARD, Material.DIAMOND,
                        Material.IRON_INGOT, Material.CRAFTING_TABLE});

        // 便携末影箱:中间末影箱,四角末影珍珠,上下紫水晶,左右钻石
        add(PortableType.ENDER_CHEST, new String[]{"PAP", "DED", "PAP"},
                new char[]{'P', 'A', 'D', 'E'},
                new Material[]{Material.ENDER_PEARL, Material.AMETHYST_SHARD,
                        Material.DIAMOND, Material.ENDER_CHEST});

        // 小背包:中央普通箱子
        add(PortableType.BACKPACK_S, new String[]{"SLS", "SCS", "LLL"},
                new char[]{'S', 'L', 'C'},
                new Material[]{Material.STRING, Material.LEATHER, Material.CHEST});

        // 中背包:线换紫水晶,中央换成「小背包」(按 PDC 校验)
        add(PortableType.BACKPACK_M, new String[]{"ALA", "ACA", "LLL"},
                new char[]{'A', 'L', 'C'},
                new Material[]{Material.AMETHYST_SHARD, Material.LEATHER, Material.PLAYER_HEAD});

        // 大背包:线换钻石,中央换成「中背包」
        add(PortableType.BACKPACK_L, new String[]{"DLD", "DCD", "LLL"},
                new char[]{'D', 'L', 'C'},
                new Material[]{Material.DIAMOND, Material.LEATHER, Material.PLAYER_HEAD});

        // 特大背包:上角换下界合金,中央换成「大背包」
        add(PortableType.BACKPACK_XL, new String[]{"NLN", "DCD", "LLL"},
                new char[]{'N', 'L', 'D', 'C'},
                new Material[]{Material.NETHERITE_INGOT, Material.LEATHER,
                        Material.DIAMOND, Material.PLAYER_HEAD});
    }

    private void add(PortableType type, String[] shape, char[] symbols, Material[] materials) {
        NamespacedKey key = new NamespacedKey(plugin,
                "portable_" + type.key().replace('-', '_'));
        try {
            ShapedRecipe recipe = new ShapedRecipe(key, item.create(type));
            recipe.shape(shape);
            for (int index = 0; index < symbols.length; index++) {
                recipe.setIngredient(symbols[index], materials[index]);
            }
            Bukkit.addRecipe(recipe);
            keys.add(key);
            plugin.getLogger().info("已注册配方: " + type.displayName());
        } catch (Throwable throwable) {
            plugin.getLogger().warning("注册 " + type.displayName() + " 配方失败: " + throwable);
        }
    }

    public void unregister() {
        for (NamespacedKey key : keys) {
            try {
                Bukkit.removeRecipe(key);
            } catch (Throwable ignored) {
                // 没注册过就算了
            }
        }
        keys.clear();
    }

    /* ------------------------------------------------------------------ 校验 */

    /** 升级配方要求的中央物品;小背包(中央是箱子)返回 null。 */
    private static PortableType previousOf(PortableType type) {
        return switch (type) {
            case BACKPACK_M -> PortableType.BACKPACK_S;
            case BACKPACK_L -> PortableType.BACKPACK_M;
            case BACKPACK_XL -> PortableType.BACKPACK_L;
            default -> null;
        };
    }

    private static ItemStack matrixCenter(CraftingInventory inventory) {
        ItemStack[] matrix = inventory.getMatrix();
        return matrix != null && matrix.length > 4 ? matrix[4] : null;
    }

    /** 每次合成预览都现造结果:背包会拿到新的实例 id。 */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareItemCraftEvent event) {
        CraftingInventory inventory = event.getInventory();
        ItemStack result = inventory.getResult();
        if (result == null) {
            return;
        }
        PortableType target = item.typeOf(result);
        if (target == null) {
            return;
        }

        // 没解锁这个配方就不给成品
        if (event.getView().getPlayer() instanceof org.bukkit.entity.Player player
                && !manager.unlock().isUnlocked(player, target)) {
            inventory.setResult(null);
            return;
        }

        PortableType need = previousOf(target);
        ItemStack center = matrixCenter(inventory);
        if (need != null && item.typeOf(center) != need) {
            // 中央不是指定的前一档背包(或者只是个普通头颅),不给成品
            inventory.setResult(null);
            return;
        }

        ItemStack fresh = item.create(target);
        // 升级时继承被消耗那只背包的名字
        String inherited = item.nameOf(center);
        if (inherited != null) {
            fresh = item.withName(fresh, inherited);
        }
        inventory.setResult(fresh);
    }

    /** 升级时把被消耗的那只背包的内容迁到成品上。 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        CraftingInventory inventory = event.getInventory();
        if (inventory == null) {
            return;
        }
        ItemStack result = event.getCurrentItem();
        if (result == null) {
            return;
        }
        PortableType target = item.typeOf(result);
        if (target == null) {
            return;
        }
        // 兜底:没解锁就取消
        if (event.getWhoClicked() instanceof org.bukkit.entity.Player player
                && !manager.unlock().isUnlocked(player, target)) {
            event.setCancelled(true);
            return;
        }
        if (previousOf(target) == null) {
            return;
        }
        String oldId = item.backpackIdOf(matrixCenter(inventory));
        String newId = item.backpackIdOf(result);
        if (oldId != null && newId != null) {
            manager.migrate(oldId, newId);
        }
    }
}
