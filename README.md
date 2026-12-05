# Range Practice

Range Practice is a client mod for Minecraft Java Edition 1.8.9. Gameplay modules target hostile mobs in private single-player and players in opted-in Pit multiplayer.

## Install

Use either of these Minecraft 1.8.9 profiles.

- [Forge 1.8.9](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.8.9.html) with Java 8.
- [Ornithe Fabric Generation 2](https://wiki.ornithemc.net/wiki/Installing_Ornithe) with Fabric Loader 0.19.5 or later, Java 25 or later, [ForgeCompat 1.1.9 for 1.8.9](https://modrinth.com/mod/forgecompat/version/igbGnrXf), and [Pylon](https://modrinth.com/mod/pylon).

Download the JAR from [GitHub Releases](https://github.com/sparklecatdev/range-practice/releases/latest) into that profile’s `mods` folder. Enter a world and press **Right Shift**.

## Pit multiplayer

- On your Pit server, press **Right Shift**, click **Enable in Client** at the bottom of the menu, and turn on **Pit Multiplayer**. The selected server is saved across restarts and profile changes. Enable the modules you want and close the menu to use them in game.
- AutoAura and Auto Clicker use regular melee attacks within three blocks. The PvP options under AutoAura apply to automated targeting, including Auto Clicker. They skip scoreboard teammates and picked players by default. Anti Bot can also require targets to appear in tab.
- AutoSoup uses the hotbar item. Multiplayer healing requires the server's instant-heal stew behavior.
- AutoStreak reads `KILL! on …` notices. Practice Stats shows recent `MAJOR EVENT!` and `MINOR EVENT!` announcements. The format must match your server's messages.
- Enable **Target HUD** in Render to see the health, armor, and distance reported by the client for the player under your crosshair.

### Pit setup

- Stand at the center and run `/pittools spawn` or `/pittools ring` to mark the area. Set the radius in the corresponding module.
- Set `/pittools lobby /play pit` using your server's lobby command. Use `/pittools follow PLAYER` for Lobby Follow or `/pittools party PLAYER1,PLAYER2` for Auto Party.
- Configure `/pittools macro MESSAGE` (also `macro2` and `macro3`) and bind the corresponding Chat Macro. Mod Chat forwards `/pittools modchat MESSAGE` through the server command set with `/pittools modchat-command /COMMAND`.
- Name Changer uses `/pittools alias NAME` and `/pittools rank`, `/pittools level`, or `/pittools prestige` with `CURRENT -> DISPLAY`. Custom Item Names uses `/pittools name DISPLAY` on a held item and supports `&` formatting.
- Autodenicker uses `/pittools denick NICK REAL` or a bulk lookup configured with `/pittools denick-command /COMMAND`. Scammer Alerts uses `/pittools scammers PLAYER1,PLAYER2`. Loot priorities, item tooltips, and timers use data exposed by the server. Middle-click an item to see owner history when its lore includes it.
- **VenomSwap** equips available diamond armor and a diamond sword or spade when the server reports that you've been venomed. **F6** restores the prior loadout. Aim at a player and press **F7** to lock automated targeting, or **F8** to pause or resume combat automation. These binds are in Minecraft's Controls menu.
- **Slot Lock** protects multiple hotbar slots. In **Drop Fix**, choose **Selected** and run `/pittools protect` while holding each mystic you want to protect. Items with identical names and enchants share protection when the server supplies no item ID.
- **Streak Info** shows progress toward the configured megastreak milestone and your best streak on the current server. `/pittools streaks` shows your last 10 completed streaks.
- Open **Pit Supporter: /events** with **Event List** enabled to load the upcoming events. **Proc Ticks** reads Perun and Venom timing from item lore and estimates progress from observed hits.
- **Bounty Hunters** requires `Bounty Hunter` tags in player names, tab names, or scoreboard teams. Custom servers can supply notices such as `MEGASTREAK! You activated Overdrive.`, `EVENT SCHEDULE: MAJOR Raffle in 10m`, and `[DAMAGE] Perun: +2 HP`. Event notices also accept `at` with an ISO 8601 timestamp.

## Controls

- Enable a group and its individual parts to use them. Click a part’s name to reveal its settings. The key button sets a hotkey and the lock freezes the module’s settings and toggle.
- Inventory Swap switches to a chosen hotbar slot with its hotkey and switches back on the next press. AutoPod can switch on a low-health threshold or on damage below it. AutoMisery and VenomSwap can wait until you're holding Attack or AutoAura has a target.
- Run `/autostreak` to set the notice interval, timeout, and HUD visibility. Keepsprint can block automated hits during a sprint jump and resume sprinting on landing. In private practice the guard also blocks manual hits on mobs. Anti Bot can filter practice mobs by ground contact and custom name.
- In Scripts, Simple mode selects the Middle Hotbar slot when a target appears. Advanced mode runs saved rules in response to a target, low health, or a kill. Reload Scripts reads the saved rules from `config/range-practice/settings.properties`.
- Enable Player List and Picked Players in Render. Aim at another player and press **P** to add or remove them from Picked Players. Rebind **P** in Minecraft's Controls menu.
- Use Profiles to save or restore your setup. In Edit HUD, drag widgets to move them or press **R** to reset their positions.
- Use **Ctrl+F** to search, **Tab** to change categories, **arrow keys** to select, **Enter** to toggle, and **Esc** to close.

## Build

With JDK 8, run `./gradlew setupDecompWorkspace build`. The JAR is under `build/libs/`.
