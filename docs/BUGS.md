# Known bugs — Steve's Nightmare (2D Shooter)

Found by reading all of `src/com` on 2026-12-28. For how the pieces fit together see [ARCHITECTURE.md](ARCHITECTURE.md).

File references are relative to `src/com/`.

**How each bug was checked**

- **Probed** — reproduced by compiling the game and calling the real classes from a small headless test (no window).
- **Read** — follows directly from the code but was not executed. The game itself was not played end to end, so on-screen symptoms are inferred.

| ID | Summary | Severity | Checked |
|---|---|---|---|
| B1 | Finishing the game throws an exception and freezes the window — **fixed** | High | Probed |
| B2 | Player death counts as a kill (+100 points, can advance the wave) — **fixed** | High | Probed |
| B3 | Bullet cap deletes every other bullet instead of capping — **fixed** | High | Probed |
| B4 | Mouse aim ignores the camera, so shots go the wrong way — **fixed** | High | Probed |
| B5 | Try Again does not reset the run properly — **fixed** | High | Probed |
| B6 | Boss is cleared and respawned with the zombie waves; never has to be killed — **fixed** | High | Probed |
| B7 | Vertical position is truncated every tick ("floaty" movement) — **fixed** | Medium | Probed |
| B8 | Collision snap-out uses the entity's size instead of the tile's — **fixed** | Medium | Probed |
| B9 | Boss is invisible while walking right — **fixed** | Medium | Probed |
| B10 | Player is not moved to the spawn point on level change — **fixed** | Medium | Probed |
| B11 | Enemies spawn at fixed coordinates, sometimes inside tiles — **fixed** | Medium | Probed |
| B12 | Zombie standing exactly on the player becomes `NaN` — **fixed** | Low | Probed |
| B13 | Game thread starts before the constructor finishes | Low | Read |
| B14 | Render loop is uncapped; animation speed depends on frame rate — **fixed** | Medium | Probed |
| B15 | Player can jump off walls and stalls on right-hand walls — **fixed** | Low | Probed |
| B16 | Input edge cases (key release, Esc, clicks in menus) | Low | Read |
| B17 | Boss bullets kill zombies and score for the player — **fixed** | Low | Probed |
| B18 | Smaller logic slips — **fixed** | Low | Probed |
| B19 | Dead and broken unused code — **fixed** | Low | Probed |
| B20 | Repository hygiene — **fixed**, except the size of `.git` history | Low | Checked |
| B21 | Enemies cannot route to the player (ledge camping, floating) — **fixed** | Medium | Probed |
| B22 | Shots do not follow the cursor: Space fires flat, a held click keeps its first angle — **fixed** | Medium | Probed |
| B23 | On level 3 the player can walk off the left of the map and never get back — **fixed** | High | Probed |
| B24 | Jump and walk input: mid-air jump after a ledge, hover, slow-fall, stuck jump sprite, keys act while paused — **fixed** | Medium | Probed |

---

## High

### B1 — Finishing the game throws an exception and freezes the window

**Status: fixed on 2026-12-28 (uncommitted).** The throw is gone. After level 3's third wave the boss fight starts (see B6), and killing the boss switches to a new `STATE.Win`, drawn by `Menu` as "You Win!" with the score, Play Again and Quit. The description below is the original report.

`game/Main.java:387`

After the third wave of level 3, `tick()` does `throw new IllegalStateException("end of game")`. Nothing catches it, so the game thread dies. The window stays open showing the last frame and stops responding to everything except the close button. There is no win screen or `STATE` for winning.

**Fix:** add a `Win` state, set it here instead of throwing, and render a screen for it in `Menu`.

### B2 — Player death counts as a kill

**Status: fixed on 2026-12-29 (uncommitted).** `Handler.kill` skips the kill count and points when the object is the player, and `Main.tick()` now switches to `STATE.End` and returns as soon as health is at or below 0, so the death tick cannot finish a wave or win the boss fight. Escape only pauses from `STATE.Game` (it used to open the pause menu from Game Over and Win, and Resume re-entered the finished run), and `resetGame()` also clears held keys and the player's static movement flags. Checked with a headless probe: dying one kill short of a wave on level 2 gave Game Over with kills, points, wave and level unchanged; dying on the tick the boss dies gave Game Over, not Win. Not played by hand. The description below is the original report.

`entity/Player.java:270`, `input/Handler.java:119`

When health reaches 0, `Player.tick` calls `handler.kill(this)`. `kill` is the enemy-death path: it removes the object, increments `killCount`, and adds 100 points. Probe result: `killCount=1 points=100`, player removed from the world.

Consequences: the final score is 100 too high, and if the player was one kill short of finishing a wave, dying completes it (spawning the next wave, possibly changing level) on the way to the Game Over screen.

**Fix:** use `handler.removeObject(this)` for the player, or just set `STATE.End` and leave the player in the list.

### B3 — Bullet cap deletes every other bullet

**Status: fixed on 2026-12-30 (uncommitted).** The broken cap was already gone (replaced on 2026-12-28 by `Handler.canShoot()`, which allows 5 live player bullets), but bullets still never expired, so five shots into open air used up the allowance for good. Now:

- `Bullet` has a lifetime: 100 ticks (about 500 px) for the player, 200 ticks for `BulletBoss`. It removes itself in `tick` when the lifetime runs out or it touches a tile. The old `collisionWithBlock` checked every bullet against every tile once per bullet; each bullet now checks only itself.
- `Handler.tick` loops over snapshots of the lists, so a bullet or zombie removing itself no longer makes the next one miss a tick. The unused `limitBullets` is deleted.
- The bullet's hitbox sat 20 px left of and 25 px above the bullet that is drawn. The shot now starts centred on the player and the sprite is drawn over the hitbox.
- `Bullet` no longer declares its own `velX`, `velY` and `id` on top of the ones in `GameObject`.

Probe results, before → after: a shot in open air flew forever → gone after 100 ticks and 495 px; five taps upward then a sixth 10 s later: blocked → fires; holding fire for 10 s: 5 shots → 30; a bullet next in the list to one that hit a wall moved 0 px that tick → 5 px; drawn bullet vs hitbox centre off by (20.5, 25) → (−0.5, 0). Not checked by playing. The description below is the original report.

`input/Handler.java:130-136`, called from `render` at `:71`

```java
if (bullet.size() > 10) {
    for (int i = 0; i < bullet.size(); i++)
        bullet.remove(i);
}
```

Removing index `i` while incrementing `i` skips the element that slides into the gap. Probe result: 11 bullets in, 5 left. In play, firing the 11th bullet makes about half of the bullets on screen vanish, including the boss's. It also runs from `render`, once per bullet per frame.

Separately, bullets never expire by distance or time, so this cap is the only thing that removes shots fired into open air.

**Fix:** give bullets a lifetime or range and remove them in `Bullet.tick`; if a cap is still wanted, remove the oldest (`bullet.remove(0)`) while over the limit, and do it in `tick`.

### B4 — Mouse aim ignores the camera

**Status: fixed on 2026-12-28 (uncommitted).** `MouseInput` now receives the camera and converts the click to world space, aims from the player's centre, and passes `float` velocities through `Player.pressTrigger` to `Bullet`. The unbraced `if` and the duplicate `facing` branches went away with the firing rework. Checked with a headless probe (player at world x = 2000; clicks right, left, up and diagonal of the player gave the matching velocities, for example `(3.54, -3.54)` for 45°). Not checked by playing. Re-checked on 2026-12-30 after the bullet changes: six click directions, all matching to two decimals. The description below is the original report.

`input/MouseInput.java:32-39`

The aim angle is computed from the mouse position in **window** coordinates and the player position in **world** coordinates. The camera keeps the player at the centre of the window, so the two only agree when the player's world position happens to equal the window centre. Everywhere else, clicks fire in an unrelated direction.

Related problems in the same method:

- The velocity components are cast to `int` (`:50`, `:57`), so the 360° aim collapses to a handful of directions and speeds (for example a 45° shot becomes `(3, 3)`, a shallow one `(4, 0)`).
- `if (handler.bullet.size() < 6)` has no braces (`:47`, `:54`), so it only guards `Player.still = true`. The intended limit of 6 bullets is not applied.
- The `facing == 1` and `facing == 0` branches are identical.
- The origin is the player's top-left corner, not the centre or the gun.

**Fix:** convert the mouse point to world space first (`mx - cam.getX()`, `my - cam.getY()`), store bullet velocity as `float`, and add the braces.

### B5 — Try Again does not reset the run

**Status: fixed on 2026-12-28 (uncommitted).** `Main.resetGame()` resets every counter, clears objects and bullets, reloads level 1, moves the player to the spawn point and spawns wave 1; Try Again in `Menu` now just calls it. Checked by starting the game, simulating a death on level 2 and calling `resetGame()`: the state afterwards matched a fresh start (170 tiles, 20 zombies, player at (102, 108), all counters back to their starting values). The button itself was not clicked. `Handler.clearAll()`, `getII()` and `getJJ()` are now unused. The description below is the original report.

`gui/Menu.java:86-101`

Try Again resets `levelCount`, `points`, health, and the player position, then spawns a wave. It does **not**:

- reload the tiles — after dying on level 2 or 3 you restart "level 1" standing in the old level's map, at level 1's spawn coordinates;
- reset `Main.enemyCount` (waves stay at the size you died on), `Main.waveCount`, or `Handler.killCount`;
- clear leftover bullets.

**Fix:** add one `resetGame()` on `Main` that resets every counter, clears all three lists, re-adds the player, calls `changeLevel()`, and spawns wave 1; call it from here.

### B6 — The boss never has to be killed

**Status: fixed on 2026-12-28 (uncommitted).** `makeWave` no longer spawns the boss. The three copied wave blocks in `Main.tick()` are one block; when level 3's third wave is cleared it removes the zombies and bullets, calls `Handler.spawnBoss()` once (arena floor, x = 2800) and sets `Main.bossFight`. No waves run during the fight, and it ends in `STATE.Win` when no boss is left. The boss also got a 1.5-second fire delay (it used to fire every tick), a health bar, bullets that leave from the side it faces, and `points += 10000` instead of overwriting the score. Checked by running the game and jumping to the end of level 3: zombies cleared, one boss, a shot every 90 ticks, dead on the tenth hit, Win state, 10100 points, clean reset. Not played by hand. The first-wave-without-a-boss and extra-zombies notes below are the original report.

`game/Main.java:353-390`, `input/Handler.java:81-89`

Wave completion only looks at `killCount >= enemyCount`. On level 3:

- The boss is spawned by `makeWave` when `levelCount == 2`. The wave that opens level 3 is created one line **before** `levelCount` is incremented, so the first wave of level 3 has no boss.
- When enough zombies die, `clearEnemies()` removes the boss too, and the next wave spawns a fresh one at full health.
- After the third wave the game ends (B1) whether or not a boss was ever damaged.

Also, each wave spawns `2 × enemyCount` zombies but needs only `enemyCount` kills; the survivors are deleted when the wave ends.

**Fix:** spawn the boss once, after the level-3 tiles load, exclude it from `clearEnemies`, and make "boss dead" the win condition. Decide whether a wave should need all its zombies killed.

---

## Medium

### B7 — Vertical position is truncated every tick

**Status: fixed on 2026-12-29 (uncommitted).** `Player`, `Zombie` and `Boss` now call `GameObject.clampToLevel()`, which clamps `y` without the cast to `Handler.levelHeight - height`. `levelHeight` is the bottom edge of the lowest tile loaded (864 for all three levels); the image height cannot be used because the PNGs are 64×64 with the map in the top 16 rows. Jumps used to gain a rounded-up pixel every rising tick, so jump strengths were raised to keep the same reach: player −7 → −7.5 (280 px before, 285 px now), zombie and boss −5 → −5.5 (150 px before, 154 px now). `Camera` follows the player's drawn pixel so a fractional `y` cannot shake the view. Probe: a fall from rest now reads `100.0 100.1 100.3 100.6 101.0 ...`; a player jump is 75 ticks up and 77 down (was 70 and 81); a standing player stays on the same pixel for 300 ticks. Not played by hand. The description below is the original report.

`entity/Player.java:122`, `entity/Zombie.java:72`, `entity/Boss.java:82`

```java
y = Main.clamp((int) y, 0, Main.HEIGHT - 53);
```

The `(int)` cast throws away the fractional part of `y` on every tick, not just when clamping. Since gravity adds 0.1 per tick:

- Walking off a ledge, nothing happens for 10 ticks, then the fall proceeds at `floor(velY)` px/tick. Probe: y = `100` for ten ticks, then `101, 102, 103, ...`.
- Upward motion rounds the other way: a step of −0.9 moves a full pixel. Jumps therefore rise faster than they fall.

This is very likely the "strange floating pathing" noted in the latest commit message, since zombies use the same line.

The clamp itself also hard-codes the world height to the window height (800), which only works because all three levels are 16 tiles tall.

**Fix:** clamp without the cast (`y = Main.clamp(y, 0, max)`), and derive `max` from the level height.

### B8 — Collision snap-out uses the entity's size instead of the tile's

`entity/Player.java:215,248`, `entity/Zombie.java:107,141`, `entity/Boss.java:124,156`

Hitting a tile from the right or from below should place the entity at `tile.x + tile.width` or `tile.y + tile.height`. The code uses the entity's own dimensions:

- left side: `x = tile.x + (width - 12)`
- top (ceiling): `y = tile.y + height` (player) or `tile.y + height / 1.125` (zombie, boss)

For the 64-px player and zombie against 51×54 tiles this is off by only 1–10 px, which is why it looks right. For the 192-px boss it is not: probe result, a boss touching a wall on its left at x = 48 is moved to x = 180, a 129 px teleport; a ceiling hit moves it about 117 px down.

**Status: fixed on 2026-12-29 (uncommitted).** The four `collide*` methods are gone from `Player`, `Zombie` and `Boss`; one `GameObject.collideWithTiles()` does the edge tests and places the object flush against the tile (`tile.x + tile.width`, `tile.y + tile.height`). Each class keeps its own reactions in `onTileTouch`, `onFloor`, `onCeiling` and `onWall`. Zombies and the boss now move first and collide second, so they are not drawn inside a tile. Two things were kept on purpose: the player's wall jump and right-hand wall stall (B15), and the zombie's hop when it hits a wall. One thing changed: a zombie hitting a ceiling now gets `velY = 1` like the player and boss, where it used to get `velY += 1`. Probe, 3 px into a lone tile: player and zombie against a wall went to 1 px past the face before and exactly to the face now; under a ceiling the player went 10 px too low and the zombie 3 px, now exactly to the underside. Not played by hand.

**Fix:** use `tileRect.x + tileRect.width` and `tileRect.y + tileRect.height`. Better, move this into one shared method on `GameObject` — the four collide methods are copy-pasted three times and have already drifted apart.

### B9 — Boss is invisible while walking right

**Status: fixed on 2026-12-28 (uncommitted).** `Boss.render` now picks the walk or shooting sprite for whichever way it faces, and `shoot` is only true while the boss is level with the player. Checked on 2026-12-30 by drawing the boss into an off-screen image: facing left and right, each walking, standing and shooting, all six draw a full sprite (13,464 to 14,616 opaque pixels). Not checked on screen.

`entity/Boss.java:185-198`

In `render`, the `facing == 0` branch has an `else` that draws the walk animation. The `facing == 1` branch only draws when `still` or `shoot` is true, so a right-facing boss that has not fired yet draws nothing. Once it has fired, `shoot` is never reset to `false`, so it shows the shooting pose permanently. `shootCount` is never incremented.

**Fix:** mirror the left-facing branch, and reset `shoot` when the boss is not level with the player.

### B10 — Player is not moved to the spawn point on level change

**Status: fixed on 2026-12-30 (uncommitted).** All three level images already had the grey spawn pixel at column 2, row 2; `Handler.LoadImageLevel` now uses it on every load and zeroes the player's velocity, and `counterp` is gone. `Main.changeLevel()` also clears bullets left over from the old map and re-centres the camera, and on a level change the new map is loaded before the next wave is spawned. Probe: with the player parked at (1500, 600) when the last wave of a level ends, before they stayed at (1500, 650) on levels 2 and 3; now they are at the spawn (102, 108) with no velocity and no old bullets. The description below is the original report.

`input/Handler.java:183-191`

The grey spawn pixel is only honoured while `counterp == 1`, and `counterp` is decremented on the first load. On levels 2 and 3 the player stays at whatever coordinates they had when the last zombie died, which can be inside a tile of the new map. Only Try Again sets `counterp` back to 1.

**Fix:** reposition the player on every `LoadImageLevel`.

### B11 — Enemies spawn at fixed coordinates

**Status: fixed on 2026-12-30 (uncommitted), without spawn markers.** The level images were not changed. `Handler.standingSpots()` lists every place where an enemy can stand: centred on top of a solid tile, touching no solid tile and no lava. `makeWave` picks from the spots between 400 and 1200 px from the player (falling back to any spot at least 400 px away, then any spot), with up to 15 px of sideways spread. `spawnBoss` takes the free spot nearest the middle of the arena, which is (2786, 564). The first wave is now spawned by the game thread after the first level load, not in `Main`'s constructor, because it needs the tiles. Probe, 300 zombies per level with the player in three places: before, 16 / 112 / 97 started inside a solid tile on levels 1 / 2 / 3 and nearly all started in mid-air; now none start inside a tile or lava, all stand on ground, none touch the player. Zombies now appear across the whole level (x up to about 2050 on levels 1–2, 3010 on level 3), not only in the left half. Lava still does not hurt zombies, so they wade through it when chasing. The description below is the original report.

`input/Handler.java:81-89`

Zombies spawn at random x in about 64–1100 and y = 616, regardless of the level. That band overlaps rows 11–12 of the maps, so some zombies start inside tiles (for example the stone blocks at columns 8–9 and 13 of level 2) and get shoved around by the collision code. On levels 2 and 3 the rest land on the lava floor, which does not affect them (only the player takes lava damage; lava is not solid, so they stand on the row beneath it).

The boss spawns at (2960, 616) with a height of 192, which puts its feet about 50 px inside the arena floor.

**Fix:** put spawn markers in the level images (another pixel colour), the same way the player spawn works.

### B14 — Render loop is uncapped; animation speed depends on frame rate

**Status: fixed on 2026-12-30 (uncommitted).**

- The loop in `Main.run()` draws one frame after each tick and then sleeps until the next tick is due. Measured over 5 s of the real loop on this machine: 1372 frames per second before, 60 now; the game thread used 11% of a core before, 4% now (so the "100% of a core" in the report did not hold here).
- `frames++` moved to the render path; the printed FPS is now the real frame count and is also kept in `Main.fps`.
- Animation moved out of `render`: `Player`, `Zombie` and `Boss` call `handlePhases()` from `tick`, and `Lava` works its frame out from the new `Handler.ticks` counter. 250 draws with no tick used to advance the animation and now change nothing.
- Speeds are now fixed constants (`TICKS_PER_FRAME`). Player, zombie and boss change frame every 4 ticks (15 per second), chosen to match the 13.8 per second this machine showed at 1372 fps. Lava used to change about 137 times per second here, which is faster than the screen; it is now every 6 ticks (10 per second), which is a guess at the intended look.
- `game/Sync.java` is still unused.

The description below is the original report.

`game/Main.java:305-335`

- `render()` runs as fast as the machine allows with no sleep, so one core sits at 100%.
- `frames++` is inside the tick loop (`:318`), so the printed "FPS" is the tick rate and always reads about 60.
- Animation counters advance in `render` (`handlePhases()` in `Player`, `Zombie`, `Boss`; `Lava.render`). Walk cycles advance every 100 rendered frames, so they run faster on faster machines.

**Fix:** count frames in the render path, sleep or sync to the display after rendering, and move animation counters into `tick`.

---

## Low

### B12 — Zombie standing exactly on the player becomes `NaN`

**Status: fixed on 2026-12-29 (uncommitted).** `Zombie` and `Boss` set `velX = 0` when the distance to the player is under 1. This was not rare: while `y` was a whole number (B7), a zombie on the player's floor closed in at exactly 1 px per tick and landed on the same `x`. Probe, 20 zombies chasing a player who stands still for 3000 ticks: before, every zombie that reached the player became `NaN` (20 of 20 on the floor); now none do and they stay on the player. The `y == Main.player.getX()` typo is still there. The description below is the original report.

`entity/Zombie.java:48`, `entity/Boss.java:49`

`velX = (-1 / distance) * diffX` is `-Infinity * 0 = NaN` when the zombie's position equals the player's. Probe result: `x = NaN` after two ticks. The zombie then never collides with or renders anywhere and cannot be shot, but still exists. It needs an exact float match, so it is rare.

On the next line, the "still" check compares `y` against the player's **X** (`y == Main.player.getX()`), and `still` is never set back to `false`.

**Fix:** skip the chase when `distance < 1`; fix the typo.

### B13 — Game thread starts before the constructor finishes

`game/Main.java:125-137`, `gui/Window.java:33`

`Window`'s constructor calls `main.start()`, so the game thread is running while `Main`'s constructor still has to create `hud` and `player`. The thread's `changeLevel()` calls `Main.player.setX(...)`. It works only because `init()` takes long enough loading images. Related:

- `Menu` is constructed with `hud` while it is still `null` (`:125` vs `:134`); the menu never uses it.
- `start()` sets `running = true` after `thread.start()`, and `running` is not `volatile`.
- `stop()` calls `thread.join()` from the game thread itself, which would wait forever; it is unreachable today because nothing sets `running` to `false`.
- `System.setProperty("sun.java2d.opengl", "true")` at `:479` runs after the window exists, which is too late to take effect.

**Fix:** finish constructing everything, then start the thread from `main()`.

### B15 — Player can jump off walls and stalls on right-hand walls

**Status: fixed on 2026-12-30 (uncommitted).** It had been deferred until the enemy pathfinding work (B21) was done. `Player` now sets `jump = 1` in `onFloor()`, so only landing on top of a tile allows a jump, and `Player.onWall()` no longer zeroes `velY`. The `onTileTouch()` hook in `GameObject` had no other user and is removed. Enemies do not use any of this, so the zombie and boss maps are unaffected.

Both behaviours were worse than the report below says. Probe on a flat floor with a wall on each side, sending W on every tick as a held key does, before → after:

- W held while pushing into a wall: climbed the whole 692 px wall on either side → one 285 px jump, the same as on open floor.
- One jump while pushing into the right-hand wall: peak 7.5 px → 285 px (the left-hand wall was already 285 px).
- Falling 592 px while pushing into the right-hand wall: never landed in 2000 ticks, the player hung in the air → 110 ticks, the same as in open air and against the left-hand wall.

Still true after the fix: jumping again after landing works, and a standing player stays on the same pixel for 300 ticks. Not played by hand.

Left as it was: after walking off a ledge the player can still start one jump in mid-air, because `jump` is only cleared by jumping or by hitting a ceiling. That was not part of this report.

`entity/Player.java:201,227`

- `jump = 1` is set on contact with any solid tile, including side contact, so the player can jump again while pressed against a wall in mid-air.
- `collideRight` zeroes `velY` as well as `velX`; `collideLeft` does not. Touching a wall on the right cancels a jump or pauses a fall.

**Fix:** grant the jump only in `collideBottom`; remove the stray `velY = 0`.

### B16 — Input edge cases

**Status: three items fixed.** On 2026-12-30, with B22: clicking a menu button no longer fires a bullet, and neither does Space on a menu screen. On 2026-12-31, with B24: releasing A or D no longer stops the player while the other is held, and releasing W no longer cancels a fall. The quit exit code and the Help text are open.

`input/KeyInput.java`

- Releasing A or D always sets `velX = 0` (`:141`, `:147`), so if you press the opposite direction before letting go of the first, the player stops.
- Releasing W in mid-air sets `velY = 0` (`:125`). That is a reasonable short-hop when rising, but it also cancels downward speed if W is released while falling.
- Space has no cooldown; holding it fires at the OS key-repeat rate.
- Esc opens the pause menu from any state, including the title and Game Over screens (`:105`). "Resume" from there starts the game.
- `MouseInput.mousePressed` is not state-aware, so clicking menu buttons also fires a bullet into the world.
- Quit paths call `System.exit(1)`, which reports failure to the shell.
- The Help screen only mentions WASD and mouse; Space (shoot), Esc (pause), and Q (quit) are undocumented.

### B17 — Boss bullets kill zombies and score for the player

**Status: fixed on 2026-12-30 (uncommitted).** `Zombie.collision()` skips `BulletBoss` and returns as soon as the zombie is killed, so one bullet is used up per kill and the others fly on. Probe, one zombie with bullets placed on it, before → after: one boss bullet: zombie dead, 1 kill, 100 points → zombie alive, no kill, bullet still flying; three player bullets: 2 kills, 200 points → 1 kill, 100 points, two bullets left; five player bullets: 3 kills, 300 points → 1 kill, 100 points, four bullets left. One and two player bullets gave 1 kill before and after. Not played by hand. The description below is the original report.

`entity/Zombie.java:75-84`

Zombies check every entry in the shared bullet list and do not skip `BulletBoss`, so the boss's shots kill zombies and credit the player with the kill and 100 points (probe: `killCount=1`).

In the same loop, the bullet is removed while iterating by index, so the next bullet is skipped. With three or more bullets overlapping one zombie in a single tick, `kill` runs twice and double-counts. Two bullets do not trigger it (probed).

**Fix:** `continue` on `BulletBoss`, and `return` right after `handler.kill(this)`.

### B18 — Smaller logic slips

**Status: fixed on 2026-12-30 (uncommitted).** Item by item, in the order of the list below:

- Unreachable branch: already gone with the `Main.tick` rework on 2026-12-28.
- Boss score: already `+=`. Probe: killing the boss with 500 points on the board gives 10,600.
- Boss fire rate and bullet side: already fixed (one shot every 90 ticks, from the side it faces; probe: 3 bullets in 300 ticks). New: touching the boss now hurts like touching a zombie (0.5 health per tick).
- Health-pack effect: `hasSpecialEffect`, `getEffect()` and the `tickCount` timer are removed; nothing used them. A health pack still restores full health.
- Missing braces, wrong sprite sheet: both were in code for `Bounds` tiles, which never existed. That code is removed (see B19).
- Draw order: `Handler.render` now draws tiles, then characters, then bullets. Before, a zombie standing in lava was almost entirely painted over.
- Bullet sprite vs hitbox, bullet tile check: fixed with B3.
- Font typo: the six `"arail"` are now `"arial"` (`"arail"` resolved to Dialog on this machine).
- Static `isDead`: now a per-object field. Probe: after one zombie is shot, another zombie's `isDead()` was `true` and is now `false`.
- Shadowed fields: `GameObject` no longer declares `walking`, `jumping`, `falling` or their accessors; nothing used them, and each class keeps its own.
- No music: `Main.init()` now loops `backMusic_01.wav`. Start the game with `-Dshooter.mute=true` to skip it. Checked with the gain turned all the way down: the 273 s clip opens and plays. Not listened to.
- Missing-resource handling: `SpriteSheet` and `MapLoader` now fail with `IllegalStateException: Missing image: <path>` in place of `IllegalArgumentException: input == null!`.

The description below is the original report.

- **Unreachable branch** — `game/Main.java:392`: the `else if (gameState == Menu || End)` is attached to the kill-count `if` inside the `STATE.Game` block, so it can never be true. Harmless today because `menu.tick()` is empty.
- **Boss score overwrites** — `entity/Boss.java:95`: `handler.points = 10000` replaces the score rather than adding to it (then `kill` adds 100).
- **Boss fire rate** — `entity/Boss.java:67-79`: one bullet per tick (60 per second, 25 damage each) for as long as the feet-level test holds. Because of B7 both y values are whole numbers, so standing on the same floor as the boss is fatal within a few ticks unless B3 happens to delete the bullets. Boss bullets spawn at the boss's left edge regardless of direction. Touching the boss does no damage.
- **Health-pack effect** — `entity/Player.java:174-187`: `hasSpecialEffect` is set on pickup and never cleared (the `tickCount == 500` check only runs at the instant of pickup). Nothing reads it.
- **Missing braces** — `entity/Player.java:189-193`: `collided = true` runs for every `ID.Bounds` tile, not just intersecting ones. Dormant, since `Bounds` tiles are never created.
- **Draw order** — `input/Handler.java:64-76`: tiles are drawn after objects and bullets, so tiles paint over characters where they overlap.
- **Bullet sprite vs hitbox** — the bullet image is 64×64 drawn at the bullet's top-left, but the hitbox is 20×15.
- **Bullet tile check is O(tiles × bullets) per bullet** — `entity/Bullet.java:37-46`: every bullet's tick re-checks every bullet against every tile.
- **Wrong sprite sheet** — `game/Main.java:256`: `BoundRSheet` loads `BoundsBottom.png` instead of `BoundsRight.png` (unused sprite).
- **Font typo** — `gui/Menu.java:172` and five more lines: `"arail"` falls back to the default font, so Help and Game Over text uses a different face from the title.
- **Static `isDead`** — `Zombie.isDead` and `Boss.isDead` are static, so one flag is shared by all zombies. Nothing reads it.
- **Shadowed fields** — `Player` and `Zombie` redeclare `jumping`/`falling`/`walking`, and `Bullet` redeclares `velX`/`velY`/`id`, hiding the `GameObject` fields. `GameObject.getVelX()` on a bullet returns 0.
- **No music** — `game/Main.java:252`: the 12 MB track is loaded into memory but `loop()` is commented out.
- **Missing-resource handling** — `SpriteSheet` and `MapLoader` only catch `IOException`; a wrong path gives an uncaught `IllegalArgumentException` from `ImageIO.read(null)`.

### B19 — Dead and broken unused code

**Status: fixed on 2026-12-30 (uncommitted).** Deleted from the working tree (all were tracked and unmodified, so `git checkout -- <path>` brings any of them back until the deletion is committed):

- `game/Sync.java`, `game/Save.java`, `entity/Bounds.java`, plus what only existed for `Bounds`: `ID.Bounds`, the `Bound*` sprites and sheets in `Main`, the `ID.Bounds` branch in `Player.collision` and `Player.collided`.
- The unused fields in the list below, plus `Handler.ii/jj`, `getII()`, `getJJ()`, `clearAll()`, `Main.mapCounter`, `Player.key`, and the unused `width`/`height` in `KeyInput` and `MouseInput`. `Zombie` and `Boss` constructors no longer take `isDead` and `main`.
- Resources: `res/Map.txt`, `Map1.txt`, `Tiles.txt`, `TileSet`, the four extensionless `Bounds*` files, `res/levels/level.png`, and `sounds/BackgroundM.wav`, `song.wav`, `backMusic.wav` and both `.pkf` files. `res/sounds` went from 68 MB to the one 12 MB track that is played.

Still unused and left alone: the four `res/blocks/Bounds*.png` images, `ID.Grass`, and `Menu`'s `handler`, `hud` and `r` fields. The game builds from the remaining 25 source files and every earlier probe still passes. The description below is the original report.

- `game/Sync.java` is LWJGL's frame limiter with `getTime()` changed to `System.nanoTime() * NANOS_IN_SECOND` (`:133`). That multiplies nanoseconds by 10⁹ and overflows `long`, so it would not work if the commented-out `Sync.sync(100)` call were restored.
- `game/Save.java` is an empty `Serializable` stub.
- `entity/Bounds.java`, `Main.grass`, `Handler.maps/readMapWidth/readMapHeight/bull/counter`, `KeyInput.tempPhase`, and the `main`/`player` fields on several classes are unused (the `main` references passed to `Zombie` and `Boss` are always `null`).
- Unused resources: `res/Map.txt`, `Map1.txt`, `Tiles.txt`, `TileSet`, `BoundsBottom/Left/Right/Top` (text), `res/levels/level.png`, and `sounds/BackgroundM.wav`, `song.wav`, `backMusic.wav`, `*.pkf`.

### B20 — Repository hygiene

**Status: fixed on 2026-12-30 (uncommitted), except the size of `.git`, which needs a history rewrite that was not done.**

- `.gitignore` is rewritten: `out/`, `bin/`, `/build/`, `*.class`, `.DS_Store`, and IntelliJ's per-user files (`workspace.xml`, `tasks.xml`, `usage.statistics.xml`, `shelf/`, `dictionaries/`). The blanket `*.xml` rule is gone. Shared project config stays tracked: `modules.xml`, `misc.xml`, `compiler.xml`, `vcs.xml`, `uiDesigner.xml`, the copyright profile and both `.iml` files.
- 60 files are removed from the index only (`git rm --cached`; all are still on disk): 47 under `out/`, 5 under `Scrolly Test/bin`, 4 under `Scrolly Test/out`, `.DS_Store`, both `workspace.xml` files and `.idea/dictionaries/jessus.xml`. These removals are staged and take effect with the next commit. Checked: no tracked file is ignored, no source, doc, resource or `.iml` file is ignored, and `git status` shows no untracked files.
- `build.sh` at the repository root builds without IntelliJ: `./build.sh` compiles into `build/classes`, `./build.sh run [JVM flags]` starts the game, `./build.sh jar` makes `build/2d-shooter.jar`, `./build.sh clean` deletes `build/`. `README.md` has the instructions. Checked on macOS with Java 8: a clean build compiles the 25 source files with no errors, the game-state probe passes against its output, and the game and the jar each ran muted for several seconds with no exception. Not tested on Windows or Linux.
- Sounds: with B19 the working tree holds only the 12 MB track that is played. `.git` itself is 66 MiB (the 81 MB in the report could not be reproduced); 87% of it is four WAV files in history. Deleting files does not shrink it. Dropping the three unused WAVs, the `.pkf` files, compiled output and `.DS_Store` from history with `git filter-repo` would leave about 19 MB, but changes every commit hash and forces every clone to be re-made, so it was measured and not run.
- The "one uncommitted source change" is obsolete; the working tree now holds all of the fixes in this file.

Left alone: `out/` on disk (73 MB, ignored, safe to delete); `.idea/misc.xml` still sets language level 7 while `build.sh` uses the JDK's default. `docs/ARCHITECTURE.md`, `CLEANUP_PLAN.md` and `IMPROVEMENTS.md` still describe the old state (committed class files, no build script). The description below is the original report.

- `.gitignore` contains only `*.xml` (twice). It does not ignore `out/`, `bin/`, or `.DS_Store`, and the `.idea/*.xml` files are tracked despite the rule (ignore rules do not apply to files already in the index), so `.idea/workspace.xml` shows up as modified on every IDE session.
- Compiled output is committed: `out/production/2D Shooter/**` and `Scrolly Test/bin`, `Scrolly Test/out`. The committed class files are stale relative to the source, and newer ones sit untracked.
- `res/sounds` holds 68 MB of WAV files, of which one 12 MB file is loaded and none is played. `.git` is 81 MB as a result.
- There is no build script; the project only builds through the IntelliJ module files.
- One uncommitted source change is in the working tree: a typo fix to the exception message at `game/Main.java:387`.

### B21 — Enemies cannot route to the player

**Status: fixed for zombies and the boss on 2026-12-30 (uncommitted).** The zombie work is described first; the boss work is the last two paragraphs of this status. This is the "camping a ledge" and "strange floating pathing" in the commit log. B7/B8 did not fix it.

What was built:

- `entity/NavGraph.java` (new). When a level loads, `Handler.LoadImageLevel` builds one. Platforms are the stretches of floor where a 64×64 body can stand (24, 33 and 31 on levels 1 to 3). Links are found by running a test zombie through the real movement code: walk off each end of each platform, and jump from every 4th pixel in both directions, checking the pixels in between wherever the landing place changes. Jumps that work from less than 8 px of floor are dropped. That gives 70, 95 and 93 links.
- `Handler.tick` calls `nav.update(player)`. When the player lands on a different platform, one breadth-first search backwards from it stores, for every platform, the first move of the shortest route.
- `Zombie` walks at a steady 1 px per tick, only jumps from the ground, and has no wall hop. Each tick it looks up its platform's next move, walks to a take-off point (or off the end), and holds the move's direction until it lands. On the player's platform it walks straight at them. `JUMP_SPEED` is `-7.0`: 248.5 px, 4.6 tiles.
- `GameObject` gained `onGround()`, and the overlap test in `collideWithTiles()` no longer creates objects for tiles that are nowhere near.

Probe, before → after, with the player standing in the middle of every platform of every level and 20 zombies given 3000 ticks each time (1,760 zombies in all): 62.0% reached the player → 100%. Spots where no zombie arrived: 5 → 0. Stuck directly above or below the player: 636 → 0. On the way, zombies made about 3 jumps each, none of 5,187 jumps landed back where it started, and they turned around about once. With the player moved between six platforms of level 1, all 20 zombies followed every time. Cost: a level load takes 0.16 to 0.27 s (was under 5 ms); a game tick with 20 zombies takes about 15 microseconds, the same as before.

Known limits: the only way into the top-centre platforms (rows 4–5, columns 22–27) is one jump from the right shoulder of the stone mound with a 10 px take-off range, so every zombie going there takes the same route. Zombies do not collide with each other and tend to arrive as a pack. They no longer jump at a player who is in the air. Lava still does not hurt them. Not checked by playing. The description below is the original analysis.

Boss, measured on 2026-12-30 before it was changed: on level 3, with the player standing still at the ends and middle of every platform that is out of the lava (72 positions) and the boss spawned where the game spawns it, watched for 6000 ticks each. The boss touched the player at 4 positions, did any damage at 10, and did 100 damage at 9. All of those are on the arena floor, on the two lava pillars level with it (bullets only, fired while the boss was still crossing the arena), or at one spot on the row-11 platform beside the pit. At the other 62 positions it did nothing: it walks off the arena into the lava pit and wedges at x=1938 against the row-11 platform (the gap under it is 162 px, the boss is 192 px tall), or it keeps re-jumping in the air and ends pinned under the row-8 platform. A map built for a 192×192 body with the zombies' movement and `-7.0` jump has 19 platforms, of which 2 can be reached from the arena, so the zombie pathfinding would not change the 4 of 72. The boss is confined by its size and the level layout, not by its chase rule.

Boss, as changed afterwards (owner's decision: start the fight in the arena and let the boss roam):

- `entity/Enemy.java` (new) holds what `Zombie` and `Boss` now share: `placeAt`, `jump`, `stepPhysics`, and `chooseHeading(nav)`, which follows a `NavGraph`. `NavGraph.build(tester)` takes a test enemy of the kind the map is for.
- `Boss` follows its own map, `Handler.bossNav`, built in `Handler.spawnBoss()` for a 192×192 body (19 platforms, 40 links on level 3; about 0.2 s). Its old chase rule, mid-air re-jump and `JUMP_SPEED = -5.5` are gone. `JUMP_SPEED` is `-8.0` (324 px, 6 tiles): a sweep showed 2 of 19 platforms reachable from the arena up to `-7.8`, and 15 of 19 from `-7.9` up to `-11`. It faces the player when level with them and fires as before.
- `NavGraph` goals changed for both enemies. Round 1 of the search starts from every platform where a body could stand and touch the player. Platforms with no route to any of those get later rounds: first the places level with the player within shooting range (`Enemy.shotRange()`, 900 for the boss, 0 for zombies), then the nearest place. It re-plans when the player, on the ground, has moved.
- `Handler.spawnBoss()` moves the player onto the boss's floor, 400 px from the boss's middle, unless they already stand on it clear of the boss.

Same 72 positions, before → after: boss touched the player 4 → 47, did any damage 10 → 57, did 100 damage 9 → 57, did nothing 62 → 15. With the player moved through seven places across the level, the boss touched them every time (211 to 1,726 ticks). From five starting places, the player was moved to (2450, 692) in four and left alone in the one already in the arena. Zombies are still at 1,760 of 1,760, and the earlier probes still pass. A tick with the boss and a walking player takes about 24 microseconds.

Boss limits: the 15 positions where it still does nothing are places a 192 px body cannot stand next to (the cave at the lower left, under the row-5 and row-8 platforms, beside the pit). Four of its 19 platforms cannot be reached with the moves the map knows (walk off an end, or jump holding one direction). The map does not check for walls between the boss and the player when it picks a place to shoot from: at one position it fired 42 bullets into a wall. It walks at 1 px per tick: the longest leg in the moving-player test, from the far left back to the arena, took 1,726 ticks (29 seconds). Not checked by playing.

`entity/Zombie.java` (`chasePlayer`, `onWall`), `entity/Boss.java`

- A zombie's sideways speed is the sideways share of a unit vector toward the player, so it falls to zero when the player is straight above or below. Probe on level 1 with the player on the floor under the left ledge (x = 223): 0 of 40 zombies reached them in 3000 ticks, and all 40 ended on the ledge overhead. At x = 682 it was 40 of 40; at x = 1523, 28 of 40.
- `onWall` adds `velY -= 2` on wall contact and it accumulates, which launches zombies up walls (the floating).
- The jump (`-5.5`, 154 px, under 3 tiles) is smaller than the 3 to 6 tile steps in all three levels, so the upper platforms are only reachable through that wall hop.
- Zombies know nothing about the level layout.

**Plan as decided (now built, see above):** build a graph of platforms when a level loads (nodes are stretches of floor a 64×64 zombie can walk along; one-way links are walk-off and jump moves, found by simulating a zombie through `collideWithTiles()`), then run one breadth-first search backwards from the player's platform whenever the player changes platform, so each zombie only looks up its next move. Remove the wall hop and the vanishing sideways speed. Give zombies a bigger jump in place of wall climbing (owner's decision): a simulated sweep found every platform on all three levels connected at `-6.7` and above and not at `-6.5`; `-7.0` (about 248 px, 4.6 tiles) leaves some margin and is still below the player's `-7.5`. The boss stays reactive inside its arena.

### B22 — Shots do not follow the cursor

**Status: fixed on 2026-12-30 (uncommitted).** Owner's decision: straight shots aimed at the cursor at the moment each one is fired, not homing bullets.

- `MouseInput` is now also a mouse motion listener and remembers the cursor's last position in window coordinates (moves, drags and presses). It no longer works out any angles.
- `Player.takeAim()` runs for every shot, the first and each held repeat. It converts the cursor to world coordinates with the camera as it is at that moment and aims from the player's centre at speed 5. `Player` is given the camera for this.
- Space and the left button are the same trigger: `Player.pressTrigger()` has one form, and `spaceHeld` and `mouseHeld` replace `triggerHeld`. Firing stops when both are up.
- The player turns to face the cursor while firing. The shooting sprite is drawn from the aim, so A and D cannot flip it mid-burst.
- With no cursor position yet (it has not been over the window), or with the cursor on the player's centre, the shot goes straight ahead as Space used to.
- Neither input writes `Player.still` any more. The shooting sprite is drawn whenever `shoot` is set, and letting go of the trigger while walking used to freeze the walk animation.
- Firing is ignored outside `STATE.Game` (see B16).

Checked by starting the real game and sending it key and mouse events through its own listeners, twice, 40 checks each: seven cursor directions for Space and for click, at the spawn point and with the player moved to world x = 2000, all within 0.06 of the expected velocity (for example `(3.54, -3.54)` for 45° up and right, `(-4.96, -0.66)` for a shallow shot left); held Space and held click, cursor moved from right of the player to above: next shot `(0, -5)`; both held then Space released: still firing; both released: no more shots; click and Space on the pause, title and Game Over screens: no bullet. Not played by hand.

Left as it was: each fresh press fires at once, so pressing Space and clicking on the same tick fires two shots. The bullet sprite is not rotated to match its direction.

Before the fix:

- Space (`input/KeyInput.java`) fired a horizontal shot in the facing direction and ignored the mouse.
- A click (`input/MouseInput.java`) worked out the direction once, in `mousePressed`, and `Player` kept it for every shot while the button stayed down, so moving the cursor or the player did not change where the shots went.
- Only a mouse listener was registered, so the game did not know where the cursor was between clicks.
- Releasing either Space or the button stopped the fire even if the other was still down.

### B23 — The player can leave level 3 and not return

**Status: fixed on 2026-12-31 (uncommitted).** `GameObject.clampToLevel()` now also keeps `x` between 0 and `Handler.levelWidth` (the right edge of the rightmost tile, measured in `LoadImageLevel` next to `levelHeight`), and stops upward speed at the top of the level. It applies to the player and to enemies, since they share it.

Probe, before → after: level 3, A held for 600 ticks from the spawn ledge: player at (-1698, 800), outside the map → at (0, 206), still on the ledge, and D walks back in. Jump from the level 3 spawn ledge: held at y = 0 for 41 ticks → 2 ticks. Levels 1 and 2 are closed boxes and behave as before.

Enemy routes on level 3 were rebuilt with the same change. The zombie map went from 93 links to 90 and the boss map from 40 to 36: the seven missing links are all jumps from the top platforms that only worked by hanging against the top of the world. Which platforms can reach which is unchanged: zombies 961 of 961 platform pairs, boss 231 of 361 (the same 15 of 19 platforms as before). Levels 1 and 2 are identical.

Before the fix:

`entity/GameObject.java` (`clampToLevel`), `res/level3.png`

- Level 3 has no wall on the left above the spawn ledge (rows 0 to 4) and no ceiling. Levels 1 and 2 have both.
- `clampToLevel` limited `y` only, so the player could walk left off the ledge, fall outside the map to the bottom of the world, and stay there: the wall's top is at y = 270 and a jump from the bottom reaches y = 515. Probe: after 3000 more ticks of D and W the player was still at x = -64.
- At the top, `y` was held at 0 while the jump's upward speed ran out, so the player hung there.

### B24 — Jump and walk input

**Status: fixed on 2026-12-31 (uncommitted).** `KeyInput` no longer moves the player. It records what is held (`Player.moveDir`, `Player.jumpHeld`) and that W went down (`Player.jumpPressed`, only in `STATE.Game`), and `Player.readKeys()` acts on that once per tick. `Player.jump`, the "may jump" flag, is gone: a jump starts only if `onGround()` is true on that tick. `Handler` is no longer passed to `KeyInput`.

Probe (headless, real `Player`, `KeyInput` and level 1 tiles), before → after:

- Walk off the spawn ledge and press W while falling: full jump (`velY = -7.5`) → no jump. W on the last step of the ledge (x = 144) still jumps; one step past it (x = 147) does not.
- Fall to the platform below, tapping W ten times a second: 1142 ticks → 61, the same as not tapping. (The 1142 was measured after a short hop off the ledge, a 77-tick fall untouched.)
- The same fall holding S: 206 ticks → 61. S ten ticks into a jump: `velY` -6.5 → 1.0 before, jump carries on now. S no longer does anything.
- D held, A pressed and released: `velX` 0 → 3. D and A held, D released: 0 → -3.
- W held through a whole jump and released after landing: `Player.jumping` stayed true, drawing the jump sprite while walking → false on landing, walk animation plays.
- On the pause screen, W and D pressed: `velY = -7.5`, `velX = 3` → no change. After Resume with both still held the player walks, because D is down, and does not jump until W's next key repeat.

Unchanged, checked: walking speed 3 px a tick, full jump height 285 px, and letting go of W on the way up still cuts the jump short. A W key repeat that arrives while the player stands on the ground starts a jump, so holding W still jumps again on landing. The shooting probe from B22 still passes. Not played by hand.

One thing that is stricter than before: there is no grace period at a ledge. The feet stop counting as on the ground 7 px before the tile's visible edge, so W pressed a step late does nothing.

Before the fix:

`input/KeyInput.java`, `entity/Player.java`

- `Player.jump` was set on landing and cleared only by jumping or hitting a ceiling, so it was still set after walking off a ledge.
- Releasing W in the air set `velY = 0` whichever way the player was moving (also listed under B16).
- Pressing S set `velY = 1`, and the OS key repeat did it again about 30 times a second.
- Releasing A or D set `velX = 0` without looking at the other key (also listed under B16).
- `Player.jumping` was cleared by a wall, a ceiling or a W release in the air, but not by landing.
- Key presses wrote velocities straight into the player in every game state.

---

## Suggested order of attack

1. **B1, B2, B5, B6** — together these are "the game has no correct start, end, or restart." One `resetGame()` and a `Win` state cover most of it.
2. **B7, B8** — fix the `(int)` truncation and the snap-out maths, ideally by moving collision into `GameObject`. This should also resolve the zombie pathing complaints in the commit log.
3. **B3, B4** — make shooting behave: bullet lifetime, world-space aiming, float velocities.
4. **B9, B10, B11, B14** — presentation and level flow.
5. Everything else as cleanup.
