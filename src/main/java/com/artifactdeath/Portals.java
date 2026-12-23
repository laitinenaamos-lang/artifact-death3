package com.artifactdeath;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/** Particle portals: any number of normal pairs, plus one pair per artifact. */
final class Portals {
   private static final long PENDING_MS = 15L * 60000L;

   /** kind == null means a normal portal. */
   private record Pair(Kind kind, Store.Spot a, Store.Spot b) {
   }

   private record Pending(Store.Spot spot, long expires) {
   }

   private final ArtifactDeathPlugin plugin;
   private final List<Pair> pairs = new ArrayList<>();
   private final Map<String, Pending> pending = new HashMap<>();
   private final Set<UUID> inside = new HashSet<>();
   private final Map<UUID, Long> lastRoar = new HashMap<>();
   private int t = 0;

   Portals(ArtifactDeathPlugin plugin) {
      this.plugin = plugin;
      this.load();
   }

   private static String channel(Kind k) {
      return k == null ? "warp" : k.id;
   }

   void setFirst(Player p, Kind k) {
      this.pending.put(channel(k), new Pending(Store.Spot.of(p.getLocation()), System.currentTimeMillis() + PENDING_MS));
      p.sendMessage(Component.text("First portal placed. You have 15 minutes to set the second one.", NamedTextColor.LIGHT_PURPLE));
   }

   void setSecond(Player p, Kind k) {
      Pending first = this.pending.get(channel(k));
      if (first == null || first.expires < System.currentTimeMillis()) {
         p.sendMessage(Component.text("Set the first portal first (it is removed after 15 minutes).", NamedTextColor.RED));
         return;
      }
      Store.Spot second = Store.Spot.of(p.getLocation());
      if (second.equals(first.spot)) {
         p.sendMessage(Component.text("The two portals can't be in the same block.", NamedTextColor.RED));
         return;
      }
      this.pending.remove(channel(k));
      if (k != null) {
         this.pairs.removeIf(pair -> pair.kind == k);
      }
      this.pairs.add(new Pair(k, first.spot, second));
      this.inside.add(p.getUniqueId());
      this.save();
      p.sendMessage(Component.text("Portals connected.", NamedTextColor.LIGHT_PURPLE));
   }

   void removeNear(Player p) {
      Location l = p.getLocation();
      boolean removed = this.pairs.removeIf(pair -> near(pair.a, l) || near(pair.b, l));
      removed |= this.pending.values().removeIf(x -> near(x.spot, l));
      if (removed) {
         this.save();
      }
      p.sendMessage(Component.text(removed ? "Portal(s) removed." : "No portal within 3 blocks.", NamedTextColor.GRAY));
   }

   private static boolean near(Store.Spot s, Location l) {
      return s.world().equals(l.getWorld().getName()) && s.center().distanceSquared(l) <= 9.0;
   }

   /** Portal 1 of an artifact pair: the place the boss bar leads to. */
   Store.Spot entrance(Kind k) {
      for (Pair pair : this.pairs) {
         if (pair.kind == k) {
            return pair.a;
         }
      }
      return null;
   }

   /** Run every tick. */
   void tick() {
      this.t++;
      if (this.t % 3 == 0) {
         long now = System.currentTimeMillis();
         this.pending.values().removeIf(x -> x.expires < now);
         for (Pending x : this.pending.values()) {
            draw(x.spot);
         }
         for (Pair pair : this.pairs) {
            draw(pair.a);
            draw(pair.b);
         }
      }
      for (Player p : this.plugin.getServer().getOnlinePlayers()) {
         this.check(p);
      }
   }

   private static void draw(Store.Spot s) {
      if (!s.loaded()) {
         return;
      }
      Location c = s.center().add(0.0, 1.0, 0.0);
      World w = c.getWorld();
      w.spawnParticle(Particle.DUST, c, 14, 0.22, 0.55, 0.22, 0.0, new Particle.DustOptions(Color.fromRGB(140, 30, 220), 1.1F));
      w.spawnParticle(Particle.WITCH, c, 2, 0.2, 0.5, 0.2, 0.0);
   }

   private static boolean touches(Player p, Store.Spot s) {
      if (!s.world().equals(p.getWorld().getName())) {
         return false;
      }
      BoundingBox box = new BoundingBox(s.x() + 0.2, s.y(), s.z() + 0.2, s.x() + 0.8, s.y() + 2.0, s.z() + 0.8);
      return box.overlaps(p.getBoundingBox());
   }

   private void check(Player p) {
      if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR || this.plugin.rituals().isFrozen(p.getUniqueId())) {
         return;
      }
      Pair hit = null;
      Store.Spot from = null;
      Store.Spot to = null;
      for (Pair pair : this.pairs) {
         if (touches(p, pair.a)) {
            hit = pair;
            from = pair.a;
            to = pair.b;
         } else if (touches(p, pair.b)) {
            hit = pair;
            from = pair.b;
            to = pair.a;
         }
         if (hit != null) {
            break;
         }
      }
      if (hit == null) {
         this.inside.remove(p.getUniqueId());
         return;
      }
      if (this.inside.contains(p.getUniqueId())) {
         return;
      }
      if (inCombat(p)) {
         this.repel(p, from);
         return;
      }
      if (hit.kind != null) {
         Artifacts art = this.plugin.artifacts();
         if (art.holdsAny(p) && !art.holds(p, hit.kind)) {
            this.refuse(p, from, "Your artifact won't let you through this portal.");
            return;
         }
         long locked = this.plugin.hunts().remaining(hit.kind);
         if (locked > 0L) {
            this.refuse(p, from, "This portal is locked for " + Store.clock(locked));
            return;
         }
      }
      Location dest = to.center();
      if (dest == null) {
         return;
      }
      dest.setYaw(p.getLocation().getYaw());
      dest.setPitch(p.getLocation().getPitch());
      p.leaveVehicle();
      this.inside.add(p.getUniqueId());
      p.teleport(dest);
      p.setFallDistance(0.0F);
      dest.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0F, 1.0F);
   }

   /** CombatSystem publishes this metadata (the Totem of Life reads it the same way). */
   private static boolean inCombat(Player p) {
      long now = System.currentTimeMillis();
      return p.getMetadata("combatsystem_combat_until").stream().anyMatch(v -> v.asLong() > now);
   }

   private static Vector away(Player p, Store.Spot from) {
      Vector d = p.getLocation().toVector().subtract(from.center().toVector()).setY(0);
      if (d.lengthSquared() < 0.01) {
         d = p.getLocation().getDirection().multiply(-1).setY(0);
      }
      return d.lengthSquared() < 1.0E-4 ? new Vector(1, 0, 0) : d.normalize();
   }

   private void refuse(Player p, Store.Spot from, String why) {
      p.sendActionBar(Component.text(why, NamedTextColor.RED));
      p.setVelocity(away(p, from).multiply(0.7).setY(0.3));
   }

   private void repel(Player p, Store.Spot from) {
      long now = System.currentTimeMillis();
      if (now - this.lastRoar.getOrDefault(p.getUniqueId(), 0L) < 1500L) {
         return;
      }
      this.lastRoar.put(p.getUniqueId(), now);
      p.leaveVehicle();
      Vector dir = away(p, from);
      Location start = p.getLocation().clone();
      World w = p.getWorld();
      w.playSound(start, Sound.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.PLAYERS, 2.0F, 0.6F);
      w.strikeLightningEffect(start);
      p.sendActionBar(Component.text("You can't use portals while in combat!", NamedTextColor.RED));
      if (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE) {
         p.playHurtAnimation(0.0F);
         p.setHealth(Math.max(0.0, p.getHealth() - 2.0));
      }
      // Push every tick until 15 blocks are covered (or something is in the way).
      new BukkitRunnable() {
         private int age = 0;
         private int stuck = 0;
         private double last = 0.0;

         @Override
         public void run() {
            if (!p.isOnline() || p.isDead() || !p.getWorld().equals(start.getWorld())) {
               this.cancel();
               return;
            }
            double moved = Math.hypot(p.getLocation().getX() - start.getX(), p.getLocation().getZ() - start.getZ());
            this.stuck = this.age > 4 && moved - this.last < 0.05 ? this.stuck + 1 : 0;
            this.last = moved;
            if (moved >= 15.0 || this.stuck >= 5 || this.age >= 30) {
               p.setVelocity(new Vector(0.0, -0.2, 0.0));
               this.cancel();
               return;
            }
            double step = Math.min(1.2, 15.0 - moved);
            double up = this.age < 4 ? 0.45 : Math.max(-0.4, 0.45 - 0.08 * (this.age - 3));
            p.setVelocity(dir.clone().multiply(step).setY(up));
            p.setFallDistance(0.0F);
            this.age++;
         }
      }.runTaskTimer(this.plugin, 0L, 1L);
   }

   private void load() {
      YamlConfiguration y = Store.load(this.plugin, "portals.yml");
      ConfigurationSection all = y.getConfigurationSection("pairs");
      if (all == null) {
         return;
      }
      for (String key : all.getKeys(false)) {
         ConfigurationSection s = all.getConfigurationSection(key);
         String id = s.getString("type", "warp");
         Kind kind = id.equals(Kind.TOTEM.id) ? Kind.TOTEM : id.equals(Kind.TRIDENT.id) ? Kind.TRIDENT : null;
         this.pairs.add(new Pair(kind, Store.Spot.read(s.getConfigurationSection("a")), Store.Spot.read(s.getConfigurationSection("b"))));
      }
   }

   private void save() {
      YamlConfiguration y = new YamlConfiguration();
      int i = 0;
      for (Pair pair : this.pairs) {
         ConfigurationSection s = y.createSection("pairs." + i++);
         s.set("type", channel(pair.kind));
         pair.a.write(s.createSection("a"));
         pair.b.write(s.createSection("b"));
      }
      Store.save(this.plugin, y, "portals.yml");
   }
}
