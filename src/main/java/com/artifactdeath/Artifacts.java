package com.artifactdeath;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

final class Artifacts {
   private final NamespacedKey totemKey = NamespacedKey.fromString("totemoflife:totem_of_life");
   private final NamespacedKey cooldownKey = NamespacedKey.fromString("totemoflife:cooldown_until");
   private final NamespacedKey tridentKey = NamespacedKey.fromString("neptunestrident:neptunes_trident");

   boolean isTotem(ItemStack item) {
      return this.has(item, this.totemKey);
   }

   boolean isTrident(ItemStack item) {
      return this.has(item, this.tridentKey);
   }

   private boolean has(ItemStack item, NamespacedKey key) {
      if (item != null && !item.getType().isAir() && item.hasItemMeta()) {
         ItemMeta meta = item.getItemMeta();
         return meta != null && meta.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
      } else {
         return false;
      }
   }

   boolean isReadyTotem(ItemStack item) {
      if (!this.isTotem(item)) {
         return false;
      } else {
         Long until = (Long)item.getItemMeta().getPersistentDataContainer().get(this.cooldownKey, PersistentDataType.LONG);
         return until == null || until - System.currentTimeMillis() <= 0L;
      }
   }

   boolean holdsUsableTotem(Player p) {
      PlayerInventory inv = p.getInventory();
      return this.usable(inv.getItemInMainHand()) || this.usable(inv.getItemInOffHand());
   }

   private boolean usable(ItemStack s) {
      if (s == null || s.getType() != Material.TOTEM_OF_UNDYING) {
         return false;
      } else {
         return this.isTotem(s) ? this.isReadyTotem(s) : true;
      }
   }

   boolean hasTotem(Player p) {
      return !this.scan(p, true, false).isEmpty();
   }

   boolean hasTrident(Player p) {
      return !this.scan(p, false, false).isEmpty();
   }

   boolean holds(Player p, Kind k) {
      return k == Kind.TOTEM ? this.hasTotem(p) : this.hasTrident(p);
   }

   boolean holdsAny(Player p) {
      return this.hasTotem(p) || this.hasTrident(p);
   }

   /** A changed owner or a death always resets the totem's cooldown. */
   ItemStack refreshed(ItemStack item) {
      ItemStack copy = item.clone();
      if (this.isTotem(copy)) {
         ItemMeta meta = copy.getItemMeta();
         meta.getPersistentDataContainer().remove(this.cooldownKey);
         copy.setItemMeta(meta);
      }
      return copy;
   }

   List<ItemStack> strip(Player p, boolean totem) {
      return this.scan(p, totem, true);
   }

   private List<ItemStack> scan(Player p, boolean totem, boolean remove) {
      List<ItemStack> found = new ArrayList<>();
      PlayerInventory inv = p.getInventory();
      ItemStack[] contents = inv.getContents();

      for (int i = 0; i < contents.length; i++) {
         if (this.matches(contents[i], totem)) {
            found.add(contents[i].clone());
            if (remove) {
               inv.setItem(i, null);
            }
         }
      }

      ItemStack cursor = p.getItemOnCursor();
      if (this.matches(cursor, totem)) {
         found.add(cursor.clone());
         if (remove) {
            p.setItemOnCursor(null);
         }
      }

      Inventory top = p.getOpenInventory().getTopInventory();
      if (top.getType() == InventoryType.CRAFTING) {
         for (int ix = 0; ix < top.getSize(); ix++) {
            ItemStack s = top.getItem(ix);
            if (this.matches(s, totem)) {
               found.add(s.clone());
               if (remove) {
                  top.setItem(ix, null);
               }
            }
         }
      }

      return found;
   }

   private boolean matches(ItemStack s, boolean totem) {
      return totem ? this.isTotem(s) : this.isTrident(s);
   }
}
