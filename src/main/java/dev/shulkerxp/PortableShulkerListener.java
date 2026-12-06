package dev.shulkerxp;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

import java.util.Map;

public final class PortableShulkerListener implements Listener {

    /** Маркер нашего инвентаря + слот, в котором лежит открытый шалкер. */
    private static final class ShulkerHolder implements InventoryHolder {
        final int slot;
        Inventory inventory;

        ShulkerHolder(int slot) {
            this.slot = slot;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private static boolean isShulker(ItemStack item) {
        return item != null && Tag.SHULKER_BOXES.isTagged(item.getType());
    }

    private static ShulkerHolder holderOf(Player p) {
        Inventory top = p.getOpenInventory().getTopInventory();
        return top.getHolder() instanceof ShulkerHolder h ? h : null;
    }

    // ---------- Открытие ----------

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;

        Action action = e.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        Player p = e.getPlayer();
        ItemStack item = e.getItem();
        if (!isShulker(item)) return;
        if (!p.hasPermission("shulkerxp.use")) return;

        // Shift + ПКМ по блоку = обычная установка шалкера
        if (action == Action.RIGHT_CLICK_BLOCK && p.isSneaking()) return;

        e.setCancelled(true);
        if (holderOf(p) != null) return;

        open(p, item, p.getInventory().getHeldItemSlot());
    }

    private void open(Player p, ItemStack item, int slot) {
        if (!(item.getItemMeta() instanceof BlockStateMeta meta)) return;
        if (!(meta.getBlockState() instanceof ShulkerBox box)) return;

        Component title = meta.hasDisplayName()
                ? meta.displayName()
                : Component.translatable(item.getType().translationKey());

        ShulkerHolder holder = new ShulkerHolder(slot);
        Inventory inv = Bukkit.createInventory(holder, InventoryType.SHULKER_BOX, title);
        holder.inventory = inv;
        inv.setContents(box.getInventory().getContents());

        p.openInventory(inv);
        p.playSound(p.getLocation(), Sound.BLOCK_SHULKER_BOX_OPEN, 1f, 1f);
    }

    // ---------- Сохранение при закрытии ----------

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof ShulkerHolder h)) return;
        if (!(e.getPlayer() instanceof Player p)) return;

        Inventory inv = e.getInventory();
        ItemStack item = p.getInventory().getItem(h.slot);

        if (isShulker(item) && item.getItemMeta() instanceof BlockStateMeta meta
                && meta.getBlockState() instanceof ShulkerBox box) {
            box.getInventory().setContents(inv.getContents());
            meta.setBlockState(box);
            item.setItemMeta(meta);
            p.getInventory().setItem(h.slot, item);
        } else {
            // Шалкера в слоте уже нет — возвращаем содержимое игроку, чтобы ничего не пропало
            for (ItemStack content : inv.getContents()) {
                if (content == null) continue;
                Map<Integer, ItemStack> left = p.getInventory().addItem(content);
                left.values().forEach(i -> p.getWorld().dropItemNaturally(p.getLocation(), i));
            }
        }
        p.playSound(p.getLocation(), Sound.BLOCK_SHULKER_BOX_CLOSE, 1f, 1f);
    }

    // ---------- Защита от дюпов и вложенных шалкеров ----------

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof ShulkerHolder h)) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;

        Inventory clicked = e.getClickedInventory();
        if (clicked == null) return;
        boolean clickedTop = clicked.getType() != InventoryType.PLAYER;

        // Нельзя трогать сам открытый шалкер
        if (!clickedTop && e.getSlot() == h.slot) {
            e.setCancelled(true);
            return;
        }
        if (e.getClick() == ClickType.NUMBER_KEY && e.getHotbarButton() == h.slot) {
            e.setCancelled(true);
            return;
        }

        // Нельзя класть шалкер в шалкер
        if (clickedTop) {
            if (isShulker(e.getCursor())) {
                e.setCancelled(true);
                return;
            }
            if (e.getClick() == ClickType.NUMBER_KEY && e.getHotbarButton() >= 0
                    && isShulker(p.getInventory().getItem(e.getHotbarButton()))) {
                e.setCancelled(true);
                return;
            }
            if (e.getClick() == ClickType.SWAP_OFFHAND
                    && isShulker(p.getInventory().getItemInOffHand())) {
                e.setCancelled(true);
            }
        } else if (e.isShiftClick() && isShulker(e.getCurrentItem())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof ShulkerHolder)) return;
        if (!isShulker(e.getOldCursor())) return;

        int topSize = e.getView().getTopInventory().getSize();
        for (int raw : e.getRawSlots()) {
            if (raw < topSize) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrop(PlayerDropItemEvent e) {
        if (holderOf(e.getPlayer()) != null && isShulker(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
        }
    }
}
