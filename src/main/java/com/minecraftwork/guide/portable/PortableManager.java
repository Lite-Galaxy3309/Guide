package com.minecraftwork.guide.portable;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.util.Text;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 便携道具的总控:右键打开、背包持久化、垃圾桶销毁。
 *
 * <p>行为:</p>
 * <ul>
 *   <li><b>便携工作台</b> —— {@code player.openWorkbench(...)},就是原版工作台逻辑</li>
 *   <li><b>垃圾桶</b> —— 27 格箱子 UI,关闭时清空并播放销毁音效</li>
 *   <li><b>背包</b> —— 18 / 27 / 36 / 54 格箱子 UI,内容按背包实例 UUID 存进 backpacks.yml</li>
 * </ul>
 */
public final class PortableManager implements Listener {

    private final GuidePlugin plugin;
    private final PortableItem item;
    private final File file;

    /** 背包实例 id -> (槽位 -> 物品)。 */
    private final Map<String, Map<Integer, ItemStack>> backpacks = new HashMap<>();

    /** 正在被打开的背包实例 id,防止两个界面同时操作同一份数据。 */
    private final java.util.Set<String> openIds = new java.util.HashSet<>();

    private PortableRecipe recipe;

    /** 配方解锁状态。 */
    private final PortableUnlock unlock;

    /** 等待玩家在聊天栏输入背包名字。 */
    private final Map<java.util.UUID, Pending> pending = new HashMap<>();

    /** 一次待命名:记住是哪个背包类型、在哪只手上。 */
    private record Pending(PortableType type, EquipmentSlot slot, long since) {
    }

    public PortableManager(GuidePlugin plugin) {
        this.plugin = plugin;
        this.item = new PortableItem(plugin);
        this.file = new File(plugin.getDataFolder(), "backpacks.yml");
        this.unlock = new PortableUnlock(plugin);
    }

    public PortableItem item() {
        return item;
    }

    /** 配方解锁状态。 */
    public PortableUnlock unlock() {
        return unlock;
    }

    /** 注册合成配方(垃圾桶 / 便携工作台 / 便携末影箱)。 */
    public void registerRecipes() {
        this.recipe = new PortableRecipe(plugin, item, this);
        Bukkit.getPluginManager().registerEvents(recipe, plugin);
        recipe.register();
    }

    public void unregisterRecipes() {
        if (recipe != null) {
            recipe.unregister();
        }
    }

    /* ------------------------------------------------------------------ 持久化 */

    public void load() {
        backpacks.clear();
        unlock.load();
        File folder = plugin.getDataFolder();
        if (!folder.exists() && !folder.mkdirs()) {
            plugin.getLogger().warning("无法创建数据目录,背包内容不会保存。");
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("backpacks");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection inner = root.getConfigurationSection(id);
            if (inner == null) {
                continue;
            }
            Map<Integer, ItemStack> slots = new HashMap<>();
            for (String slotKey : inner.getKeys(false)) {
                try {
                    int slot = Integer.parseInt(slotKey);
                    ItemStack stack = inner.getItemStack(slotKey);
                    if (stack != null) {
                        slots.put(slot, stack);
                    }
                } catch (NumberFormatException ignored) {
                    // 非槽位键,跳过
                }
            }
            backpacks.put(id, slots);
        }
        plugin.getLogger().info("便携背包已载入:" + backpacks.size() + " 个有内容的背包。");
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, Map<Integer, ItemStack>> entry : backpacks.entrySet()) {
            for (Map.Entry<Integer, ItemStack> slot : entry.getValue().entrySet()) {
                yaml.set("backpacks." + entry.getKey() + "." + slot.getKey(), slot.getValue());
            }
        }
        try {
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("保存 backpacks.yml 失败: " + exception);
        }
    }

    /* ------------------------------------------------------------------ 打开 */

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!plugin.getConfig().getBoolean("portable.enabled", true)) {
            return;
        }
        Player player = event.getPlayer();

        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();

        PortableType type = item.typeOf(main);
        ItemStack used = main;
        EquipmentSlot hand = EquipmentSlot.HAND;
        if (type == null) {
            type = item.typeOf(off);
            used = off;
            hand = EquipmentSlot.OFF_HAND;
        }
        if (type == null) {
            return;
        }
        // 主副手都有便携道具时只认主手,避免一次右键开两个界面
        if (hand == EquipmentSlot.OFF_HAND && item.typeOf(main) != null) {
            return;
        }
        EquipmentSlot fired = event.getHand();
        if (fired != null && fired != hand) {
            return;
        }

        event.setCancelled(true);

        if (!player.hasPermission("guide.portable")) {
            plugin.messages().noPermission(player);
            return;
        }
        open(player, type, used, hand);
    }

    private void open(Player player, PortableType type, ItemStack stack, EquipmentSlot slot) {
        if (type == PortableType.CRAFTING) {
            player.openWorkbench(player.getLocation(), true);
            play(player, "open");
            return;
        }

        if (type == PortableType.ENDER_CHEST) {
            // 直接打开玩家自己的末影箱:和原版末影箱共用同一份数据
            player.openInventory(player.getEnderChest());
            play(player, "open");
            return;
        }

        String backpackId;
        String customName = null;
        if (type.isBackpack()) {
            String oldId = item.backpackIdOf(stack);
            if (oldId == null) {
                // 物品是旧版本发的、没写实例 id:拒绝打开,免得和别的背包串内容
                plugin.messages().sendRaw(player, plugin.messages().prefix()
                        + Text.color(player,
                        "&c这个背包缺少标识,无法使用,请找管理员换一个新的。"));
                return;
            }

            // 第一次打开必须先命名,避免多个外观相同的背包分不清
            customName = item.nameOf(stack);
            if (customName == null
                    && plugin.getConfig().getBoolean("portable.backpack-name-required", true)) {
                pending.put(player.getUniqueId(), new Pending(type, slot, System.currentTimeMillis()));
                plugin.messages().sendRaw(player, plugin.messages().prefix()
                        + Text.color(player,
                        "&e第一次打开这个背包,请先在聊天栏输入它的名字。"));
                plugin.messages().sendRaw(player, plugin.messages().prefix()
                        + Text.color(player,
                        "&7直接打字发送即可;输入 &f取消 &7可放弃命名。"));
                return;
            }

            if (openIds.contains(oldId)) {
                plugin.messages().sendRaw(player, plugin.messages().prefix()
                        + Text.color(player, "&c这个背包正在被打开,请稍后再试。"));
                return;
            }

            // 换新 id 并迁移内容:复制品持旧 id,读不到任何东西
            backpackId = java.util.UUID.randomUUID().toString();
            Map<Integer, ItemStack> carried = backpacks.remove(oldId);
            if (carried != null) {
                backpacks.put(backpackId, carried);
            }
            ItemStack rebound = item.withNewId(stack, backpackId);
            if (slot == EquipmentSlot.OFF_HAND) {
                player.getInventory().setItemInOffHand(rebound);
            } else {
                player.getInventory().setItemInMainHand(rebound);
            }
            openIds.add(backpackId);
        } else {
            backpackId = null;
        }

        PortableType.Holder holder = new PortableType.Holder(type, backpackId);
        Inventory inventory = Bukkit.createInventory(holder, type.size(),
                Text.component(player, item.titleOf(type, customName)));
        holder.attach(inventory);

        if (type.isBackpack()) {
            inventory.setContents(contentsOf(backpackId, type.size()));
        }

        player.openInventory(inventory);
        play(player, "open");
    }

    /* ------------------------------------------------------------------ 交互保护 */

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof PortableType.Holder)) {
            return;
        }
        // 不允许把便携道具塞进便携容器里(避免背包套背包、垃圾桶吃掉背包)
        if (item.typeOf(event.getCursor()) != null) {
            event.setCancelled(true);
            return;
        }
        if (event.isShiftClick() && item.typeOf(event.getCurrentItem()) != null) {
            event.setCancelled(true);
        }
    }

    /* ------------------------------------------------------------------ 关闭 */

    /* ------------------------------------------------------------------ 聊天栏命名 */

    /** 截获聊天栏输入,给待命名的背包取名。 */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Pending waiting = pending.get(player.getUniqueId());
        if (waiting == null) {
            return;
        }
        event.setCancelled(true);
        pending.remove(player.getUniqueId());

        // 超时就不认了(60 秒)
        if (System.currentTimeMillis() - waiting.since() > 60_000L) {
            Bukkit.getScheduler().runTask(plugin, () -> plugin.messages().sendRaw(player,
                    plugin.messages().prefix()
                            + Text.color(player, "&7命名已超时,请重新右键背包。")));
            return;
        }

        String input = PlainTextComponentSerializer.plainText().serialize(event.message());
        if (input == null || input.isBlank()
                || input.equalsIgnoreCase("取消")
                || input.equalsIgnoreCase("cancel")
                || input.equalsIgnoreCase("q")) {
            Bukkit.getScheduler().runTask(plugin, () -> plugin.messages().sendRaw(player,
                    plugin.messages().prefix() + Text.color(player, "&7已取消命名。")));
            return;
        }

        String name = item.sanitize(input);
        if (name.isEmpty()) {
            Bukkit.getScheduler().runTask(plugin, () -> plugin.messages().sendRaw(player,
                    plugin.messages().prefix()
                            + Text.color(player, "&c名字不能为空,请重新右键背包。")));
            return;
        }

        // 改物品与开界面都必须在主线程
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            ItemStack held = waiting.slot() == EquipmentSlot.OFF_HAND
                    ? player.getInventory().getItemInOffHand()
                    : player.getInventory().getItemInMainHand();
            if (item.typeOf(held) != waiting.type()) {
                plugin.messages().sendRaw(player, plugin.messages().prefix()
                        + Text.color(player, "&c你手里的背包已经换了,命名取消。"));
                return;
            }
            ItemStack named = item.withName(held, name);
            if (waiting.slot() == EquipmentSlot.OFF_HAND) {
                player.getInventory().setItemInOffHand(named);
            } else {
                player.getInventory().setItemInMainHand(named);
            }
            plugin.messages().sendRaw(player, plugin.messages().prefix()
                    + Text.color(player, "&a已命名为 &f{}&a。", name));
            open(player, waiting.type(), named, waiting.slot());
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof PortableType.Holder holder)) {
            return;
        }
        if (holder.type().isBackpack()) {
            store(holder.backpackId(), event.getInventory().getContents());
            save();
            if (holder.backpackId() != null) {
                openIds.remove(holder.backpackId());
            }
            return;
        }
        if (holder.type() == PortableType.TRASH) {
            // 不保存 = 销毁
            boolean hadItems = false;
            for (ItemStack stack : event.getInventory().getContents()) {
                if (stack != null && stack.getType() != Material.AIR) {
                    hadItems = true;
                    break;
                }
            }
            event.getInventory().clear();
            if (hadItems) {
                play(event.getPlayer() instanceof Player player ? player : null, "trash-destroy");
            }
        }
    }

    /* ------------------------------------------------------------------ 存取 */

    private ItemStack[] contentsOf(String id, int size) {
        ItemStack[] array = new ItemStack[size];
        Map<Integer, ItemStack> slots = backpacks.get(id);
        if (slots == null) {
            return array;
        }
        for (Map.Entry<Integer, ItemStack> entry : slots.entrySet()) {
            int slot = entry.getKey();
            if (slot >= 0 && slot < size) {
                array[slot] = entry.getValue();
            }
        }
        return array;
    }

    private void store(String id, ItemStack[] contents) {
        if (id == null) {
            return;
        }
        Map<Integer, ItemStack> slots = new HashMap<>();
        for (int index = 0; index < contents.length; index++) {
            ItemStack stack = contents[index];
            if (stack != null && stack.getType() != Material.AIR) {
                slots.put(index, stack);
            }
        }
        if (slots.isEmpty()) {
            backpacks.remove(id);
        } else {
            backpacks.put(id, slots);
        }
    }

    /** 丢掉某个背包实例的内容(给管理员清理用)。 */
    public boolean clear(String backpackId) {
        return backpacks.remove(backpackId) != null;
    }

    /** 把 from 的存储迁到 to(背包升级时用),原 id 随即删除。 */
    public void migrate(String from, String to) {
        if (from == null || to == null || from.equals(to)) {
            return;
        }
        Map<Integer, ItemStack> carried = backpacks.remove(from);
        if (carried == null || carried.isEmpty()) {
            return;
        }
        backpacks.merge(to, carried, (existing, extra) -> {
            extra.forEach(existing::putIfAbsent);
            return existing;
        });
        save();
    }

    /* ------------------------------------------------------------------ 音效 */

    private void play(Player player, String key) {
        if (player == null || !plugin.getConfig().getBoolean("portable.sounds.enabled", true)) {
            return;
        }
        String name = plugin.getConfig().getString("portable.sounds." + key);
        if (name == null || name.isBlank()) {
            return;
        }
        try {
            Sound sound = Sound.valueOf(name.trim().toUpperCase(Locale.ROOT));
            player.playSound(player.getLocation(), sound, 1.0F, 1.0F);
        } catch (Throwable ignored) {
            // 配错音效名就当没配
        }
    }
}
