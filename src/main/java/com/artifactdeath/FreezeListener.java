package com.artifactdeath;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

final class FreezeListener implements Listener {
   private final Rituals rituals;

   FreezeListener(Rituals rituals) {
      this.rituals = rituals;
   }

   private boolean frozen(Entity e) {
      return e instanceof Player p && this.rituals.isFrozen(p.getUniqueId());
   }

   private void block(Entity e, Cancellable c) {
      if (this.frozen(e)) {
         c.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onMove(PlayerMoveEvent e) {
      if (this.frozen(e.getPlayer())) {
         Location from = e.getFrom();
         Location to = e.getTo();
         if (to != null) {
            if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) {
               Location fixed = from.clone();
               fixed.setYaw(to.getYaw());
               fixed.setPitch(to.getPitch());
               e.setTo(fixed);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onChat(AsyncChatEvent e) {
      if (this.frozen(e.getPlayer())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onCommand(PlayerCommandPreprocessEvent e) {
      this.block(e.getPlayer(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onInteract(PlayerInteractEvent e) {
      this.block(e.getPlayer(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onInteractEntity(PlayerInteractEntityEvent e) {
      this.block(e.getPlayer(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onBreak(BlockBreakEvent e) {
      this.block(e.getPlayer(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onPlace(BlockPlaceEvent e) {
      this.block(e.getPlayer(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onBucketEmpty(PlayerBucketEmptyEvent e) {
      this.block(e.getPlayer(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onBucketFill(PlayerBucketFillEvent e) {
      this.block(e.getPlayer(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onDrop(PlayerDropItemEvent e) {
      this.block(e.getPlayer(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onSwap(PlayerSwapHandItemsEvent e) {
      this.block(e.getPlayer(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onHeld(PlayerItemHeldEvent e) {
      this.block(e.getPlayer(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onConsume(PlayerItemConsumeEvent e) {
      this.block(e.getPlayer(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onPickup(EntityPickupItemEvent e) {
      this.block(e.getEntity(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onGlide(EntityToggleGlideEvent e) {
      this.block(e.getEntity(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onShoot(EntityShootBowEvent e) {
      this.block(e.getEntity(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onInvClick(InventoryClickEvent e) {
      HumanEntity h = e.getWhoClicked();
      if (this.frozen(h)) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onInvOpen(InventoryOpenEvent e) {
      if (this.frozen(e.getPlayer())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onAttack(EntityDamageByEntityEvent e) {
      this.block(e.getDamager(), e);
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onLaunch(ProjectileLaunchEvent e) {
      if (e.getEntity().getShooter() instanceof Entity en) {
         this.block(en, e);
      }
   }
}
