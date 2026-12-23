package com.artifactdeath;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class Delivery {
   private final ArtifactDeathPlugin plugin;
   private final File file;
   private final Map<UUID, List<ItemStack>> pending = new HashMap<>();

   Delivery(ArtifactDeathPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "pending.yml");
      this.load();
   }

   Player resolve(UUID victimId, UUID creditId, Location from) {
      if (creditId != null && !creditId.equals(victimId)) {
         Player c = Bukkit.getPlayer(creditId);
         if (c != null && c.isOnline() && c.getGameMode() != GameMode.SPECTATOR) {
            return c;
         }
      }

      Player best = null;
      double bestD = Double.MAX_VALUE;
      Player anyOther = null;

      for (Player o : Bukkit.getOnlinePlayers()) {
         if (!o.getUniqueId().equals(victimId) && o.getGameMode() != GameMode.SPECTATOR) {
            if (anyOther == null) {
               anyOther = o;
            }

            if (from != null && o.getWorld().equals(from.getWorld())) {
               double d = o.getLocation().distanceSquared(from);
               if (d < bestD) {
                  bestD = d;
                  best = o;
               }
            }
         }
      }

      return best != null ? best : anyOther;
   }

   /**
    * Hands artifacts to a player.
    * @param fromKill true when this is someone else's artifact; a player who already has one can't keep it
    * @param fullHands the killer, if they already held an artifact at the moment of the kill
    */
   void give(Player p, List<ItemStack> items, boolean fromKill, UUID fullHands) {
      Artifacts art = this.plugin.artifacts();
      if (p.isDead()) {
         this.addPending(p.getUniqueId(), items);
         return;
      }

      for (ItemStack original : items) {
         ItemStack s = art.refreshed(original);
         Kind kind = art.isTotem(s) ? Kind.TOTEM : Kind.TRIDENT;
         if (fromKill && (p.getUniqueId().equals(fullHands) || art.holdsAny(p))) {
            if (this.plugin.homes().exists(kind)) {
               this.plugin.homes().store(kind, s);
               this.plugin.hunts().start(kind, p.getName());
               continue;
            }
            Bukkit.broadcast(Component.text("No " + kind.title + " home frame is set, so " + p.getName() + " keeps it.",
                  NamedTextColor.RED), "artifactdeath.admin");
         }

         if (kind == Kind.TRIDENT && this.plugin.cfg().autoChoose && Bukkit.getPluginManager().getPlugin("NeptunesTrident") != null) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "choosetrident " + p.getName());
         }

         Map<Integer, ItemStack> left = p.getInventory().addItem(new ItemStack[]{s});
         if (!left.isEmpty()) {
            // Never drop an artifact on the ground: swap it into the last hotbar slot instead.
            int slot = 8;
            while (slot > 0 && (art.isTotem(p.getInventory().getItem(slot)) || art.isTrident(p.getInventory().getItem(slot)))) {
               slot--;
            }
            ItemStack moved = p.getInventory().getItem(slot);
            p.getInventory().setItem(slot, s);
            if (moved != null) {
               p.getWorld().dropItem(p.getLocation(), moved);
            }
         }

         if (kind == Kind.TOTEM) {
            p.setCooldown(Material.TOTEM_OF_UNDYING, 0);
            p.sendMessage(Component.text("The Totem of Life has chosen you.", NamedTextColor.GREEN));
         } else {
            p.sendMessage(Component.text("Neptune's Trident has returned to your hand.", NamedTextColor.AQUA));
         }
      }
   }

   void addPending(UUID id, List<ItemStack> items) {
      this.pending.computeIfAbsent(id, k -> new ArrayList<>()).addAll(items);
      this.save();
   }

   void deliverPending(Player p) {
      List<ItemStack> list = this.pending.remove(p.getUniqueId());
      if (list != null && !list.isEmpty()) {
         this.save();
         this.give(p, list, false, null);
      }
   }

   /** Catches anything that arrived after its owner had already respawned. */
   void deliverAll() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (!p.isDead() && this.pending.containsKey(p.getUniqueId())) {
            this.deliverPending(p);
         }
      }
   }

   private void load() {
      if (this.file.exists()) {
         YamlConfiguration y = YamlConfiguration.loadConfiguration(this.file);
         ConfigurationSection sec = y.getConfigurationSection("pending");
         if (sec != null) {
            for (String key : sec.getKeys(false)) {
               try {
                  UUID id = UUID.fromString(key);
                  List<ItemStack> items = new ArrayList<>();

                  for (Object o : sec.getList(key, List.of())) {
                     if (o instanceof ItemStack is) {
                        items.add(is);
                     }
                  }

                  if (!items.isEmpty()) {
                     this.pending.put(id, items);
                  }
               } catch (IllegalArgumentException var10) {
               }
            }
         }
      }
   }

   private void save() {
      YamlConfiguration y = new YamlConfiguration();

      for (Entry<UUID, List<ItemStack>> e : this.pending.entrySet()) {
         y.set("pending." + e.getKey(), e.getValue());
      }

      try {
         this.plugin.getDataFolder().mkdirs();
         y.save(this.file);
      } catch (IOException var4) {
         this.plugin.getLogger().severe("Could not save pending.yml: " + var4.getMessage());
      }
   }
}
