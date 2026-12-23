package com.artifactdeath;

import org.bukkit.configuration.file.FileConfiguration;

final class Cfg {
   final double freezeRise;
   final int riseTicks;
   final int auraCount;
   final int ripInterval;
   final int spinTicks;
   final int collapseTicks;
   final int hoverTicks;
   final double ripSpeed;
   final double radius;
   final double minRadius;
   final double maxOrbitSpeed;
   final double collapseMaxOmega;
   final double glideSpeed;
   final double glideMaxSeconds;
   final int pauseAfterTotem;
   final int tOut;
   final int tSpin;
   final int launchInterval;
   final int rainWait;
   final int rainPreRelease;
   final int rainInterval;
   final double spinStart;
   final double spinEnd;
   final double orbitRadius;
   final double launchSpeed;
   final double ceiling;
   final double rainHeight;
   final double rainSpread;
   final double rainSpeed;
   final double returnSpeed;
   final double thunderMultiplier;
   final int thunderRadius;
   final boolean autoChoose;
   final boolean fallbackAnimations;

   Cfg(FileConfiguration c) {
      this.freezeRise = Math.max(0.0, c.getDouble("freeze.rise-blocks", 1.5));
      this.riseTicks = Math.max(1, c.getInt("freeze.rise-ticks", 40));
      this.auraCount = Math.max(0, c.getInt("freeze.aura-particles-per-tick", 45));
      this.ripInterval = Math.max(1, c.getInt("totem.rip-interval-ticks", 20));
      this.ripSpeed = Math.max(0.1, c.getDouble("totem.rip-speed", 1.0));
      this.radius = Math.max(0.5, c.getDouble("totem.orbit-radius", 3.0));
      this.spinTicks = Math.max(1, c.getInt("totem.spin-up-ticks", 100));
      this.maxOrbitSpeed = Math.max(0.1, c.getDouble("totem.max-orbit-speed", 4.0));
      this.collapseTicks = Math.max(1, c.getInt("totem.collapse-ticks", 100));
      this.minRadius = Math.max(0.0, c.getDouble("totem.collapse-min-radius", 0.3));
      this.collapseMaxOmega = Math.max(0.1, c.getDouble("totem.collapse-max-omega", 18.0));
      this.hoverTicks = Math.max(0, c.getInt("totem.hover-ticks", 30));
      this.glideSpeed = Math.max(0.1, c.getDouble("totem.glide-speed", 2.0));
      this.glideMaxSeconds = Math.max(1.0, c.getDouble("totem.glide-max-seconds", 30.0));
      this.pauseAfterTotem = Math.max(0, c.getInt("trident.pause-after-totem-ticks", 30));
      this.tOut = Math.max(1, c.getInt("trident.out-ticks", 20));
      this.tSpin = Math.max(1, c.getInt("trident.spin-ticks", 80));
      this.spinStart = c.getDouble("trident.spin-start-degrees", 6.0);
      this.spinEnd = c.getDouble("trident.spin-end-degrees", 72.0);
      this.orbitRadius = Math.max(0.3, c.getDouble("trident.orbit-radius", 1.5));
      this.launchInterval = Math.max(1, c.getInt("trident.launch-interval-ticks", 10));
      this.launchSpeed = Math.max(0.1, c.getDouble("trident.launch-speed", 2.5));
      this.ceiling = Math.max(5.0, c.getDouble("trident.ceiling-blocks", 55.0));
      this.rainWait = Math.max(0, c.getInt("trident.rain-wait-ticks", 60));
      this.rainHeight = Math.max(5.0, c.getDouble("trident.rain-height", 50.0));
      this.rainSpread = Math.max(0.0, c.getDouble("trident.rain-spread", 0.8));
      this.rainPreRelease = Math.max(0, c.getInt("trident.rain-pre-release-ticks", 20));
      this.rainInterval = Math.max(1, c.getInt("trident.rain-interval-ticks", 10));
      this.rainSpeed = Math.max(0.1, c.getDouble("trident.rain-speed", 2.5));
      this.returnSpeed = Math.max(0.1, c.getDouble("trident.return-speed", 2.5));
      this.thunderMultiplier = Math.max(1.0, c.getDouble("thunder.frequency-multiplier", 10.0));
      this.thunderRadius = Math.max(1, c.getInt("thunder.radius-chunks", 6));
      this.autoChoose = c.getBoolean("auto-choose-trident-receiver", true);
      this.fallbackAnimations = c.getBoolean("fallback-use-animations", true);
   }
}
