BLOCK PHONE - Fabric 1.21.11, client side
NOT BUILT OR TESTED YET.

Build it (Windows):
  1. Install JDK 21 (adoptium.net, "Temurin 21").
  2. Unzip this folder and double-click BUILD.bat. The first run takes a while.
  3. Put build/libs/blockphone-fabric-1.21.11-1.0.0.jar (not the -sources one)
     and Fabric API in your mods folder. Fabric Loader 0.18.3 or newer.
  If the build fails, send Claude the file build-log.txt.
  Mac/Linux: run "sh gradlew build".

Controls:
  F              off hand, then main hand, then put away
  Right-click    open fullscreen
  Esc            back to the game, page keeps playing
  Sneak + F      normal item swap
  Sneak + right-click   normal use

The first game start downloads Chromium.
The browser is Rinku by Keksuccino (LGPL-2.1-or-later), a fork of MCEF by CinemaMod,
included unmodified: https://github.com/Keksuccino/Rinku
