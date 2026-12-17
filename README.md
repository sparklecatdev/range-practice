# Range Practice

Range Practice is a client mod for Minecraft Java Edition 1.8.9 with gameplay modules for private single-player and multiplayer.

## Install

Use either of these Minecraft 1.8.9 profiles.

- [Forge 1.8.9](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.8.9.html) with Java 8.
- [Ornithe Fabric Generation 2](https://wiki.ornithemc.net/wiki/Installing_Ornithe) with Fabric Loader 0.19.5 or later, Java 25 or later, [ForgeCompat 1.1.9 for 1.8.9](https://modrinth.com/mod/forgecompat/version/igbGnrXf), and [Pylon](https://modrinth.com/mod/pylon).

Put the standalone Range Practice JAR in the profile's `mods` folder. Open it in a world with **Right Bracket** by default, or use your existing **Open Range Practice** binding in Minecraft Controls. [GitHub Releases](https://github.com/sparklecatdev/range-practice/releases/latest)

Range Practice includes its Foxtrot HUDs and Pit modules in the standalone JAR. OpenVape Linux runs separately. Open the HUD editor from the Range Practice menu or bind **Edit Range Practice HUD** in Minecraft Controls.

## Pit multiplayer

- Enabled modules run on every multiplayer server. Items, events and streaks still require matching game data. Check automatic chat and item use before joining another server.
- Open a module and set **Manual action** to run it once even with automation off. The regular key still controls automation. Press the gear action again to restore the earlier equipment. Venom cycles through defense before restoring. Care Package works inside its chest and Reconnect on the disconnect screen. Manual Quick Maths and Party use the latest eligible prompt within 12 seconds. Manual Scripts runs the first ready, enabled action.
- **Player → Right Clicker → Cake clicks** supports Off, Include cakes and Cakes only. Previously enabled Cake Clicker settings migrate on load.
- **Render → Feather Warning** pulses red when a Funky Feather is missing from your hotbar or needs putting away. The default requires equipped mystic armor. You can require a mystic sword or bow in the hotbar too, or select any gear. The warning follows Feather Swap’s Beast setting and waits for Uber 400.
- **AutoAura** uses the first available Aura of Protection when ready, then waits 1–120 seconds after each confirmed use (15 by default).
- Other Auto Use modules match named Pit consumables in the hotbar at the configured health thresholds. AutoEgg selects a ready First-Aid Egg once per low-health stretch for manual use. Enable **Pause during Beast** to suspend selection during the Beast major event. It returns to your previous slot after use, recovery, or a Beast pause, or leaves your selection in place if you switch slots yourself. The cooldown HUD estimates timers after the inventory reflects a use, and shows the time until the next Aura use. [Hypixel’s Tryhard Patch](https://hypixel.net/threads/the-pit-1-0-5-tryhard-patch.4667681/) · [Bonk Patch](https://hypixel.net/threads/the-pit-1-0-6-bonk-patch.4838497/)
- AutoStreak, Streak Info, streak history, kill-triggered scripts, and First-Aid Egg cooldown estimates read your streak from the sidebar or tab display when available. The displayed streak retains decimals. Whole-point increases feed kill-triggered actions. Practice Stats and Paparazzi use the sidebar's active event and remaining time when available. Chat notices remain a fallback.
- Enable **Target HUD** in Render to see the health, armor, and distance of the player under your crosshair or your recent opponent. **Combat linger** defaults to five seconds after the last attack or identifiable hit. Set it to zero to show only the aimed or manually locked player.
- **World → Anti Bot** filters players with version 2 UUIDs, as Foxtrot’s NameTags does, and players labeled `[NPC]` or `[Simulated]`. The bot filter applies to targeting, the Target HUD, and the player lists. You can also filter teammates by server team or name color. Use **Auto-Detect color** to read your name color, or turn it off and select **Your team color**. **Recolor visuals** applies team colors to the Target HUD and the player lists when **Teams by color** is on.
- **Render → Player ESP** outlines other players in white by default, alongside friends, enemies, and scoreboard teammates. Use each row’s toggle and the color swatches for **Friends**, **Enemies**, and **Other players** to customize the view. Anti Bot filters all four categories. **Non Highlighter → Bypass Anti Bot** applies only to Non Highlighter.

- **Low-life Highlight** marks equipped or stored mystics at or below the configured lives threshold in the hotbar and inventory.

### Pit setup

- Stand at the center and run `/pittools spawn` or `/pittools ring` to mark the area. Set the radius in the corresponding module.
- Set `/pittools lobby /play pit` or your server's lobby command, then use `/pittools follow PLAYER` with Lobby Follow. Use `/pittools party PLAYER1,PLAYER2` with Auto Party to accept invites from those players whenever you are free to join.
- Mod Chat forwards `/pittools modchat MESSAGE` through the server command set with `/pittools modchat-command /COMMAND`.
- Use `/pittools nick NAME` to show a different name locally or `/pittools nick hide` to show **Player**. Set a local rank, level, or prestige with `/pittools rank MVP++`, `/pittools level 120`, or `/pittools pres 30`. Prestige accepts Roman numerals and shows them in Pit displays. To change a value only when it matches the server display, use `CURRENT -> DISPLAY`. These commands enable **Name Changer** in Player, where you can switch the display changes off together.
- With **Custom Item Names** enabled, hold an item and run `/pittools name --color aqua Moon Blade`. Run `/pittools name --color` to pick a color in chat, or use an `&` color code in the name. Omit the name after `--color aqua` to recolor your current alias. Aliases show in the inventory tooltip and above the hotbar. Items use their server UUID when available, and otherwise match by item type, original name, and recognized enchants.
- To clear a setting, use `/pittools clear SETTING`, then click **Confirm** or run `/pittools confirm` within 20 seconds. Hold the item when requesting `/pittools clear name` or `/pittools clear protect`.
- Scammer Alerts uses `/pittools scammers PLAYER1,PLAYER2`. Item tooltips and timers use data exposed by the server. Middle-click an item to see owner history when its lore includes it.
- Aim at a player and press **F7** to lock automated targeting, or **F8** to pause or resume combat automation. These binds are in Minecraft's Controls menu.
- **Slot Lock** protects multiple hotbar slots. In **Drop Fix**, choose **Selected** and run `/pittools protect` while holding each mystic you want to protect. Items with identical names and enchants share protection when the server supplies no item ID.
- **Streak Info** shows your streak, bounty, megastreak progress, and best streak when the server provides the data. The Target HUD shows a bounty when a player's name, team suffix, or tab entry supplies one. `/pittools streaks` shows your last 10 completed streaks.
- **Proc Ticks** reads Perun and Venom cadence from the equipped item and estimates progress from observed hits.
- Paparazzi Helper uses a server's end countdown when available. On PitClassic, it estimates the end of Rage Pit and Beast from their start notices.
- **Bounty Hunters** requires `Bounty Hunter` tags in player names, tab names, or scoreboard teams. Custom servers can supply notices such as `MEGASTREAK! You activated Overdrive.`, `EVENT SCHEDULE: MAJOR Raffle in 10m`, and `[DAMAGE] Perun: +2 HP`. Event notices also accept `at` with an ISO 8601 timestamp.

## Controls

- The menu opens on **Enabled**. Use the sidebar to browse categories or **All modules**, or press **Ctrl+F** to search. Click a module row for its settings and add it to **Favorites** for quick access. The Outfit and Material Icons licenses are included in `assets/rangepractice/ui` inside the JAR.
- Under **Settings → Appearance**, choose the window size, an accent preset or a custom color, and whether module lists show descriptions. The accent applies to the menu and HUD widgets using the Default accent. Use the color picker or enter a six-digit hex code. Appearance and favorites are shared across profiles. **GUI font** switches between Outfit and Minecraft for menus, editors, and HUD widgets using the Appearance font. Adjust panel opacity, screen dimming, and all HUD backgrounds independently. Each slider has a Clear and Restore button.
- Change a module’s state from the list or from its settings. A part marked Paused waits for its parent group to be turned on. Each part has its own page for options, keybind and lock.
- Inventory Swap exchanges the selected hotbar item with the item in the same column of the configured inventory row. It defaults to the bottom row. With the inventory open, hover a slot and press the hotkey to swap it with the hotbar slot directly below it.
- Set **Swap delay (ticks)** on each swap module. The range is 0–40 ticks, or up to two seconds at 20 ticks per second. Zero adds no delay. Automatic swaps wait while their trigger stays valid. **Swap speed (ticks per step)** controls the interval between pickup and placement clicks, including when restoring gear. For number-key swaps, it sets the minimum wait after the click. Start with **Default**, which adjusts inventory click timing to your ping.
- In Pit, **Combat → Auto Pod** and **Auto Phoenix** equip leggings at their switch thresholds. **Restore at** sets the health to restore your previous leggings. Set it above **Switch at** to keep the leggings equipped while healing between the two thresholds. Recognized activations also trigger restoration. Auto Phoenix takes priority when both qualify. AutoMisery equips Misery leggings against opponents wearing leather leggings.
- Health thresholds use a percentage of your current maximum health. For example, 40% is 4.8 hearts with a 12-heart cap and 8 hearts with a 20-heart cap. Absorption is tracked separately.
- **Player → Feather Swap** uses the bottom-right inventory slot directly above hotbar slot 9. Put a Funky Feather there and the module puts it in slot 9 until your scoreboard, tab list, or personal activation notice shows an active megastreak, then swaps the two slots back.
- Turn on **Put feather away during Beast** to stow the feather for the event. On Uberstreak, Feather Swap waits for the 400 milestone.
- Gear swaps and refills use the inventory's normal pickup, placement, and number-key actions. Range Practice briefly opens the survival inventory when needed. Inventory keys, mouse gestures, and Inventory Fill wait until the swap settles. An inventory you opened yourself stays open.
- Automatic consumable use and bow draw and release use Minecraft's **Use Item** binding.
- Run `/autostreak` to set the notice interval, timeout, and HUD visibility.
- Enable Scripts from its sidebar page. Simple mode selects the Middle Hotbar slot when a target appears. Advanced mode runs saved rules in response to a target, low health, or a kill. Set the low-health threshold in Script settings. Reload Scripts reads the saved rules from `config/range-practice/settings.properties`.
- Enable Player List and Picked Players in Render. Aim at another player and press **P** to add or remove them from Picked Players. Rebind **P** in Minecraft's Controls menu.
- The live HUD hides empty lists and widgets with nothing to report. **Edit HUD** keeps enabled widgets available for positioning, including widgets that are currently empty. Pit-only widgets appear on your configured Pit server. In **Edit HUD**, drag widgets to move them. Select a widget to change its size, background opacity, accent, or which borders, icons, and titles it shows. Set **Background** to 0% for transparent HUD elements. In **Target HUD**, use **Parts** to choose which readouts and bars appear and adjust the avatar frame opacity. Drag the selected widget’s corner handle to resize it on the preview. **Reset widget** restores its defaults. Open **Widgets → Reset all** to reset every layout. Each widget can use the Appearance font, Minecraft, or Outfit. Turn off **Show in game** to hide the widget and use **Widgets** to select it again. Choose **Default** to follow the app accent or pick a preset or custom color for that widget. Profiles save each widget’s layout and appearance.
- Use **Hide from menu** in a module’s settings to tuck it away and **Show hidden** in the list to find it again.
- Press **Tab** to complete player names in `/pittools friend`, `enemy`, `follow`, `party`, and `scammers`. Party and scammers also support completion after a comma. Use `/pittools enemy add NAME REASON` to save an optional note and `/pittools enemy list` to read it. Use `/pittools macro MESSAGE`, `macro2`, or `macro3` to set a hotkey message, then enable the corresponding Chat Macro module and bind a key. Use `/pittools ring` to mark the center for **Incoming Damage**.
- Darks List adds a green **V** beside **DARKS** for Combo: Venom. **W-Tap → Respect Anti Bot** defaults to On. Auto Clicker uses its own item and target filters.
- Use **Hide from HUD** in a module's settings to remove its entry from **Active Modules** while it runs. **Show in HUD** brings the entry back. In the HUD editor, open **Modules** or choose **Active Modules → Entries** to manage the main menu and HUD list columns independently. Profiles save these preferences.
- **Settings → Updates** checks the latest stable GitHub release. Automatic checks run once at launch and can be turned off. Use **Check now** to check manually and **View on GitHub** to open an available release.
- Use the mouse wheel or the scrollbar to browse. **Ctrl+F** focuses search, **Tab** changes categories, **Up/Down** selects a module, **Enter** opens settings, and **Space** toggles the selected module. **Esc** goes back, clears search or closes the menu.

## Build

With JDK 8, run `./gradlew setupDecompWorkspace build`. The JAR is under `build/libs/`.
