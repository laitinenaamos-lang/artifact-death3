package com.artifactdeath;

import java.util.List;
import java.util.UUID;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

final class TridentFlight extends Flight {
   private final ArtifactDeathPlugin plugin;
   private final UUID victimId;
   private final UUID creditId;
   private final UUID fullHands;
   private final List<ItemStack> items;
   private final Location pos;
   private final Trident tr;
   private UUID targetId;
   private boolean done = false;

   TridentFlight(ArtifactDeathPlugin plugin, UUID victimId, UUID creditId, UUID fullHands, List<ItemStack> items, Location deathCenter) {
      this.plugin = plugin;
      this.victimId = victimId;
      this.creditId = creditId;
      this.fullHands = fullHands;
      this.items = items;
      this.pos = deathCenter.clone();
      this.tr = Fx.spawnTrident(this.pos, new Vector(0, 1, 0));
      GlowTeam.addYellow(this.tr);
   }

   void begin() {
      this.plugin.flights().add(this);
      this.runTaskTimer(this.plugin, 1L, 1L);
   }

   public void run() {
      if (!this.done) {
         if (!this.tr.isValid()) {
            this.toVictim();
         } else {
            Player t = this.target();
            if (t == null) {
               this.toVictim();
            } else if (!t.getWorld().equals(this.pos.getWorld())) {
               this.handOver(t);
            } else {
               Location goal = t.getLocation().add(0.0, 1.0, 0.0);
               double dist = this.pos.distance(goal);
               if (dist <= 1.2) {
                  this.handOver(t);
               } else {
                  Vector dir = goal.toVector().subtract(this.pos.toVector()).normalize();
                  this.pos.add(dir.clone().multiply(Math.min(this.plugin.cfg().returnSpeed, dist)));
                  Fx.placeTrident(this.tr, this.pos, dir);
                  Fx.trail(this.pos, Color.YELLOW);
               }
            }
         }
      }
   }

   private Player target() {
      Player t = this.targetId == null ? null : this.plugin.getServer().getPlayer(this.targetId);
      if (t == null || !t.isOnline()) {
         t = this.plugin.delivery().resolve(this.victimId, this.creditId, this.pos);
         this.targetId = t == null ? null : t.getUniqueId();
      }

      return t;
   }

   private void handOver(Player t) {
      this.finish();
      t.getWorld().playSound(t.getLocation(), Sound.ITEM_TRIDENT_RETURN, SoundCategory.PLAYERS, 1.0F, 1.2F);
      this.plugin.delivery().give(t, this.items, true, this.fullHands);
   }

   private void toVictim() {
      this.finish();
      this.plugin.delivery().addPending(this.victimId, this.items);
   }

   private void finish() {
      this.done = true;
      this.cancel();
      if (this.tr.isValid()) {
         GlowTeam.remove(this.tr);
         this.tr.remove();
      }

      this.plugin.flights().remove(this);
   }

   @Override
   void flushNow() {
      if (!this.done) {
         Player t = this.target();
         this.finish();
         if (t != null) {
            this.plugin.delivery().give(t, this.items, true, this.fullHands);
         } else {
            this.plugin.delivery().addPending(this.victimId, this.items);
         }
      }
   }
}
