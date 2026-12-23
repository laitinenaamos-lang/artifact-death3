package com.artifactdeath;

import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.Particle.DustOptions;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Trident;
import org.bukkit.entity.AbstractArrow.PickupStatus;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay.ItemDisplayTransform;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class Fx {
   private Fx() {
   }

   static ItemDisplay spawn(Location loc, ItemStack item, Color glow, boolean billboard, float scale) {
      return (ItemDisplay)loc.getWorld().spawn(loc, ItemDisplay.class, d -> {
         d.setItemStack(item);
         d.setPersistent(false);
         d.setBillboard(billboard ? Billboard.CENTER : Billboard.FIXED);
         d.setItemDisplayTransform(ItemDisplayTransform.FIXED);
         d.setTeleportDuration(2);
         d.setViewRange(2.0F);
         d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
         if (glow != null) {
            d.setGlowing(true);
            d.setGlowColorOverride(glow);
         }
      });
   }

   static void pop(Location at) {
      at.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, at, 40, 0.3, 0.4, 0.3, 0.4);
      at.getWorld().playSound(at, Sound.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 1.0F, 1.0F);
   }

   static void trail(Location at, Color c) {
      at.getWorld().spawnParticle(Particle.DUST, at, 2, 0.05, 0.05, 0.05, 0.0, new DustOptions(c, 1.3F));
   }

   static float projYaw(Vector d) {
      return (float)Math.toDegrees(Math.atan2(d.getX(), d.getZ()));
   }

   static float projPitch(Vector d) {
      return (float)Math.toDegrees(Math.atan2(d.getY(), Math.hypot(d.getX(), d.getZ())));
   }

   static Trident spawnTrident(Location at, Vector facing) {
      Location l = at.clone();
      l.setYaw(projYaw(facing));
      l.setPitch(projPitch(facing));
      return (Trident)l.getWorld().spawn(l, Trident.class, tr -> {
         tr.setGravity(false);
         tr.setPickupStatus(PickupStatus.DISALLOWED);
         tr.setPersistent(false);
         tr.setInvulnerable(true);
      });
   }

   static void placeTrident(Trident tr, Location at, Vector facing) {
      if (tr.isValid()) {
         Location l = at.clone();
         l.setYaw(projYaw(facing));
         l.setPitch(projPitch(facing));
         tr.teleport(l);
         tr.setVelocity(facing.clone().multiply(0.02));
         tr.setSilent(!tr.isSilent());
      }
   }

   static void aura(Location center, double radius, Color color, int count) {
      ThreadLocalRandom r = ThreadLocalRandom.current();
      World w = center.getWorld();
      double fade = 3.0;
      double reach = radius + fade;

      for (int i = 0; i < count; i++) {
         double x;
         double y;
         double z;
         do {
            x = (r.nextDouble() * 2.0 - 1.0) * reach;
            y = (r.nextDouble() * 2.0 - 1.0) * reach;
            z = (r.nextDouble() * 2.0 - 1.0) * reach;
         } while (x * x + y * y + z * z > reach * reach);

         double d = Math.sqrt(x * x + y * y + z * z);
         double keep = d <= radius ? 1.0 : Math.max(0.0, 1.0 - (d - radius) / fade);
         if (!(r.nextDouble() > keep)) {
            float size = (float)(0.35 + 0.75 * keep);
            w.spawnParticle(Particle.DUST, center.getX() + x, center.getY() + y, center.getZ() + z, 1, 0.0, 0.0, 0.0, 0.0, new DustOptions(color, size));
         }
      }
   }
}
