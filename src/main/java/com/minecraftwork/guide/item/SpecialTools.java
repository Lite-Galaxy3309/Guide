package com.minecraftwork.guide.item;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 三个特殊工具:爆炸镐、爆炸弓、熔炉镐。
 *
 * <p>三者都用 PDC 标记识别,合成与解锁走和「盔甲鞘翅」同一套:
 * 没在解锁页面付等级解锁 → 合成台结果格为空(管理员始终放行)。</p>
 */
public final class SpecialTools implements Listener {

    /** 爆炸镐 / 爆炸弓 / 熔炉镐的 id(也是解锁记录里的 key)。 */
    public static final String EXPLOSIVE_PICKAXE = "explosive-pickaxe";
    /** 爆炸镐 II:范围 5x5x5。 */
    public static final String EXPLOSIVE_PICKAXE_2 = "explosive-pickaxe-2";
    public static final String EXPLOSIVE_BOW = "explosive-bow";
    public static final String FURNACE_PICKAXE = "furnace-pickaxe";
    /** 爆炸箭:只有这种箭射出去才会爆炸。 */
    public static final String EXPLOSIVE_ARROW = "explosive-arrow";

    private final GuidePlugin plugin;
    private final Map<String, NamespacedKey> keys = new HashMap<String, NamespacedKey>();
    private final Map<String, NamespacedKey> recipeKeys = new HashMap<String, NamespacedKey>();

    public SpecialTools(GuidePlugin plugin) {
        this.plugin = plugin;
        for (String id : new String[]{EXPLOSIVE_PICKAXE, EXPLOSIVE_PICKAXE_2, EXPLOSIVE_BOW,
                FURNACE_PICKAXE, EXPLOSIVE_ARROW}) {
            this.keys.put(id, new NamespacedKey("guide", id));
            this.recipeKeys.put(id, new NamespacedKey("guide", id + "_craft"));
        }
    }

    /* ------------------------------------------------------------------ 物品 */

    public ItemStack create(String id) {
        switch (id) {
            case EXPLOSIVE_PICKAXE:
                return buildExplosivePickaxe(1);
            case EXPLOSIVE_PICKAXE_2:
                return buildExplosivePickaxe(2);
            case EXPLOSIVE_BOW:
                return build(Material.BOW, id,
                        plugin.setting("settings.tool-explosive-bow-name", "&c爆炸弓"),
                        plugin.setting("settings.tool-explosive-bow-lore-1", "&7箭矢命中处会爆炸"),
                        plugin.setting("settings.tool-explosive-bow-lore-2", "&8小心别炸到自己"));
            case EXPLOSIVE_ARROW:
                return build(Material.ARROW, id,
                        plugin.setting("settings.tool-explosive-arrow-name", "&c爆炸箭"),
                        plugin.setting("settings.tool-explosive-arrow-lore-1", "&7用爆炸弓射出后命中处爆炸"),
                        plugin.setting("settings.tool-explosive-arrow-lore-2", "&8普通箭不会爆炸"));
            case FURNACE_PICKAXE:
                return build(Material.DIAMOND_PICKAXE, id,
                        plugin.setting("settings.tool-furnace-pickaxe-name", "&6熔炉镐"),
                        plugin.setting("settings.tool-furnace-pickaxe-lore-1", "&7挖矿直接掉落熔炼产物"),
                        plugin.setting("settings.tool-furnace-pickaxe-lore-2", "&8铁矿石 → 铁锭"));
            default:
                return null;
        }
    }

    private ItemStack build(Material material, String id, String name, String lore1, String lore2) {
        final ItemStack item = new ItemStack(material);
        final ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(color(name));
            final List<String> lore = new ArrayList<String>();
            lore.add(color(lore1));
            lore.add(color(lore2));
            meta.setLore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(this.keys.get(id), PersistentDataType.BYTE, Byte.valueOf((byte) 1));
            item.setItemMeta(meta);
        }
        return item;
    }

    /** 爆炸镐:等级越高范围越大(1 → 3x3x3,2 → 5x5x5,3 → 7x7x7 ...)。 */
    private ItemStack buildExplosivePickaxe(int tier) {
        final int size = 1 + tier * 2;   // tier1=3, tier2=5, tier3=7
        final String suffix = tier <= 1 ? "" : " " + roman(tier);
        final String name = plugin.setting("settings.tool-explosive-pickaxe-name", "&c爆炸镐") + suffix;
        final ItemStack item = build(Material.DIAMOND_PICKAXE, tier <= 1 ? EXPLOSIVE_PICKAXE : EXPLOSIVE_PICKAXE_2,
                name,
                plugin.setting("settings.tool-explosive-pickaxe-lore-1", "&7挖掘时引发爆炸"),
                "&8范围: " + size + "x" + size + "x" + size);
        final ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(this.tierKey(), PersistentDataType.INTEGER, Integer.valueOf(tier));
            item.setItemMeta(meta);
        }
        return item;
    }

    private NamespacedKey tierKey() {
        return new NamespacedKey("guide", "explosive_pickaxe_tier");
    }

    private static String roman(int value) {
        switch (value) {
            case 2: return "II";
            case 3: return "III";
            case 4: return "IV";
            case 5: return "V";
            default: return String.valueOf(value);
        }
    }

    /** 爆炸镐等级(1 = 3x3x3)。 */
    public int tier(ItemStack item) {
        if (item == null) {
            return 0;
        }
        final ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return 0;
        }
        final Integer value = meta.getPersistentDataContainer().get(this.tierKey(), PersistentDataType.INTEGER);
        return value == null ? 1 : value.intValue();
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    public boolean is(ItemStack item, String id) {
        if (item == null) {
            return false;
        }
        final ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer()
                .has(this.keys.get(id), PersistentDataType.BYTE);
    }

    private String heldId(Player player) {
        final ItemStack hand = player.getInventory().getItemInMainHand();
        for (String id : this.keys.keySet()) {
            if (is(hand, id)) {
                return id;
            }
        }
        return null;
    }

    /* ------------------------------------------------------------------ 合成 */

    public void registerRecipes() {
        // 爆炸镐:上排 回响/下界合金锭/回响,中排 TNT/下界合金镐/TNT,下排 紫水晶/下界合金锭/紫水晶
        recipeWithChoice(EXPLOSIVE_PICKAXE, new String[]{"ENE", "TPT", "ANA"},
                new char[]{'E', 'N', 'T', 'P', 'A'},
                new org.bukkit.inventory.RecipeChoice[]{
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.ECHO_SHARD),
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.NETHERITE_INGOT),
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.TNT),
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.NETHERITE_PICKAXE),
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.AMETHYST_SHARD)});

        // 爆炸镐 II:中间爆炸镐,上下左右 TNT,四角下界合金锭
        try {
            final ItemStack tier2 = buildExplosivePickaxe(2);
            final NamespacedKey key = this.recipeKeys.get(EXPLOSIVE_PICKAXE_2);
            plugin.getServer().removeRecipe(key);
            final ShapedRecipe upgrade = new ShapedRecipe(key, tier2);
            upgrade.shape("NTN", "TPT", "NTN");
            upgrade.setIngredient('N', Material.NETHERITE_INGOT);
            upgrade.setIngredient('T', Material.TNT);
            upgrade.setIngredient('P', new org.bukkit.inventory.RecipeChoice.ExactChoice(
                    buildExplosivePickaxe(1)));
            plugin.getServer().addRecipe(upgrade);
        } catch (Throwable t) {
            plugin.getLogger().warning("注册爆炸镐升级配方失败:" + t.getMessage());
        }

        // 爆炸弓:四角 TNT,上下下界合金锭,左右回响碎片,中间弓
        recipeWithChoice(EXPLOSIVE_BOW, new String[]{"TNT", "EBE", "TNT"},
                new char[]{'T', 'N', 'E', 'B'},
                new org.bukkit.inventory.RecipeChoice[]{
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.TNT),
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.NETHERITE_INGOT),
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.ECHO_SHARD),
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.BOW)});

        // 熔炉镐:中排 钻石/下界合金镐/钻石,上中 熔炉,下中 岩浆桶,四角下界合金锭
        recipeWithChoice(FURNACE_PICKAXE, new String[]{"NFN", "DPD", "NLN"},
                new char[]{'N', 'F', 'D', 'P', 'L'},
                new org.bukkit.inventory.RecipeChoice[]{
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.NETHERITE_INGOT),
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.FURNACE),
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.DIAMOND),
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.NETHERITE_PICKAXE),
                        new org.bukkit.inventory.RecipeChoice.MaterialChoice(Material.LAVA_BUCKET)});

        // 爆炸弓的"子弹":1 箭 + 4 TNT + 2 铁锭 + 2 火药 → 16 支箭
        try {
            final NamespacedKey arrowKey = new NamespacedKey("guide", "explosive_arrow_craft");
            plugin.getServer().removeRecipe(arrowKey);
            final ItemStack ammo = create(EXPLOSIVE_ARROW);
            ammo.setAmount(16);
            final ShapedRecipe arrows = new ShapedRecipe(arrowKey, ammo);
            arrows.shape("TIT", "GAG", "TIT");
            arrows.setIngredient('T', Material.TNT);
            arrows.setIngredient('I', Material.IRON_INGOT);
            arrows.setIngredient('G', Material.GUNPOWDER);
            arrows.setIngredient('A', Material.ARROW);
            plugin.getServer().addRecipe(arrows);
        } catch (Throwable t) {
            plugin.getLogger().warning("注册爆炸箭合成失败:" + t.getMessage());
        }
    }

    /** 用 RecipeChoice 注册一个有序配方。 */
    private void recipeWithChoice(String id, String[] shape, char[] chars,
                                  org.bukkit.inventory.RecipeChoice[] choices) {
        try {
            final ItemStack result = create(id);
            if (result == null) {
                return;
            }
            final NamespacedKey key = this.recipeKeys.get(id);
            plugin.getServer().removeRecipe(key);
            final ShapedRecipe recipe = new ShapedRecipe(key, result);
            recipe.shape(shape);
            for (int i = 0; i < chars.length; i++) {
                recipe.setIngredient(chars[i], choices[i]);
            }
            plugin.getServer().addRecipe(recipe);
        } catch (Throwable t) {
            plugin.getLogger().warning("注册 " + id + " 合成失败:" + t.getMessage());
        }
    }

    /**
     * 爆炸镐升级配方:上一级爆炸镐 + 8 个 TNT 围一圈 → 下一级。
     * 每一级都要单独解锁(解锁 id 就是这一级的 id)。
     */
    private void registerUpgradeRecipe(String id, int tier) {
        try {
            final ItemStack result = buildExplosivePickaxe(tier);
            final NamespacedKey key = this.recipeKeys.get(id);
            plugin.getServer().removeRecipe(key);
            final ShapedRecipe recipe = new ShapedRecipe(key, result);
            recipe.shape("TTT", "TPT", "TTT");
            recipe.setIngredient('T', Material.TNT);
            recipe.setIngredient('P', new org.bukkit.inventory.RecipeChoice.ExactChoice(
                    buildExplosivePickaxe(tier - 1)));
            plugin.getServer().addRecipe(recipe);
        } catch (Throwable t) {
            plugin.getLogger().warning("注册 " + id + " 升级配方失败:" + t.getMessage());
        }
    }

    private void recipe(String id, String[] shape, char[] chars, Material[] materials) {
        try {
            final ItemStack result = create(id);
            if (result == null) {
                return;
            }
            final NamespacedKey key = this.recipeKeys.get(id);
            plugin.getServer().removeRecipe(key);
            final ShapedRecipe recipe = new ShapedRecipe(key, result);
            recipe.shape(shape);
            for (int i = 0; i < chars.length; i++) {
                recipe.setIngredient(chars[i], materials[i]);
            }
            plugin.getServer().addRecipe(recipe);
        } catch (Throwable t) {
            plugin.getLogger().warning("注册 " + id + " 合成失败:" + t.getMessage());
        }
    }

    /** 没解锁 → 结果格清空(和盔甲鞘翅同一套解锁记录)。 */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        final CraftingInventory inventory = event.getInventory();
        final ItemStack result = inventory.getResult();
        if (result == null) {
            return;
        }
        String id = null;
        for (String candidate : this.keys.keySet()) {
            if (is(result, candidate)) {
                id = candidate;
                break;
            }
        }
        if (id == null) {
            return;
        }
        if (EXPLOSIVE_ARROW.equals(id)) {
            return;   // 子弹不做解锁门槛
        }
        if (!(event.getView().getPlayer() instanceof Player)) {
            return;
        }
        final Player player = (Player) event.getView().getPlayer();
        if (plugin.portable().unlock().isUnlocked(player, id)) {
            player.discoverRecipe(this.recipeKeys.get(id));
            return;
        }
        inventory.setResult(null);
        player.sendMessage(ChatColor.RED + "你还没有解锁这个配方的解锁。");
    }

    /* ------------------------------------------------------------------ 行为 */

    /** 附魔台:爆炸弓不能出无限,爆炸镐不能出时运。 */
    @EventHandler(priority = EventPriority.HIGH)
    public void onEnchant(org.bukkit.event.enchantment.EnchantItemEvent event) {
        final ItemStack item = event.getItem();
        if (is(item, EXPLOSIVE_BOW)) {
            event.getEnchantsToAdd().remove(Enchantment.ARROW_INFINITE);
        }
        if (is(item, EXPLOSIVE_PICKAXE) || is(item, EXPLOSIVE_PICKAXE_2)) {
            event.getEnchantsToAdd().remove(Enchantment.LOOT_BONUS_BLOCKS);
        }
    }

    /** 铁砧:合并附魔书时同样挡掉(爆炸弓 -无限 / 爆炸镐 -时运)。 */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(org.bukkit.event.inventory.PrepareAnvilEvent event) {
        final ItemStack result = event.getResult();
        if (result == null) {
            return;
        }
        if (!is(result, EXPLOSIVE_BOW)
                && !is(result, EXPLOSIVE_PICKAXE) && !is(result, EXPLOSIVE_PICKAXE_2)) {
            return;
        }
        final ItemMeta meta = result.getItemMeta();
        if (meta == null) {
            return;
        }
        boolean changed = false;
        if (is(result, EXPLOSIVE_BOW) && meta.hasEnchant(Enchantment.ARROW_INFINITE)) {
            meta.removeEnchant(Enchantment.ARROW_INFINITE);
            changed = true;
        }
        if ((is(result, EXPLOSIVE_PICKAXE) || is(result, EXPLOSIVE_PICKAXE_2))
                && meta.hasEnchant(Enchantment.LOOT_BONUS_BLOCKS)) {
            meta.removeEnchant(Enchantment.LOOT_BONUS_BLOCKS);
            changed = true;
        }
        if (changed) {
            result.setItemMeta(meta);
            event.setResult(result);
        }
    }

    /* ------------------------------------------------------------------ 旧名字迁移 */

    /** 进服时把旧名字里的「稿」改成「镐」(只改本插件的自定义物品)。 */
    @EventHandler
    public void onJoinMigrate(org.bukkit.event.player.PlayerJoinEvent event) {
        final org.bukkit.entity.Player player = event.getPlayer();
        final ItemStack[] contents = player.getInventory().getContents();
        boolean changed = false;
        for (int i = 0; i < contents.length; i++) {
            if (migrateOldNames(contents[i])) {
                player.getInventory().setItem(i, contents[i]);
                changed = true;
            }
        }
        if (changed) {
            player.updateInventory();
        }
    }

    /** 把一件物品的名字/lore 里的「稿」换成「镐」;不是本插件的物品返回 false。 */
    public boolean migrateOldNames(ItemStack item) {
        if (item == null) {
            return false;
        }
        boolean ours = false;
        for (String id : this.keys.keySet()) {
            if (is(item, id)) {
                ours = true;
                break;
            }
        }
        if (!ours && !plugin.armorElytra().isArmorElytra(item)) {
            return false;
        }
        final ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        boolean changed = false;
        if (meta.hasDisplayName() && meta.getDisplayName().contains("稿")) {
            meta.setDisplayName(meta.getDisplayName().replace("稿", "镐"));
            changed = true;
        }
        if (meta.hasLore() && meta.getLore() != null) {
            final java.util.List<String> lore = new java.util.ArrayList<String>();
            for (String line : meta.getLore()) {
                lore.add(line == null ? null : line.replace("稿", "镐"));
            }
            if (!lore.equals(meta.getLore())) {
                meta.setLore(lore);
                changed = true;
            }
        }
        if (changed) {
            item.setItemMeta(meta);
        }
        return changed;
    }

    /** 爆炸镐:挖方块时炸一圈(不破坏地形本体,只震掉附近可挖方块)。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        final Player player = event.getPlayer();
        final String id = heldId(player);
        if (id == null) {
            return;
        }
        final Block block = event.getBlock();
        if (EXPLOSIVE_PICKAXE.equals(id)) {
            // 范围由等级决定:1 级 = 3x3x3(半径 1),2 级 = 5x5x5(半径 2) ...
            final int radius = Math.max(1, tier(player.getInventory().getItemInMainHand()));
            final Location center = block.getLocation().add(0.5D, 0.5D, 0.5D);
            block.getWorld().createExplosion(center,
                    (float) plugin.getConfig().getDouble("settings.tool-explosive-pickaxe-power", 1.5D),
                    false, false);
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        final Block target = block.getRelative(dx, dy, dz);
                        if (target.getType() == Material.AIR || target.getType() == Material.BEDROCK
                                || target.getType() == Material.LAVA || target.getType() == Material.WATER) {
                            continue;
                        }
                        // 用当前工具 break,精准采集/时运等附魔会正常生效
                        target.breakNaturally(player.getInventory().getItemInMainHand());
                    }
                }
            }
        } else if (FURNACE_PICKAXE.equals(id)) {
            // 精准采集优先:原版行为是掉原矿块,不做熔炼
            if (player.getInventory().getItemInMainHand()
                    .getEnchantmentLevel(Enchantment.SILK_TOUCH) > 0) {
                return;
            }
            final ItemStack smelted = smelt(block.getType());
            if (smelted == null) {
                return;
            }
            event.setDropItems(false);
            event.setExpToDrop(0);
            // 时运:按原版矿石加成翻倍掉落(1 级 1~2,2 级 1~3,3 级 1~4)
            final int fortune = player.getInventory().getItemInMainHand()
                    .getEnchantmentLevel(Enchantment.LOOT_BONUS_BLOCKS);
            smelted.setAmount(smelted.getAmount() * fortuneMultiplier(fortune));
            final Location dropAt = block.getLocation().add(0.5D, 0.5D, 0.5D);
            final ItemStack drop = smelted;
            plugin.getServer().getScheduler().runTask(plugin, new Runnable() {
                @Override
                public void run() {
                    dropAt.getWorld().dropItemNaturally(dropAt, drop);
                }
            });
        }
    }

    /** 原版时运倍率:0 级恒为 1;n 级为 1 ~ (n+1) 之间的随机数。 */
    private static int fortuneMultiplier(int level) {
        if (level <= 0) {
            return 1;
        }
        return 1 + java.util.concurrent.ThreadLocalRandom.current().nextInt(level + 1);
    }

    /** 熔炉镐只对"矿石"起作用(铁/金/铜及其深板岩变种)。 */
    private ItemStack smelt(Material material) {
        switch (material) {
            case IRON_ORE:
            case DEEPSLATE_IRON_ORE:
                return new ItemStack(Material.IRON_INGOT);
            case GOLD_ORE:
            case DEEPSLATE_GOLD_ORE:
                return new ItemStack(Material.GOLD_INGOT);
            case COPPER_ORE:
            case DEEPSLATE_COPPER_ORE:
                return new ItemStack(Material.COPPER_INGOT);
            default:
                return null;
        }
    }

    /**
     * 爆炸:只有<b>爆炸箭</b>命中才炸。
     *
     * <p>检测的是"射出去的那支箭"本身({@code Arrow#getItemStack()}),不是弓也不是背包:
     * 所以背包里只有普通箭时,用爆炸弓射出去<b>不会</b>产生爆炸。</p>
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof org.bukkit.entity.Arrow)) {
            return;
        }
        final org.bukkit.entity.Arrow arrow = (org.bukkit.entity.Arrow) event.getEntity();
        final ItemStack ammo = arrow.getItemStack();
        if (!is(ammo, EXPLOSIVE_ARROW)) {
            return;   // 普通箭:不炸
        }
        final Location location = arrow.getLocation();
        // 力量附魔 → 爆炸威力加成(每级 +0.25),和"附魔要生效"保持一致
        int power = 0;
        if (arrow.getShooter() instanceof Player) {
            power = ((Player) arrow.getShooter()).getInventory().getItemInMainHand()
                    .getEnchantmentLevel(Enchantment.ARROW_DAMAGE);
        }
        final double base = plugin.getConfig().getDouble("settings.tool-explosive-bow-power", 2.0D);
        location.getWorld().createExplosion(location,
                (float) (base + 0.25D * power),
                false, plugin.getConfig().getBoolean("settings.tool-explosive-bow-break-blocks", false));
    }
}
