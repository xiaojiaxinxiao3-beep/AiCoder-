AiCoder Assist for Minecraft 1.21.11 (jar + script, no exe)

How to use (Windows)
1. Keep AiCoderAssist.jar and AiCoderAssist.bat in the same folder.
2. Start Minecraft 1.21.11 from the official launcher, with no mods. Wait for the title screen or enter a world.
3. Double click AiCoderAssist.bat. The window says whether it got in.
4. Go back to the game and press Right Shift.

The .bat is plain text: open it in Notepad to see what it runs. It looks for the Java that the
game itself is using and starts the jar with it.

In the game
- Right Shift (or Insert) opens the menu and closes it again. In a world, a chat line
  "[AiCoder Assist] loaded" appears once when it is in: no such line means it did not get in.
- To change the menu key: STYLE in the top bar, then the last row "Menu Key": click it and press
  the key you want (Esc keeps the current one). Insert always opens the menu too, as a way back.
- Top bar: WINDOW / COLUMNS switch the layout, MOTION switches animations, STYLE opens the look settings, GAMES opens the games.
- STYLE: Skin = Aurora or Glass (liquid glass). With Glass you can set the two glass colours
  (red/green/blue sliders), the glass opacity, how dark the world behind is, and the background image.
- Background image: click "Image" for the next one, right click for the previous one, NONE = no image.
  Your own pictures: put PNG or JPG files in the folder "aicoder-assist-wallpapers" inside the game
  folder (it is created the first time you open STYLE), then click "Image" again.
- GAMES in the top bar swaps the module list for six small games: Drop, Trail, Sweep, Merge, Bounce
  and Dig (a side-view sandbox: A/D walk, W or Space jump, hold left click to dig, right click to
  place, 1-9 or the wheel to pick). P pauses, R restarts. Minecraft keeps running behind the menu.
- Columns layout: left click a module to switch it, right click for its settings.
  Window layout: click a module to select it, click its switch or right click to switch it.
- Every module has a "Chat Hints" switch at the top of its settings. Off: that module writes
  nothing to chat (no "what it did" or "why it could not" lines). On by default.
- Every module has a BIND section at the bottom of its settings: click Key and press a key
  (Esc or right click clears it), Mode is TOGGLE or HOLD.
- Telly Bridge (Utility): stand on the ground holding blocks in the hotbar, face the way the bridge
  should go and switch it on (give it a key in BIND). Straight north/south/east/west only.
  It stops when you press back or sneak, open a screen, run out of blocks or fall.
  "Bridge Mode" Telly is the ordinary telly: it sprints to the very edge, jumps, flies on facing
  forward, then turns round and fills in the blocks behind with a drag click ("Cps"), and turns
  forward again. The bridge is flat, with a second layer on top in places ("Top Blocks").
  "Bridge Mode" Telly Up is the same going up: every second jump turns round early, while you
  are still high, so the blocks go in one level up and you land on them. This needs "Turn Ticks"
  at 2; with slower turns it stays flat.
  "Bridge Mode" Speed is speed telly: it turns round the moment it is off the ground and every
  jump goes up a level. "Bumps" adds one block on top of the second block of every jump.
  Speed opens with a "4b": the first jump is flown forward at a sprint, then it turns round and
  puts four blocks in a straight line; the speed telly starts from the end of those.
  "Turn Ticks" is how long half a turn takes (Speed always takes 2). "Top Blocks" is how many
  blocks a jump puts on top of the bridge while it fills in (Telly and Telly Up).
  "Fill Back" (Telly Up) is how many blocks a jump goes back for behind where it took off:
  0 leaves the bridge thin, 6 makes it nearly solid, 2 is in between.
  "Turn Side" (Telly, Telly Up, Speed) is which way the camera turns round, Right or Left;
  it turns back the way it came.
  "Bridge Mode" Telly Replay plays back one round of a player's recording: where the camera
  points, which keys are down and when a block is clicked were read off the film frame by frame,
  and that table is repeated. A round is two jumps (one level, one up) and about a second. It has
  no settings of its own. Small corrections keep it going past the few rounds the film shows: the
  camera is nudged a few degrees onto the block face it is clicking and towards the middle of the
  bridge, and the table is put back in step each time the feet touch down.
  "Finish Jump": switching the module off while it bridges makes it turn forward and jump on
  first instead of stopping in mid-air; switch it off again to stop at once.
  "Max Pitch" is how far down the camera looks while turned round.
  It always turns right to look back and left to face forward again, and it presses the left
  and right keys by itself to stay on the middle of the bridge.
  The camera glides from one direction to the next. While Telly Bridge is on, moving your own
  mouse does nothing; it works again when the module stops.
  "Bridge Mode" Diagonal: backwards the whole way, back and one strafe key
  held ("Side" picks left or right), hopping, never sneaking. For this mode stand with your back
  to where the bridge should go: it turns the camera 45 degrees to the chosen side and keeps it
  there. There is no half turn. Press forward or sneak to stop.
- Mace Dive has a "Spear Mode": it dives on a firework with a spear held level, and on three ticks
  in a row the spear hits, the chestplate goes on and the mace hits. Needs a spear in the hotbar.
  Tested with Height 20 and Attack Range 1.99. Mace Dive also no longer loses its target when
  Height is more than the target Range.
- Spear Smash (Melee): when your spear hits someone while you are coming down from a height, it
  switches to the mace and hits again, then back to the spear. Wearing an elytra, it puts the
  chestplate from your hotbar on first.
  The mace hits from as far as the spear reaches (4.5 blocks): attack is pressed with the spear in
  hand and the mace is selected as the press goes through. Order is always spear, chestplate, mace.
- Wind Jump now throws the charge one tick before the jump key ("Throw Timing" -1), which measured
  about 11 blocks instead of about 9.
- Notifications (Utility): a small rectangle slides in from the left at the bottom left corner when
  someone within sight uses up a totem ("Steve pop 3 totem", counted per player) or dies (with the cause
  from the game's death message, e.g. "Steve was slain by Zombie"). A line along its bottom edge draws
  back to show how long it stays. It uses the menu's look (aurora or liquid glass) and plays a short
  chime: high for a totem, low for a death. Settings: totem-pops, deaths, self, mobs, duration,
  max-shown, bottom-offset, size, sound, volume. Off until you switch it on.
- Offhand Totem (Utility): when your off hand has no totem it opens the inventory, moves the mouse
  onto a totem, swaps it into the off hand and closes the inventory. "Delay" is the ticks between
  those steps. You see the inventory flash open while it works.
  Survival inventory only: in creative mode it says so and does nothing.
- Cart Bomb (Explosives): needs a Flame bow, arrows, a rail and a TNT minecart in the hotbar. Look at
  the top of a block a few blocks ahead and switch it on (give it a key in BIND): it half-draws the
  bow, aims so the slow arrow comes down on that spot, lets go, and in the same tick puts the rail
  and the cart there. The arrow lands on the cart and it explodes. One round per press.
  The blast is close to you and hurts you too. "Draw" is how many ticks the bow is drawn: 4 by
  default (reaches about 3.6 blocks), 3 is the least and reaches under 3. If a rail is already on
  that block the cart goes straight onto it.
- Settings are saved to aicoder-assist.properties in the game folder when the menu closes.

Notes
- For Minecraft Java 1.21.11: the plain game, or the game started with Fabric Loader. It must already be running.
  Not for Forge, NeoForge, Quilt or OptiFine. Fabric with other mods installed has not been tested.
- Nothing is hidden: the classes are named aicoder.assist.*, and Java prints its own warning that an
  agent was loaded. Servers may forbid these modules; that is between you and the server.

Important: one package per game session. If you ran the package for another game version first,
close Minecraft completely and start it again before running this one.

If it does not get in: everything the window shows is also saved as AiCoderAssist-log.txt in this
folder. The line starting with "Reason:" says why.

If it says "could not attach (java.lang.NoClassDefFoundError: com/sun/tools/attach/VirtualMachine)"
or "The game is running on a cut-down Java": the launcher runs the game on a Java that cannot attach
to a running program. This version looks for a full Java on the computer by itself and uses it. If
there is none, install a full JDK 21 (for example "Temurin 21 JDK" from adoptium.net, the .msi
installer) and run it again; the game itself can keep its own Java.

Axe Swap (Melee)
  When you left click someone while holding an axe, the axe's hit goes out as usual (an axe knocks a
  raised shield down). Then the module selects your mace, your sword, or the hotbar slot you set, and
  presses the attack key once more: two hits, one with each weapon. "Delay" is the ticks between the
  two (1 by default, 0 is the same tick). "Only When Blocking" follows up only on a raised shield.
  If the axe's hit was not blocked, the target is briefly immune and the second hit only counts for
  what it does beyond the axe's damage. Mace Swap leaves axe hits alone while this is on.

Lights (the fourth column in the menu): things that only draw, nothing that plays for you
  Jump Ring     A translucent frame (blocks, a circle or a square) spreads over the ground on each jump.
  Meteor Orbit  Small lights with tails circle you.
  Hit Wave      A ring spreads from whatever was under your crosshair when you pressed attack.
  Drag Trail    The item on your cursor in an inventory screen leaves a shooting-star tail.
  Totem Soul    A glass figure of a player rises and fades where their totem went off (a simple
                figure of boxes, not a copy of their pose).
  Sky Aurora    Curtains of aurora in the sky, in two colors; hides the clouds and can turn the
                sky itself a deep shade of the two colors, by day too.
  Color Haze    Colored mist at the far edge of the world, and drifting motes.
  Hit Box       The hitbox of what you hit shows as frosted glass in two colors and fades away
                (players only by default; it appears as the attack key goes down on a target).
  Mace Wave     In place of the dust of a mace smash: a wide ring spreads along the ground from
                under the target. No smash, no ring. The dust itself can be left out or kept.
  Place Shrink  A filled cube around each block you place shrinks into it and vanishes.
  Break Grow    A filled cube grows inside the block you are mining and pops when it breaks; also on
                blocks other players are mining. The game's own cracks stay (they cannot be hidden here).
  There is no color picker: each color is three sliders (red, green, blue).
  Compared with the Meteor addon these come from: the game's own fog color is not changed, and the
  game's own totem particles cannot be hidden.
