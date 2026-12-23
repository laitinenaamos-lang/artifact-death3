package com.artifactdeath;

import java.util.List;
import java.util.UUID;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

final class TotemFlight extends Flight {
   private final ArtifactDeathPlugin plugin;
   private final UUID victimId;
   private final UUID creditId;
   private final UUID fullHands;
   private final List<ItemStack> items;
   private final Location pos;
   private ItemDisplay display;
   private UUID targetId;
   private int age = 0;
   private boolean done = false;

   TotemFlight(ArtifactDeathPlugin plugin, UUID victimId, UUID creditId, UUID fullHands, List<ItemStack> items, ItemDisplay existing, Location deathCenter) {
      this.plugin = plugin;
      this.victimId = victimId;
      this.creditId = creditId;
      this.fullHands = fullHands;
      this.items = items;
      this.pos = deathCenter.clone();
      this.display = existing != null ? existing : Fx.spawn(this.pos, items.get(0).clone(), Color.fromRGB(255, 215, 0), true, 1.0F);
   }

   void begin() {
      this.plugin.flights().add(this);
      this.runTaskTimer(this.plugin, 1L, 1L);
   }

   public void run() {
      if (!this.done) {
         if (this.display != null && this.display.isValid()) {
            this.age++;
            if (this.age <= this.plugin.cfg().hoverTicks) {
               Location bob = this.pos.clone().add(0.0, Math.sin(this.age * 0.25) * 0.08, 0.0);
               this.display.teleport(bob);
            } else {
               Player target = this.target();
               if (target == null) {
                  this.toVictim();
               } else if (!target.getWorld().equals(this.pos.getWorld())) {
                  this.handOver(target);
               } else {
                  Location goal = target.getLocation().add(0.0, 1.0, 0.0);
                  double dist = this.pos.distance(goal);
                  if (dist <= 0.7) {
                     this.handOver(target);
                  } else {
                     double perTick = Math.max(this.plugin.cfg().glideSpeed, dist / this.plugin.cfg().glideMaxSeconds) / 20.0;
                     Vector step = goal.toVector().subtract(this.pos.toVector()).normalize().multiply(Math.min(perTick, dist));
                     this.pos.add(step);
                     this.display.teleport(this.pos);
                     Fx.trail(this.pos, Color.fromRGB(255, 215, 0));
                  }
               }
            }
         } else {
            this.toVictim();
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

   private void handOver(Player target) {
      this.finish();
      target.getWorld().playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1.0F, 0.8F);
      this.plugin.delivery().give(target, this.items, true, this.fullHands);
   }

   private void toVictim() {
      this.finish();
      this.plugin.delivery().addPending(this.victimId, this.items);
   }

   private void finish() {
      this.done = true;
      this.cancel();
      if (this.display != null && this.display.isValid()) {
         this.display.remove();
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
