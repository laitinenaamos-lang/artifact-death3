package com.artifactdeath;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;

final class DeathListener implements Listener {
   private final ArtifactDeathPlugin plugin;

   DeathListener(ArtifactDeathPlugin plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onDamage(EntityDamageEvent e) {
      if (e.getEntity() instanceof Player p) {
         Ritual running = this.plugin.rituals().get(p);
         if (running != null) {
            if (!running.isFinishing()) {
               e.setDamage(0.0);
            }
         } else if (!e.isCancelled()) {
            if (!(e.getFinalDamage() < p.getHealth() + p.getAbsorptionAmount())) {
               if (!this.plugin.artifacts().holdsUsableTotem(p)) {
                  boolean totem = this.plugin.artifacts().hasTotem(p);
                  boolean trident = this.plugin.artifacts().hasTrident(p);
                  if (totem || trident) {
                     e.setDamage(0.0);
                     this.plugin.rituals().start(p, this.creditOf(e, p), totem, trident);
                  }
               }
            }
         }
      }
   }

   private UUID creditOf(EntityDamageEvent e, Player victim) {
      if (e instanceof EntityDamageByEntityEvent be) {
         Entity src = be.getDamager();
         if (src instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) {
            src = shooter;
         }

         if (src instanceof Tameable pet && pet.getOwner() instanceof Player owner) {
            src = owner;
         }

         if (src instanceof Player pl && !pl.equals(victim)) {
            return pl.getUniqueId();
         }
      }

      Player k = victim.getKiller();
      return k != null && !k.equals(victim) ? k.getUniqueId() : null;
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onDeath(PlayerDeathEvent e) {
      Player p = e.getEntity();
      Artifacts art = this.plugin.artifacts();
      List<ItemStack> fromDrops = new ArrayList<>();
      Iterator<ItemStack> it = e.getDrops().iterator();

      while (it.hasNext()) {
         ItemStack s = it.next();
         if (art.isTotem(s) || art.isTrident(s)) {
            fromDrops.add(s.clone());
            it.remove();
         }
      }

      List<ItemStack> totems = art.strip(p, true);
      List<ItemStack> tridents = art.strip(p, false);
      if (totems.isEmpty() && tridents.isEmpty() && !fromDrops.isEmpty()) {
         for (ItemStack s : fromDrops) {
            (art.isTotem(s) ? totems : tridents).add(s);
         }
      }

      if (!totems.isEmpty() || !tridents.isEmpty()) {
         UUID credit = p.getKiller() != null ? p.getKiller().getUniqueId() : null;
         Location center = p.getLocation().add(0.0, 1.0, 0.0);
         UUID fullHands = this.plugin.fullHands(credit);
         if (this.plugin.cfg().fallbackAnimations) {
            if (!totems.isEmpty()) {
               new TotemFlight(this.plugin, p.getUniqueId(), credit, fullHands, totems, null, center).begin();
            }

            if (!tridents.isEmpty()) {
               new TridentFlight(this.plugin, p.getUniqueId(), credit, fullHands, tridents, center).begin();
            }
         } else {
            Player target = this.plugin.delivery().resolve(p.getUniqueId(), credit, center);
            List<ItemStack> all = new ArrayList<>(totems);
            all.addAll(tridents);
            if (target != null) {
               this.plugin.delivery().give(target, all, true, fullHands);
            } else {
               this.plugin.delivery().addPending(p.getUniqueId(), all);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onQuit(PlayerQuitEvent e) {
      Ritual r = this.plugin.rituals().get(e.getPlayer());
      if (r != null) {
         r.finishNow();
      }
   }

   @EventHandler
   public void onRespawn(PlayerRespawnEvent e) {
      Player p = e.getPlayer();
      this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
         if (p.isOnline()) {
            this.plugin.delivery().deliverPending(p);
         }
      }, 2L);
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      Player p = e.getPlayer();
      this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
         if (p.isOnline() && !p.isDead()) {
            this.plugin.delivery().deliverPending(p);
         }
      }, 40L);
   }
}
