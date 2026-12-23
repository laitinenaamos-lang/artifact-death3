package com.artifactdeath;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class Rituals {
   private final ArtifactDeathPlugin plugin;
   private final Map<UUID, Ritual> active = new ConcurrentHashMap<>();

   Rituals(ArtifactDeathPlugin plugin) {
      this.plugin = plugin;
   }

   Ritual get(Player p) {
      return this.active.get(p.getUniqueId());
   }

   boolean isFrozen(UUID id) {
      return this.active.containsKey(id);
   }

   void remove(UUID id) {
      this.active.remove(id);
   }

   void start(Player p, UUID creditId, boolean totem, boolean trident) {
      Artifacts art = this.plugin.artifacts();
      List<ItemStack> totems = (List<ItemStack>)(totem ? art.strip(p, true) : new ArrayList<>());
      List<ItemStack> tridents = (List<ItemStack>)(trident ? art.strip(p, false) : new ArrayList<>());
      if (!totems.isEmpty() || !tridents.isEmpty()) {
         Ritual r = new Ritual(this.plugin, p, creditId, this.plugin.fullHands(creditId), totems, tridents);
         this.active.put(p.getUniqueId(), r);
         r.begin();
      }
   }

   void finishAllNow() {
      for (Ritual r : new ArrayList<>(this.active.values())) {
         r.finishNow();
      }
   }
}
