CART VOID (Fabric mod, Minecraft Java 26.3, client-side only)
==============================================================

What it does
  When a TNT minecart explodes near you, the crater (floor, walls, corners) gets a flat black
  "void" with a slow ripple. It fades in from top to bottom after the smoke clears, stays, then
  fades out from top to bottom. Only you see it. Nothing is installed on the server.

What you need
  - JDK 25 (to build)
  - Fabric Loader 0.19.5 or newer
  - Fabric API for 26.3 (a normal mod, goes in your mods folder next to this one)

Build the .jar
  1. Open a terminal in this folder.
  2. Windows:  gradlew.bat build        Mac/Linux:  ./gradlew build
  3. Your file is  build/libs/cartvoid-1.0.0.jar
  4. Copy it into your .minecraft/mods folder (the folder your Fabric profile uses).

Change anything, any time
  After the first launch the mod creates  config/cartvoid.properties  with every setting
  explained. Edit and save it while the game is running: it reloads by itself in about 2 seconds.
  Main settings:
    smokeClearSeconds + extraDelaySeconds   when the black starts (default 2 + 1 seconds)
    fadeInBlocksPerSecond                   fade-in speed top to bottom (default 14)
    fadeOutStartSeconds / fadeOutDurationSeconds   default 300 / 300 (starts at 5 min, takes 5 min)
    rippleSpeed, rippleFrequency, rippleAlphaDip, rippleGlow   the ripple look
  Set debugLog=true to see what the mod detects in logs/latest.log.

How detection works (no packets, no mixins)
  It remembers the solid blocks around every TNT minecart a few times per second. When a TNT
  minecart disappears, it compares that memory with the world a few ticks later. Solid blocks that
  turned into air are the crater. A cart that is just picked up destroys nothing, so nothing shows.
