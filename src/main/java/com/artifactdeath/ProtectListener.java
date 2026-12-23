package com.artifactdeath;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.block.SpongeAbsorbEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.StructureGrowEvent;

/** Nothing changes near an artifact beacon (ops excepted). Also guards the display's gold block. */
final class ProtectListener implements Listener {
   private final Beacons beacons;
   private final Displays displays;

   ProtectListener(Beacons beacons, Displays displays) {
      this.beacons = beacons;
      this.displays = displays;
   }

   /** For changes not made by an op. */
   private boolean locked(Block b) {
      return this.beacons.isProtected(b) || this.displays.isPedestal(b);
   }

   private void player(Player p, Block b, Cancellable e) {
      if (this.displays.isPedestal(b) || (p == null || !p.isOp()) && this.beacons.isProtected(b)) {
         e.setCancelled(true);
      }
   }

   private void world(Block b, Cancellable e) {
      if (this.locked(b)) {
         e.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onBreak(BlockBreakEvent e) {
      this.player(e.getPlayer(), e.getBlock(), e);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onPlace(BlockPlaceEvent e) {
      this.player(e.getPlayer(), e.getBlock(), e);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onEmpty(PlayerBucketEmptyEvent e) {
      this.player(e.getPlayer(), e.getBlock(), e);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onFill(PlayerBucketFillEvent e) {
      this.player(e.getPlayer(), e.getBlock(), e);
   }

   /** Tools that change a block without breaking or placing one. */
   @EventHandler(priority = EventPriority.HIGHEST)
   public void onTool(PlayerInteractEvent e) {
      if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null || e.getItem() == null) {
         return;
      }
      Material m = e.getItem().getType();
      String n = m.name();
      if ((n.endsWith("_AXE") || n.endsWith("_SHOVEL") || n.endsWith("_HOE") || m == Material.SHEARS
            || m == Material.BONE_MEAL) && !e.getPlayer().isOp() && this.locked(e.getClickedBlock())) {
         e.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onFlow(BlockFromToEvent e) {
      this.world(e.getToBlock(), e);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onExtend(BlockPistonExtendEvent e) {
      if (this.locked(e.getBlock().getRelative(e.getDirection()))
            || e.getBlocks().stream().anyMatch(b -> this.locked(b) || this.locked(b.getRelative(e.getDirection())))) {
         e.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onRetract(BlockPistonRetractEvent e) {
      if (e.getBlocks().stream().anyMatch(b -> this.locked(b) || this.locked(b.getRelative(e.getDirection())))) {
         e.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onEntityExplode(EntityExplodeEvent e) {
      e.blockList().removeIf(this::locked);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onBlockExplode(BlockExplodeEvent e) {
      e.blockList().removeIf(this::locked);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onEntityChange(EntityChangeBlockEvent e) {
      if (e.getEntity() instanceof Player p) {
         this.player(p, e.getBlock(), e);
      } else {
         this.world(e.getBlock(), e);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onEntityForm(EntityBlockFormEvent e) {
      this.world(e.getBlock(), e);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onBurn(BlockBurnEvent e) {
      this.world(e.getBlock(), e);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onIgnite(BlockIgniteEvent e) {
      this.player(e.getPlayer(), e.getBlock(), e);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onSpread(BlockSpreadEvent e) {
      this.world(e.getBlock(), e);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onSponge(SpongeAbsorbEvent e) {
      if (e.getBlocks().stream().anyMatch(s -> this.locked(s.getBlock()))) {
         e.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onDispense(BlockDispenseEvent e) {
      if (e.getBlock().getBlockData() instanceof Directional d && this.locked(e.getBlock().getRelative(d.getFacing()))) {
         e.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onGrow(StructureGrowEvent e) {
      if (e.getPlayer() == null || !e.getPlayer().isOp()) {
         e.getBlocks().removeIf(s -> this.locked(s.getBlock()));
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onFertilize(BlockFertilizeEvent e) {
      if (e.getPlayer() == null || !e.getPlayer().isOp()) {
         e.getBlocks().removeIf(s -> this.locked(s.getBlock()));
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onEntityPlace(EntityPlaceEvent e) {
      this.player(e.getPlayer(), e.getBlock(), e);
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onHang(HangingPlaceEvent e) {
      this.player(e.getPlayer(), e.getEntity().getLocation().getBlock(), e);
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onUnhang(HangingBreakByEntityEvent e) {
      Entity by = e.getRemover();
      this.player(by instanceof Player p ? p : null, e.getEntity().getLocation().getBlock(), e);
   }
}
