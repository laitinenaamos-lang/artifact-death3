package com.artifactdeath;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Display;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/** The two "who holds it" displays. */
final class Displays implements Listener {
   private static final Vector TILT = new Vector(0.28, -1.0, 0.0).normalize();

   private static final class Show {
      Store.Spot spot;
      String oldBlock;
      Item item;
      Trident trident;
      TextDisplay label;
      UUID holder;
   }

   private final ArtifactDeathPlugin plugin;
   private final Map<Kind, Show> shows = new EnumMap<>(Kind.class);
   /** Players who logged out while holding an artifact. */
   private final Map<Kind, Map<UUID, String>> offline = new EnumMap<>(Kind.class);
   private int t = 0;

   Displays(ArtifactDeathPlugin plugin) {
      this.plugin = plugin;
      for (Kind k : Kind.values()) {
         this.offline.put(k, new LinkedHashMap<>());
      }
      this.load();
   }

   void create(Player p, Kind k) {
      this.remove(k);
      Show s = new Show();
      if (k == Kind.TOTEM) {
         s.spot = Store.Spot.of(p.getLocation().add(0.0, 1.0, 0.0));
      } else {
         Vector ahead = p.getLocation().getDirection().setY(0);
         ahead = ahead.lengthSquared() < 1.0E-4 ? new Vector(1, 0, 0) : ahead.normalize();
         Location at = p.getLocation().add(ahead.multiply(2));
         Block b = at.getBlock();
         if (b.getState() instanceof org.bukkit.block.TileState) {
            p.sendMessage(Component.text("There is a container or sign there, pick another spot.", NamedTextColor.RED));
            return;
         }
         s.spot = Store.Spot.of(at);
         s.oldBlock = b.getBlockData().getAsString();
         b.setType(Material.GOLD_BLOCK, false);
      }
      this.shows.put(k, s);
      this.save();
      p.sendMessage(Component.text("Display placed.", k.color));
   }

   void removeNear(Player p) {
      boolean any = false;
      for (Kind k : Kind.values()) {
         Show s = this.shows.get(k);
         if (s != null && s.spot.world().equals(p.getWorld().getName()) && s.spot.center().distanceSquared(p.getLocation()) <= 36.0) {
            this.remove(k);
            any = true;
         }
      }
      p.sendMessage(Component.text(any ? "Display removed." : "No display within 6 blocks.", NamedTextColor.GRAY));
   }

   private void remove(Kind k) {
      Show s = this.shows.remove(k);
      if (s == null) {
         return;
      }
      despawn(s);
      if (s.oldBlock != null && s.spot.bukkitWorld() != null) {
         s.spot.bukkitWorld().getBlockAt(s.spot.x(), s.spot.y(), s.spot.z())
               .setBlockData(Bukkit.createBlockData(s.oldBlock), false);
      }
      this.save();
   }

   /** Is this the golden block of the trident display? */
   boolean isPedestal(Block b) {
      Show s = this.shows.get(Kind.TRIDENT);
      return s != null && s.spot.equals(Store.Spot.of(b.getLocation()));
   }

   /** Run every tick. */
   void tick() {
      this.t++;
      this.shows.forEach((k, s) -> {
         if (!s.spot.loaded()) {
            return;
         }
         Location base = s.spot.center();
         if (k == Kind.TOTEM) {
            this.totem(s, base.clone().add(0.0, 0.25, 0.0));
            label(s, base.clone().add(0.0, 1.6, 0.0));
         } else {
            this.trident(s, base);
            label(s, base.clone().add(0.0, 3.5, 0.0));
         }
         if (this.t % 10 == 0) {
            Component text = Component.text("current holder " + this.holderName(k, s),
                  k == Kind.TOTEM ? TextColor.color(0xA855F7) : NamedTextColor.GOLD);
            if (s.label != null) {
               s.label.text(text);
            }
         }
      });
   }

   private void totem(Show s, Location at) {
      if (s.item == null || !s.item.isValid()) {
         s.item = at.getWorld().spawn(at, Item.class, i -> {
            i.setItemStack(new ItemStack(Material.TOTEM_OF_UNDYING));
            i.setPersistent(false);
            i.setGravity(false);
            i.setVelocity(new Vector());
            i.setInvulnerable(true);
            i.setUnlimitedLifetime(true);
            i.setCanMobPickup(false);
            i.setCanPlayerPickup(false);
            i.setPickupDelay(32767);
         });
      } else if (s.item.getLocation().distanceSquared(at) > 0.01) {
         s.item.teleport(at);
         s.item.setVelocity(new Vector());
      }
   }

   /** Thrown from just above the block so it sticks in it like any thrown trident. */
   private void trident(Show s, Location base) {
      Location top = base.clone().add(0.0, 1.0, 0.0);
      boolean fine = s.trident != null && s.trident.isValid() && s.trident.getLocation().distanceSquared(top) < 1.0;
      if (fine) {
         // Stops the normal one minute despawn of stuck projectiles.
         s.trident.setLifetimeTicks(0);
         return;
      }
      if (s.trident != null) {
         s.trident.remove();
      }
      Location from = top.clone().subtract(TILT.clone().multiply(0.7));
      from.setYaw(Fx.projYaw(TILT));
      from.setPitch(Fx.projPitch(TILT));
      s.trident = from.getWorld().spawn(from, Trident.class, t -> {
         t.setPersistent(false);
         t.setInvulnerable(true);
         t.setSilent(true);
         t.setDamage(0.0);
         t.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
         t.setVelocity(TILT.clone().multiply(1.0));
      });
   }

   private static void label(Show s, Location at) {
      if (s.label == null || !s.label.isValid()) {
         s.label = at.getWorld().spawn(at, TextDisplay.class, d -> {
            d.setPersistent(false);
            d.setBillboard(Display.Billboard.CENTER);
         });
      }
   }

   /** Keeps the same random holder until that player no longer has the artifact. */
   private String holderName(Kind k, Show s) {
      Artifacts art = this.plugin.artifacts();
      List<Player> holders = new ArrayList<>();
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (!p.isDead() && art.holds(p, k)) {
            holders.add(p);
         }
      }
      for (Player p : holders) {
         if (p.getUniqueId().equals(s.holder)) {
            return p.getName();
         }
      }
      if (!holders.isEmpty()) {
         Player pick = holders.get(ThreadLocalRandom.current().nextInt(holders.size()));
         s.holder = pick.getUniqueId();
         return pick.getName();
      }
      s.holder = null;
      return this.offline.get(k).values().stream().findFirst().orElse("No one");
   }

   @EventHandler
   public void onPickup(InventoryPickupItemEvent e) {
      for (Show s : this.shows.values()) {
         if (e.getItem().equals(s.item)) {
            e.setCancelled(true);
         }
      }
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onQuit(PlayerQuitEvent e) {
      Player p = e.getPlayer();
      for (Kind k : Kind.values()) {
         if (this.plugin.artifacts().holds(p, k)) {
            this.offline.get(k).put(p.getUniqueId(), p.getName());
         }
      }
      this.save();
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      this.offline.values().forEach(m -> m.remove(e.getPlayer().getUniqueId()));
      this.save();
   }

   private static void despawn(Show s) {
      if (s.item != null) {
         s.item.remove();
      }
      if (s.trident != null) {
         s.trident.remove();
      }
      if (s.label != null) {
         s.label.remove();
      }
   }

   void shutdown() {
      this.shows.values().forEach(Displays::despawn);
   }

   private void load() {
      YamlConfiguration y = Store.load(this.plugin, "displays.yml");
      for (Kind k : Kind.values()) {
         ConfigurationSection s = y.getConfigurationSection(k.id);
         if (s != null) {
            Show show = new Show();
            show.spot = Store.Spot.read(s);
            show.oldBlock = s.getString("old");
            this.shows.put(k, show);
         }
         ConfigurationSection off = y.getConfigurationSection("offline." + k.id);
         if (off != null) {
            for (String id : off.getKeys(false)) {
               this.offline.get(k).put(UUID.fromString(id), off.getString(id));
            }
         }
      }
   }

   private void save() {
      YamlConfiguration y = new YamlConfiguration();
      this.shows.forEach((k, s) -> {
         ConfigurationSection c = y.createSection(k.id);
         s.spot.write(c);
         c.set("old", s.oldBlock);
      });
      this.offline.forEach((k, m) -> m.forEach((id, name) -> y.set("offline." + k.id + "." + id, name)));
      Store.save(this.plugin, y, "displays.yml");
   }
}
