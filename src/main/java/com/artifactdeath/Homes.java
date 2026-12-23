package com.artifactdeath;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.event.world.EntitiesLoadEvent;

/**
 * The home item frames. The stored item lives in homes.yml (that copy is the real one); the frame
 * only shows it, so a removed or unloaded frame can never lose an artifact.
 */
final class Homes implements Listener {
   private static final class Home {
      Store.Spot spot;
      BlockFace face;
      UUID frame;
      final List<ItemStack> items = new ArrayList<>();
   }

   private final ArtifactDeathPlugin plugin;
   private final NamespacedKey itemKey;
   private final NamespacedKey frameKey;
   private final Map<Kind, Home> homes = new EnumMap<>(Kind.class);
   private final Map<UUID, Long> lastUse = new HashMap<>();

   Homes(ArtifactDeathPlugin plugin) {
      this.plugin = plugin;
      this.itemKey = new NamespacedKey(plugin, "frame_item");
      this.frameKey = new NamespacedKey(plugin, "home_frame");
      this.load();
   }

   ItemStack frameItem(Kind k) {
      ItemStack s = new ItemStack(Material.ITEM_FRAME);
      ItemMeta m = s.getItemMeta();
      m.itemName(Component.text(k.title + " Home Frame", k.color));
      m.getPersistentDataContainer().set(this.itemKey, PersistentDataType.STRING, k.id);
      s.setItemMeta(m);
      return s;
   }

   boolean exists(Kind k) {
      return this.homes.containsKey(k);
   }

   /** Puts an artifact into its home frame. The caller has already checked exists(k). */
   void store(Kind k, ItemStack item) {
      this.homes.get(k).items.add(item.clone());
      this.save();
      this.render(k);
   }

   private Kind kindOf(Entity e) {
      if (!(e instanceof ItemFrame)) {
         return null;
      }
      String id = e.getPersistentDataContainer().get(this.frameKey, PersistentDataType.STRING);
      for (Kind k : Kind.values()) {
         if (k.id.equals(id)) {
            return k;
         }
      }
      return null;
   }

   private boolean current(Kind k, Entity e) {
      Home h = this.homes.get(k);
      return h != null && e.getUniqueId().equals(h.frame);
   }

   /** Keeps every loaded frame present and showing the right item. */
   void tick() {
      for (Kind k : this.homes.keySet()) {
         this.render(k);
      }
   }

   private void render(Kind k) {
      Home h = this.homes.get(k);
      if (h == null || !h.spot.loaded() || !h.spot.center().getChunk().isEntitiesLoaded()) {
         return;
      }
      Entity e = h.frame == null ? null : Bukkit.getEntity(h.frame);
      ItemFrame f;
      if (e instanceof ItemFrame found && found.isValid()) {
         f = found;
      } else {
         try {
            f = h.spot.center().getWorld().spawn(h.spot.center(), ItemFrame.class, n -> {
               n.setFacingDirection(h.face, true);
               n.getPersistentDataContainer().set(this.frameKey, PersistentDataType.STRING, k.id);
            });
         } catch (IllegalArgumentException noRoom) {
            return;
         }
         h.frame = f.getUniqueId();
         this.save();
      }
      ItemStack want = h.items.isEmpty() ? null : h.items.get(0);
      ItemStack shown = f.getItem();
      if (want == null ? !shown.getType().isAir() : !want.isSimilar(shown)) {
         f.setItem(want == null ? null : want.clone(), false);
      }
   }

   @EventHandler(ignoreCancelled = true)
   public void onPlace(HangingPlaceEvent e) {
      ItemStack used = e.getItemStack();
      if (used == null || !used.hasItemMeta()) {
         return;
      }
      String id = used.getItemMeta().getPersistentDataContainer().get(this.itemKey, PersistentDataType.STRING);
      if (id == null || !(e.getEntity() instanceof ItemFrame frame)) {
         return;
      }
      Player p = e.getPlayer();
      if (p == null || !p.hasPermission("artifactdeath.admin")) {
         e.setCancelled(true);
         return;
      }
      Kind k = id.equals(Kind.TOTEM.id) ? Kind.TOTEM : Kind.TRIDENT;
      Home h = this.homes.computeIfAbsent(k, x -> new Home());
      Entity old = h.frame == null ? null : Bukkit.getEntity(h.frame);
      if (old != null) {
         old.remove();
      }
      h.spot = Store.Spot.of(frame.getLocation());
      h.face = frame.getFacing();
      h.frame = frame.getUniqueId();
      frame.getPersistentDataContainer().set(this.frameKey, PersistentDataType.STRING, k.id);
      this.save();
      p.sendMessage(Component.text(k.title + " home frame set.", k.color));
      this.plugin.getServer().getScheduler().runTask(this.plugin, () -> this.render(k));
   }

   /** Right click: take the artifact. */
   @EventHandler(priority = EventPriority.HIGHEST)
   public void onUse(PlayerInteractEntityEvent e) {
      Kind k = this.kindOf(e.getRightClicked());
      if (k == null) {
         return;
      }
      e.setCancelled(true);
      if (e.getHand() == EquipmentSlot.HAND) {
         Player p = e.getPlayer();
         ItemStack held = p.getInventory().getItemInMainHand();
         Artifacts art = this.plugin.artifacts();
         if (p.hasPermission("artifactdeath.admin") && (art.isTotem(held) || art.isTrident(held))) {
            this.deposit(p, k, e.getRightClicked(), held);
         } else {
            this.take(p, k, e.getRightClicked());
         }
      }
   }

   /** Admins seed or refill a frame by hand. No announcement and no lock. */
   private void deposit(Player p, Kind k, Entity frame, ItemStack held) {
      Artifacts art = this.plugin.artifacts();
      if (!this.current(k, frame)) {
         return;
      }
      if (k == Kind.TOTEM ? !art.isTotem(held) : !art.isTrident(held)) {
         p.sendActionBar(Component.text("That artifact doesn't belong in this frame.", NamedTextColor.RED));
         return;
      }
      this.lastUse.put(p.getUniqueId(), System.currentTimeMillis());
      this.store(k, art.refreshed(held));
      p.getInventory().setItemInMainHand(null);
      p.sendActionBar(Component.text(k.title + " placed in its home frame.", k.color));
   }

   /** Left click: take the artifact, or (op in creative) remove the frame. */
   @EventHandler(priority = EventPriority.HIGHEST)
   public void onHit(EntityDamageByEntityEvent e) {
      Kind k = this.kindOf(e.getEntity());
      if (k == null) {
         return;
      }
      e.setCancelled(true);
      if (e.getDamager() instanceof Player p) {
         if (p.isOp() && p.getGameMode() == GameMode.CREATIVE) {
            this.removeFrame(p, k, e.getEntity());
         } else {
            this.take(p, k, e.getEntity());
         }
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onDamage(EntityDamageEvent e) {
      if (this.kindOf(e.getEntity()) != null) {
         e.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onBreak(HangingBreakEvent e) {
      Kind k = this.kindOf(e.getEntity());
      if (k == null) {
         return;
      }
      e.setCancelled(true);
      if (e instanceof HangingBreakByEntityEvent by && by.getRemover() instanceof Player p && p.isOp()
            && p.getGameMode() == GameMode.CREATIVE) {
         this.removeFrame(p, k, e.getEntity());
      }
   }

   private void removeFrame(Player p, Kind k, Entity frame) {
      if (!this.current(k, frame)) {
         frame.remove();
         return;
      }
      Home h = this.homes.remove(k);
      frame.remove();
      this.save();
      if (!h.items.isEmpty()) {
         this.plugin.delivery().give(p, h.items, false, null);
      }
      p.sendMessage(Component.text(k.title + " home frame removed.", NamedTextColor.GRAY));
   }

   private void take(Player p, Kind k, Entity frame) {
      long now = System.currentTimeMillis();
      if (now - this.lastUse.getOrDefault(p.getUniqueId(), 0L) < 500L) {
         return;
      }
      this.lastUse.put(p.getUniqueId(), now);
      Home h = this.homes.get(k);
      if (h == null || !this.current(k, frame) || h.items.isEmpty() || p.getGameMode() == GameMode.SPECTATOR
            || this.plugin.rituals().isFrozen(p.getUniqueId())) {
         return;
      }
      long locked = this.plugin.hunts().remaining(k);
      if (locked > 0L) {
         p.sendActionBar(Component.text("Locked for " + Store.clock(locked), NamedTextColor.RED));
      } else if (this.plugin.artifacts().holdsAny(p)) {
         p.sendActionBar(Component.text("You can only carry one artifact.", NamedTextColor.RED));
      } else if (p.getInventory().firstEmpty() == -1) {
         p.sendActionBar(Component.text("Your inventory is full.", NamedTextColor.RED));
      } else {
         ItemStack item = h.items.remove(0);
         this.save();
         this.render(k);
         p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F, 0.8F);
         this.plugin.delivery().give(p, List.of(item), false, null);
      }
   }

   /** Removes left-over frames from before a home was moved. */
   @EventHandler
   public void onLoad(EntitiesLoadEvent e) {
      for (Entity en : e.getEntities()) {
         Kind k = this.kindOf(en);
         if (k != null && !this.current(k, en)) {
            en.remove();
         }
      }
   }

   private void load() {
      YamlConfiguration y = Store.load(this.plugin, "homes.yml");
      for (Kind k : Kind.values()) {
         ConfigurationSection s = y.getConfigurationSection(k.id);
         if (s == null) {
            continue;
         }
         Home h = new Home();
         h.spot = Store.Spot.read(s);
         h.face = BlockFace.valueOf(s.getString("face", "NORTH"));
         String id = s.getString("frame");
         h.frame = id == null ? null : UUID.fromString(id);
         for (Object o : s.getList("items", List.of())) {
            if (o instanceof ItemStack is) {
               h.items.add(is);
            }
         }
         this.homes.put(k, h);
      }
   }

   private void save() {
      YamlConfiguration y = new YamlConfiguration();
      this.homes.forEach((k, h) -> {
         ConfigurationSection s = y.createSection(k.id);
         h.spot.write(s);
         s.set("face", h.face.name());
         s.set("frame", h.frame == null ? null : h.frame.toString());
         s.set("items", h.items);
      });
      Store.save(this.plugin, y, "homes.yml");
   }
}
