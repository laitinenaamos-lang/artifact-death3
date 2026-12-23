# ArtifactDeath 1.3.0

Build: push to GitHub (the workflow uploads the jar) or run `mvn package` with Java 21.
Install: replace the old ArtifactDeath jar. Keep TotemOfLife, NeptunesTrident and CombatSystem.

## Setup
1. `/givetotemframe`, `/givetridentframe` and place each frame.
2. `/setartifactwarppointtotem1` at the entrance, `...totem2` near the totem frame. Same for the trident.
3. Optional: beacons and displays. `/artifactcommands` lists everything.

## Test checklist
- Killer with no artifact gets it, as before.
- Killer with an artifact: it goes to the frame, green message, boss bar, portal locked.
- Victim with both, killer with none: killer keeps one, the other goes home.
- Portal while in combat: roar, lightning, 1 heart, 15 block knockback.
- Frame: right-click to take after the lock (only if you hold no artifact).
- Creative op left-click removes a frame.
- `/artifactbeaconremove` puts the blocks back.
