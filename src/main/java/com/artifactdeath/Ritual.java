package com.artifactdeath;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.damage.DamageSource.Builder;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

final class Ritual extends BukkitRunnable {
   private static final Color DEEP_PURPLE = Color.fromRGB(88, 0, 168);
   private static final Color AURA_PURPLE = Color.fromRGB(150, 50, 230);
   private static final Color AURA_YELLOW = Color.YELLOW;
   private static final Vector UP = new Vector(0, 1, 0);
   private static final Vector DOWN = new Vector(0, -1, 0);
   private final ArtifactDeathPlugin plugin;
   private final Cfg cfg;
   private final Player victim;
   private final UUID victimId;
   private final UUID creditId;
   private final UUID fullHands;
   private final List<ItemStack> totems;
   private final List<ItemStack> tridents;
   private final boolean hasTotem;
   private final boolean hasTrident;
   private final Location base;
   private double rise = 0.0;
   private World weatherWorld;
   private final int outEnd;
   private final int spinEnd;
   private final int collapseEnd;
   private final int tr0;
   private final int trOutEnd;
   private final int trSpinEnd;
   private final int rainStart;
   private final int endTick;
   private final ItemDisplay[] disp = new ItemDisplay[4];
   private ItemDisplay hover;
   private double phi = 0.0;
   private final Trident[] tri = new Trident[4];
   private final Location[] flyPos = new Location[4];
   private final boolean[] launched = new boolean[4];
   private final boolean[] gone = new boolean[4];
   private final double[] rainY = new double[4];
   private double angle = 0.0;
   private int t = 0;
   private boolean finishing = false;

   Ritual(ArtifactDeathPlugin plugin, Player victim, UUID creditId, UUID fullHands, List<ItemStack> totems, List<ItemStack> tridents) {
      this.plugin = plugin;
      this.cfg = plugin.cfg();
      this.victim = victim;
      this.victimId = victim.getUniqueId();
      this.creditId = creditId;
      this.fullHands = fullHands;
      this.totems = totems;
      this.tridents = tridents;
      this.hasTotem = !totems.isEmpty();
      this.hasTrident = !tridents.isEmpty();
      this.base = victim.getLocation().clone();
      int fly = (int)Math.ceil(this.cfg.radius / this.cfg.ripSpeed * 20.0);
      this.outEnd = 3 * this.cfg.ripInterval + fly;
      this.spinEnd = this.outEnd + this.cfg.spinTicks;
      this.collapseEnd = this.spinEnd + this.cfg.collapseTicks;
      this.tr0 = this.hasTotem ? this.collapseEnd + this.cfg.pauseAfterTotem : 0;
      this.trOutEnd = this.tr0 + this.cfg.tOut;
      this.trSpinEnd = this.trOutEnd + this.cfg.tSpin;
      int lastLaunch = this.trSpinEnd + 3 * this.cfg.launchInterval;
      this.rainStart = lastLaunch + this.cfg.rainWait;
      int lastRelease = this.rainStart + this.cfg.rainPreRelease + 3 * this.cfg.rainInterval;
      this.endTick = this.hasTrident ? lastRelease + 80 : this.collapseEnd;
   }

   boolean isFinishing() {
      return this.finishing;
   }

   void begin() {
      this.victim.closeInventory();
      this.victim.leaveVehicle();
      this.victim.setGravity(false);
      this.victim.setSprinting(false);
      this.victim.setHealth(1.0);
      this.computeRise();
      if (this.hasTrident) {
         this.weatherWorld = this.base.getWorld();
         this.plugin.weather().acquire(this.weatherWorld, this.endTick + 200);
      }

      this.runTaskTimer(this.plugin, 0L, 1L);
   }

   private void computeRise() {
      double want = this.cfg.freezeRise;
      double free = want;
      World w = this.base.getWorld();
      double h = this.victim.getHeight();
      double[][] offsets = new double[][]{{0.0, 0.0}, {0.3, 0.3}, {-0.3, 0.3}, {0.3, -0.3}, {-0.3, -0.3}};

      for (double[] o : offsets) {
         Location from = this.base.clone().add(o[0], h, o[1]);
         RayTraceResult rr = w.rayTraceBlocks(from, UP, want + 0.1, FluidCollisionMode.NEVER, true);
         if (rr != null) {
            free = Math.min(free, Math.max(0.0, rr.getHitPosition().getY() - from.getY() - 0.05));
         }
      }

      this.rise = Math.max(0.0, Math.min(want, free));
   }

   private static double smooth(double x) {
      double c = Math.max(0.0, Math.min(1.0, x));
      return c * c * (3.0 - 2.0 * c);
   }

   private Location curAnchor() {
      Location a = this.base.clone();
      a.setY(this.base.getY() + this.rise * smooth((double)this.t / this.cfg.riseTicks));
      return a;
   }

   private Location center() {
      return this.curAnchor().add(0.0, 1.0, 0.0);
   }

   public void run() {
      if (!this.finishing) {
         if (!this.victim.isOnline()) {
            this.finishNow();
         } else {
            this.pin();
            Location c = this.center();
            if (this.hasTotem) {
               Fx.aura(c, this.cfg.radius, AURA_PURPLE, this.cfg.auraCount);
            }

            if (this.hasTrident) {
               Fx.aura(c, this.cfg.radius, AURA_YELLOW, this.cfg.auraCount);
               this.thunderTick();
            }

            if (this.hasTotem && this.t <= this.collapseEnd) {
               this.totemTick();
            }

            if (this.hasTrident) {
               this.tridentTick();
               if (this.finishing) {
                  return;
               }
            }

            if (this.t >= this.endTick) {
               this.finishNow();
            } else {
               this.t++;
            }
         }
      }
   }

   private void pin() {
      this.victim.setVelocity(new Vector(0, 0, 0));
      this.victim.setFallDistance(0.0F);
      this.victim.setFireTicks(0);
      Location target = this.curAnchor();
      Location l = this.victim.getLocation();
      if (!l.getWorld().equals(target.getWorld()) || l.distanceSquared(target) > 1.0E-4) {
         target.setYaw(l.getYaw());
         target.setPitch(l.getPitch());
         this.victim.teleport(target);
      }

      if (this.victim.getHealth() != 1.0) {
         this.victim.setHealth(1.0);
      }
   }

   private void thunderTick() {
      World w = this.base.getWorld();
      if (w.getEnvironment() == Environment.NORMAL) {
         int r = this.cfg.thunderRadius;
         double chunks = (2.0 * r + 1.0) * (2.0 * r + 1.0);
         double perTick = chunks * (this.cfg.thunderMultiplier - 1.0) / 100000.0;
         ThreadLocalRandom rnd = ThreadLocalRandom.current();
         if (!(rnd.nextDouble() >= perTick)) {
            int cx = (this.base.getBlockX() >> 4) + rnd.nextInt(-r, r + 1);
            int cz = (this.base.getBlockZ() >> 4) + rnd.nextInt(-r, r + 1);
            if (w.isChunkLoaded(cx, cz)) {
               int x = cx * 16 + rnd.nextInt(16);
               int z = cz * 16 + rnd.nextInt(16);
               int y = w.getHighestBlockYAt(x, z) + 1;
               w.strikeLightningEffect(new Location(w, x + 0.5, y, z + 0.5));
            }
         }
      }
   }

   private void totemTick() {
      double r = this.cfg.radius;
      if (this.t <= this.outEnd) {
         for (int i = 0; i < 4; i++) {
            int s = i * this.cfg.ripInterval;
            if (this.t == s) {
               this.disp[i] = Fx.spawn(this.center(), this.totems.get(0).clone(), DEEP_PURPLE, true, 1.0F);
               Fx.pop(this.center());
            }

            if (this.t >= s && this.disp[i] != null) {
               double d = Math.min(r, this.cfg.ripSpeed * (this.t - s) / 20.0);
               this.place(i, d);
            }
         }
      } else if (this.t <= this.spinEnd) {
         double p = (double)(this.t - this.outEnd) / this.cfg.spinTicks;
         double v = this.cfg.maxOrbitSpeed * p;
         this.phi += v / r / 20.0;

         for (int i = 0; i < 4; i++) {
            this.place(i, r);
         }
      } else if (this.t < this.collapseEnd) {
         double p = (double)(this.t - this.spinEnd) / this.cfg.collapseTicks;
         double radius = r - (r - this.cfg.minRadius) * p * p;
         double w0 = this.cfg.maxOrbitSpeed / r;
         double w = w0 + (this.cfg.collapseMaxOmega - w0) * p;
         this.phi += w / 20.0;

         for (int i = 0; i < 4; i++) {
            this.place(i, radius);
         }
      } else if (this.t == this.collapseEnd) {
         this.explode();
      }
   }

   private void place(int i, double dist) {
      if (this.disp[i] != null && this.disp[i].isValid()) {
         double a = i * (Math.PI / 2) + this.phi;
         Location c = this.center().add(Math.cos(a) * dist, 0.0, Math.sin(a) * dist);
         this.disp[i].teleport(c);
         Fx.trail(c, AURA_PURPLE);
      }
   }

   private void explode() {
      for (int i = 0; i < 4; i++) {
         if (this.disp[i] != null && this.disp[i].isValid()) {
            this.disp[i].remove();
         }

         this.disp[i] = null;
      }

      Location c = this.center();
      c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 1);
      c.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, c, 120, 0.6, 0.8, 0.6, 0.6);
      c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 4.0F, 1.0F);
      this.hover = Fx.spawn(c, this.totems.get(0).clone(), Color.fromRGB(255, 215, 0), true, 1.0F);
   }

   private void tridentTick() {
      if (this.t >= this.tr0) {
         Location c = this.center();
         World w = c.getWorld();
         double maxY = w.getMaxHeight() - 2.0;
         double feetY = c.getY() - 1.0;
         if (this.t == this.tr0) {
            for (int i = 0; i < 4; i++) {
               this.tri[i] = Fx.spawnTrident(c, UP);
            }
         }

         double deg;
         if (this.t < this.trOutEnd) {
            deg = this.cfg.spinStart;
         } else if (this.t < this.trSpinEnd) {
            deg = this.cfg.spinStart + (this.cfg.spinEnd - this.cfg.spinStart) * ((double)(this.t - this.trOutEnd) / this.cfg.tSpin);
         } else {
            deg = this.cfg.spinEnd;
         }

         this.angle = this.angle + Math.toRadians(deg);

         for (int i = 0; i < 4; i++) {
            if (!this.gone[i] && this.tri[i] != null) {
               double a = this.angle + i * (Math.PI / 2);
               Location spot = c.clone().add(Math.sin(a) * this.cfg.orbitRadius, 0.0, -Math.cos(a) * this.cfg.orbitRadius);
               if (this.t < this.trOutEnd) {
                  double s = smooth((double)(this.t - this.tr0) / this.cfg.tOut);
                  Location p = c.clone().add(spot.clone().subtract(c).toVector().multiply(s));
                  Fx.placeTrident(this.tri[i], p, UP);
               } else {
                  if (!this.launched[i] && this.t >= this.trSpinEnd + i * this.cfg.launchInterval) {
                     this.launched[i] = true;
                     this.flyPos[i] = spot.clone();
                  }

                  if (!this.launched[i]) {
                     Fx.placeTrident(this.tri[i], spot, UP);
                  } else if (this.t < this.rainStart) {
                     double ceiling = Math.min(this.base.getY() + this.cfg.ceiling, maxY);
                     this.flyPos[i].add(0.0, this.cfg.launchSpeed, 0.0);
                     if (this.flyPos[i].getY() > ceiling) {
                        this.flyPos[i].setY(ceiling);
                     }

                     Fx.placeTrident(this.tri[i], this.flyPos[i], UP);
                  } else {
                     double ang = i * (Math.PI / 2);
                     Location rs = new Location(
                        w,
                        c.getX() + Math.cos(ang) * this.cfg.rainSpread,
                        Math.min(feetY + this.cfg.rainHeight, maxY),
                        c.getZ() + Math.sin(ang) * this.cfg.rainSpread
                     );
                     int releaseAt = this.rainStart + this.cfg.rainPreRelease + i * this.cfg.rainInterval;
                     if (this.t < releaseAt) {
                        this.rainY[i] = rs.getY();
                        Fx.placeTrident(this.tri[i], rs, DOWN);
                     } else {
                        this.rainY[i] = this.rainY[i] - this.cfg.rainSpeed;
                        rs.setY(this.rainY[i]);
                        if (this.rainY[i] <= c.getY() + 0.9) {
                           this.impact(i);
                        } else {
                           Fx.placeTrident(this.tri[i], rs, DOWN);
                        }
                     }
                  }
               }
            }
         }

         if (this.allGone()) {
            this.finishNow();
         }
      }
   }

   private boolean allGone() {
      for (boolean g : this.gone) {
         if (!g) {
            return false;
         }
      }

      return true;
   }

   private void impact(int i) {
      this.gone[i] = true;
      if (this.tri[i] != null && this.tri[i].isValid()) {
         this.tri[i].remove();
      }

      Location at = this.center();
      at.getWorld().playSound(at, Sound.ITEM_TRIDENT_HIT, SoundCategory.PLAYERS, 1.5F, 1.0F);
      at.getWorld().spawnParticle(Particle.CRIT, at, 30, 0.3, 0.4, 0.3, 0.6);
      this.victim.playHurtAnimation(0.0F);
   }

   void finishNow() {
      if (!this.finishing) {
         this.finishing = true;
         this.cancel();

         for (ItemDisplay d : this.disp) {
            if (d != null && d.isValid()) {
               d.remove();
            }
         }

         for (Trident tr : this.tri) {
            if (tr != null && tr.isValid()) {
               tr.remove();
            }
         }

         if (this.weatherWorld != null) {
            this.plugin.weather().release(this.weatherWorld);
            this.weatherWorld = null;
         }

         Location deathCenter = this.victim.isOnline() ? this.victim.getLocation().add(0.0, 1.0, 0.0) : this.center();
         this.victim.setGravity(true);
         if (this.victim.isOnline()) {
            this.victim.removePotionEffect(PotionEffectType.RESISTANCE);
            this.victim.setAbsorptionAmount(0.0);
            Player killer = this.creditId == null ? null : this.plugin.getServer().getPlayer(this.creditId);
            Builder src = DamageSource.builder(DamageType.GENERIC_KILL);
            if (killer != null && killer.isOnline() && !killer.equals(this.victim)) {
               src.withCausingEntity(killer).withDirectEntity(killer);
            }

            this.victim.damage(1000.0, src.build());
            if (!this.victim.isDead()) {
               this.victim.setHealth(0.0);
            }
         }

         this.plugin.rituals().remove(this.victimId);
         if (this.hasTotem) {
            new TotemFlight(this.plugin, this.victimId, this.creditId, this.fullHands, this.totems, this.hover, deathCenter).begin();
         } else if (this.hover != null && this.hover.isValid()) {
            this.hover.remove();
         }

         if (this.hasTrident) {
            new TridentFlight(this.plugin, this.victimId, this.creditId, this.fullHands, this.tridents, deathCenter).begin();
         }
      }
   }
}
