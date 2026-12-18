package com.minecraftwork.guide.item;

import com.minecraftwork.guide.GuidePlugin;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * 「盔甲鞘翅」的辅助逻辑。
 *
 * <p>新版物品本体就是鞘翅,滑翔与烟花加速都是原版原生行为,<b>不需要</b>这里插手;
 * 这里只保留两件事:</p>
 * <ul>
 *   <li>兼容旧版"胸甲形态"的盔甲鞘翅:那种需要 allowFlight + 双击转滑翔;</li>
 *   <li>玩家退出/换模式时把旧版给的 allowFlight 收回来。</li>
 * </ul>
 */
public final class ArmorElytraListener implements Listener {

    private final GuidePlugin plugin;

    public ArmorElytraListener(GuidePlugin plugin) {
        this.plugin = plugin;
    }

    /** 每 20 tick 调一次:只对旧版胸甲形态维护 allowFlight。 */
    public void tick(Player player) {
        if (player == null) {
            return;
        }
        final ItemStack chest = player.getInventory().getChestplate();
        plugin.armorElytra().normalize(chest);   // 开关改了之后自动校正
        final boolean legacy = plugin.armorElytra().isLegacyChestplate(chest);
        final GameMode mode = player.getGameMode();
        final boolean survivalLike = mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE;
        if (legacy && survivalLike) {
            if (!player.getAllowFlight() && !player.isFlying()) {
                player.setAllowFlight(true);
            }
        } else if (survivalLike && player.getAllowFlight() && !player.isFlying()) {
            player.setAllowFlight(false);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        final Player player = event.getPlayer();
        if (event.isFlying()) {
            return;
        }
        if (!plugin.armorElytra().isLegacyChestplate(player.getInventory().getChestplate())) {
            return;
        }
        final GameMode mode = player.getGameMode();
        if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) {
            return;
        }
        event.setCancelled(true);
        player.setAllowFlight(true);
        player.setGliding(true);
    }

    /** 受击扣耐久(鞘翅本身不吃护甲耐久,这里按原版护甲规则补上)。 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDamage(org.bukkit.event.entity.EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        final Player player = (Player) event.getEntity();
        final ItemStack chest = player.getInventory().getChestplate();
        if (!plugin.armorElytra().isArmorElytra(chest)) {
            return;
        }
        if (!plugin.armorElytra().durabilityEnabled()) {
            plugin.armorElytra().normalize(chest);   // 关掉机制:保持不可破坏
            return;
        }
        // 滑翔落地摔不到(本来也不该扣甲)
        if (event.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.FALL
                && player.isGliding()) {
            return;
        }
        final int unbreaking = chest.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.DURABILITY);
        final java.util.Random random = new java.util.Random();
        if (unbreaking > 0 && random.nextInt(unbreaking + 1) == 0) {
            return;   // 耐久附魔:按 1/(等级+1) 免伤
        }
        if (plugin.armorElytra().damage(chest, 1 + random.nextInt(4))) {
            player.getInventory().setChestplate(null);
            player.getWorld().playSound(player.getLocation(),
                    org.bukkit.Sound.ENTITY_ITEM_BREAK, 1.0F, 1.0F);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        tick(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        final Player player = event.getPlayer();
        if (player.getAllowFlight() && !player.isFlying()
                && player.getGameMode() != GameMode.CREATIVE
                && player.getGameMode() != GameMode.SPECTATOR) {
            player.setAllowFlight(false);
        }
    }
}
