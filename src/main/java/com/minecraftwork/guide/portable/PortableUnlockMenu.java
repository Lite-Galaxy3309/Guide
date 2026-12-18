package com.minecraftwork.guide.portable;

import com.minecraftwork.guide.GuidePlugin;
import com.minecraftwork.guide.gui.GuideHolder;
import com.minecraftwork.guide.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * 「物品解锁区」界面:列出 Guide 管理的全部配方,点一下花经验等级解锁。
 *
 * <p>还没解锁的配方在合成台上出不来成品,解锁之后才能正常合成。</p>
 */
public final class PortableUnlockMenu {

    private static final int SIZE = 54;
    private static final int[] CONTENT = {10, 11, 12, 13, 14, 15, 16};
    private static final int SLOT_BACK = 45;
    private static final int SLOT_INFO = 49;
    private static final int SLOT_CLOSE = 53;

    private final GuidePlugin plugin;

    public PortableUnlockMenu(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        GuideHolder holder = new GuideHolder();
        Inventory inventory = Bukkit.createInventory(holder, SIZE,
                Text.component(player,
                        plugin.setting("recipe-unlock.title", "&8物品解锁区")));
        holder.attach(inventory);

        ItemStack filler = icon(Material.GRAY_STAINED_GLASS_PANE, "&r", List.of(), player);
        for (int slot = 0; slot < SIZE; slot++) {
            inventory.setItem(slot, filler);
        }

        PortableUnlock unlock = plugin.portable().unlock();
        int cost = unlock.costLevels();

        PortableType[] types = {
                PortableType.CRAFTING, PortableType.TRASH, PortableType.ENDER_CHEST,
                PortableType.BACKPACK_S, PortableType.BACKPACK_M,
                PortableType.BACKPACK_L, PortableType.BACKPACK_XL
        };
        for (int index = 0; index < types.length && index < CONTENT.length; index++) {
            PortableType type = types[index];
            boolean done = unlock.isUnlocked(player, type);

            List<String> lore = new ArrayList<>();
            lore.add(Text.color(player, "&7物品: &f{}",
                    plugin.lang().get(player, type.displayName())));
            if (type.size() > 0) {
                lore.add(Text.color(player, "&7容量: &f{} &7格", type.size()));
            }
            lore.add("");
            if (done) {
                lore.add(Text.color(player, "&a已解锁该配方"));
                lore.add("");
                lore.add(Text.color(player, "&8可以直接合成"));
            } else {
                lore.add(Text.color(player, "&c未解锁 &8· 合成台合不出来"));
                lore.add("");
                lore.add(Text.color(player, "&7解锁花费: &f{} &7级经验", cost));
                lore.add(Text.color(player, "&7你的等级: &f{}", player.getLevel()));
                lore.add("");
                lore.add(player.getLevel() >= cost
                        ? Text.color(player, "&e点击解锁")
                        : Text.color(player, "&c等级不足"));
            }

            ItemStack preview = plugin.portable().item().create(type);
            ItemMeta meta = preview.getItemMeta();
            if (meta != null) {
                meta.setLore(Text.color(player, lore));
                preview.setItemMeta(meta);
            }
            inventory.setItem(CONTENT[index], preview);

            // 已解锁的格子不登记动作:连点 / Shift 连点都不会有任何副作用
            if (!done) {
                holder.action(CONTENT[index], () -> {
                    if (unlock.unlock(player, type)) {
                        open(player);
                    }
                });
            }
        }

        List<String> info = new ArrayList<>();
        info.add(Text.color(player, "&7Guide 管理的配方都要先在这里解锁。"));
        info.add(Text.color(player, "&7每次解锁花费 &f{} &7级经验,永久有效。", cost));
        info.add("");
        info.add(Text.color(player, "&7已解锁: &f{} &7/ &f{}",
                unlock.unlockedCount(player), types.length));
        info.add(Text.color(player, "&8管理员不受此限制"));
        // ===== 盔甲鞘翅配方(付同样的等级解锁)=====
        final String elytraId = "armor-elytra";
        final String elytraName = "盔甲鞘翅";
        final boolean elytraDone = unlock.isUnlocked(player, elytraId);
        List<String> elytraLore = new ArrayList<>();
        elytraLore.add(Text.color(player, "&7物品: &f{}", elytraName));
        elytraLore.add("");
        if (elytraDone) {
            elytraLore.add(Text.color(player, "&a已解锁该配方"));
            elytraLore.add("");
            elytraLore.add(Text.color(player, "&8可以直接合成"));
        } else {
            elytraLore.add(Text.color(player, "&c未解锁 &8· 合成台合不出来"));
            elytraLore.add("");
            elytraLore.add(Text.color(player, "&7解锁花费: &f{} &7级经验", cost));
            elytraLore.add(Text.color(player, "&7你的等级: &f{}", player.getLevel()));
            elytraLore.add("");
            elytraLore.add(player.getLevel() >= cost
                    ? Text.color(player, "&e点击解锁")
                    : Text.color(player, "&c等级不足"));
        }
        ItemStack elytraPreview = plugin.armorElytra().create();
        ItemMeta elytraMeta = elytraPreview.getItemMeta();
        if (elytraMeta != null) {
            elytraMeta.setLore(Text.color(player, elytraLore));
            elytraPreview.setItemMeta(elytraMeta);
        }
        final int elytraSlot = 40;
        inventory.setItem(elytraSlot, elytraPreview);
        if (!elytraDone) {
            holder.action(elytraSlot, () -> {
                if (unlock.unlock(player, elytraId, elytraName)) {
                    open(player);
                }
            });
        }

        // ===== 三个特殊工具配方 ====
        final String[] toolIds = {"explosive-pickaxe", "explosive-bow", "furnace-pickaxe", "explosive-pickaxe-2"};
        final String[] toolNames = {"爆炸镐", "爆炸弓", "熔炉镐", "爆炸镐 II"};
        final int[] toolSlots = {38, 39, 41, 42};
        for (int i = 0; i < toolIds.length; i++) {
            final String toolId = toolIds[i];
            final String toolName = toolNames[i];
            final int toolSlot = toolSlots[i];
            final boolean toolDone = unlock.isUnlocked(player, toolId);
            List<String> toolLore = new ArrayList<>();
            toolLore.add(Text.color(player, "&7物品: &f{}", toolName));
            toolLore.add("");
            if (toolDone) {
                toolLore.add(Text.color(player, "&a已解锁该配方"));
            } else {
                toolLore.add(Text.color(player, "&c未解锁 &8· 合成台合不出来"));
                toolLore.add("");
                toolLore.add(Text.color(player, "&7解锁花费: &f{} &7级经验", cost));
                toolLore.add(Text.color(player, "&7你的等级: &f{}", player.getLevel()));
                toolLore.add("");
                toolLore.add(player.getLevel() >= cost
                        ? Text.color(player, "&e点击解锁")
                        : Text.color(player, "&c等级不足"));
            }
            ItemStack toolPreview = plugin.specialTools().create(toolId);
            ItemMeta toolMeta = toolPreview == null ? null : toolPreview.getItemMeta();
            if (toolMeta != null) {
                toolMeta.setLore(Text.color(player, toolLore));
                toolPreview.setItemMeta(toolMeta);
                inventory.setItem(toolSlot, toolPreview);
            }
            if (!toolDone) {
                holder.action(toolSlot, () -> {
                    if (unlock.unlock(player, toolId, toolName)) {
                        open(player);
                    }
                });
            }
        }

        inventory.setItem(SLOT_INFO, icon(Material.EXPERIENCE_BOTTLE,
                Text.color(player, "&e解锁说明"), info, player));
        holder.action(SLOT_INFO, () -> {
        });

        inventory.setItem(SLOT_BACK, icon(Material.ARROW,
                Text.color(player, "&e返回便民菜单"),
                List.of(Text.color(player, "&7点击返回")), player));
        holder.action(SLOT_BACK, () -> plugin.openMenu(player));

        inventory.setItem(SLOT_CLOSE, icon(Material.BARRIER,
                Text.color(player, "&c关闭菜单"),
                List.of(Text.color(player, "&7点击关闭")), player));
        holder.action(SLOT_CLOSE, player::closeInventory);

        player.openInventory(inventory);
    }

    private ItemStack icon(Material material, String name, List<String> lore, Player to) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Text.color(to, name));
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(Text.color(to, lore));
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
