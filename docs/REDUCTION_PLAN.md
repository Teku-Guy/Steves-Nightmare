# Code reduction plan — Steve's Nightmare

Goal: remove as much code as possible while the game does everything it does today.

**Estimate: about 1,580 lines of real code down to roughly 600–700 (around 60% less), and 28 files down to about 16.** The per-file targets below are estimates from reading the code, not measurements of a finished refactor.

Related docs: [ARCHITECTURE.md](ARCHITECTURE.md), [BUGS.md](BUGS.md) (B1–B20), [IMPROVEMENTS.md](IMPROVEMENTS.md), [CLEANUP_PLAN.md](CLEANUP_PLAN.md).

> **How this relates to CLEANUP_PLAN.md.** That plan optimises for a reusable engine/game split, which adds classes (`ScreenManager`, `Input`, `TileMap`, `GameSession`, ...). This plan optimises for the least code. They agree on phases 0–2 of the cleanup plan (safety net, delete unused, tidy). After that, pick one: if smallest codebase is the priority, follow this document and skip the engine layer.

## Where the code is today

"Code" excludes blank lines, comments, and lines containing only a brace.

| File | Total lines | Code lines | Target code | How |
|---|---:|---:|---:|---|
| `game/Main.java` | 481 | 309 | ~110 | R3, R5, R6 |
| `entity/Player.java` | 277 | 168 | ~65 | R2, R4 |
| `gui/Menu.java` | 232 | 151 | ~60 | R8 |
| `entity/Boss.java` | 219 | 135 | ~35 | R2, R4 |
| `entity/Zombie.java` | 196 | 118 | ~40 | R2, R4 |
| `input/Handler.java` | 208 | 117 | ~60 | R9 |
| `input/KeyInput.java` | 161 | 105 | ~35 | R7 |
| `game/Sync.java` | 174 | 61 | 0 | R1 |
| `entity/GameObject.java` | 102 | 53 | ~55 | R2 (gains the shared physics, loses unused accessors) |
| `entity/tiles/*` (6 files) | 220 | 111 | ~25 | R10 |
| `input/MouseInput.java` | 81 | 44 | ~15 | R7 |
| `entity/Bullet.java` + `BulletBoss.java` | 76 | 41 | ~22 | R11 |
| `game/Sound.java` | 70 | 40 | ~15 | R12 |
| `graphics/Sprite.java` + `SpriteSheet.java` + `gui/MapLoader.java` | 80 | 39 | ~15 | R3 |
| `gui/HUD.java`, `Camera.java`, `Window.java` | 125 | 64 | ~45 | R12 |
| `entity/Bounds.java`, `game/Save.java` | 36 | 16 | 0 | R1 |
| `entity/ID.java` | 19 | 12 | ~12 | unchanged |
| **Total** | **2,757** | **1,584** | **~610** | |

Three things account for most of the saving: the same physics written three times, the same sprite-loading pattern written 25 times, and left/right or state-A/state-B branches that differ by one value.

## What "keep all functionality" means

Use this list as the acceptance test after every step. If an item still works, the functionality is kept.

**Screens and flow**
- [ ] Title screen with Play, Help, Quit
- [ ] Help screen from the title and from pause, each with Back returning to where it came from
- [ ] Esc opens the pause menu; Resume returns to the game
- [ ] Game Over screen with score, Try Again, Quit
- [ ] Q quits

**Player**
- [ ] A/D walk, W jumps, S nudges down
- [ ] Walk, jump, idle, and shoot sprites for both facings
- [ ] Space fires in the facing direction; left click fires toward the pointer
- [ ] Health bar and points above the player; camera follows the player

**World**
- [ ] Three levels loaded from `level1/2/3.png` using the same pixel colours
- [ ] Grass, stone, and floating platforms are solid; lava damages; health packs restore to 100 and disappear
- [ ] Bullets disappear on tiles

**Enemies and progression**
- [ ] Zombies chase, hop walls, jump toward a higher player, die to one bullet, give 100 points
- [ ] Zombie contact drains health
- [ ] Three waves per level, each one larger; three levels
- [ ] Boss on level 3: 10 hits to kill, fires at the player when level with them, 25 damage per hit

### Bugs are not functionality

Some duplicated code differs only by its bugs. Merging it forces a choice, so decide up front:

- **Default: preserve current behaviour**, bugs included, and fix them later in separate commits. This keeps each reduction step purely about removing code.
- **Exceptions**, where the merged version cannot reproduce the old behaviour, are marked ⚠ below with the bug ID. For those, the reduction and the fix happen in the same commit.

---

## The reductions, in the order to do them

Ordered by lines removed per unit of risk. Each is one or a few commits. Line counts are code lines.

| # | Reduction | Removes | Risk | Behaviour change |
|---|---|---:|---|---|
| R1 | Delete dead code | ~130 | None | None |
| R2 | One physics and collision implementation | ~210 | Medium | ⚠ B7, B8 |
| R3 | Table-driven asset loading | ~150 | Low | None |
| R4 | Index sprites by facing; `Boss extends Zombie` | ~150 | Low–Medium | ⚠ B9 |
| R5 | Collapse the three identical wave blocks | ~25 | Low | None |
| R6 | Remove loop and bootstrap leftovers in `Main` | ~25 | Low | None |
| R7 | Simplify input handlers | ~100 | Low | None |
| R8 | Table-driven menu | ~90 | Low | None |
| R9 | Trim `Handler` | ~55 | Low | None |
| R10 | One `Tile` class | ~85 | Low | None |
| R11 | One `Bullet` class | ~20 | Low | None |
| R12 | Small-class trims | ~45 | Low | None |
| R13 | Raise the Java language level | enables R3, R8 | Low | None |

Do **R13 first** even though it removes nothing itself: the project is set to language level 7, which has no lambdas. Level 8 or later is what makes the table-driven versions short.

### R1 — Delete dead code (~130 lines, no risk)

- `Sync.java` (61), `Save.java` (4), `Bounds.java` (12): never used.
- In `Main`: the four `Bound*` sprites and sheets and their loading (16), `Main.grass`, the `PlayerJumpL/R` arrays that duplicate `PJumpLeft/Right`, `getEnemyCount/setEnemyCount`, the unused `mapCounter`, `serialVersionUID`s.
- In `Handler`: `maps`, `readMapWidth`, `readMapHeight`, `bull`, `counter`, `main`, the commented-out block in `render`.
- In `GameObject`: `isFalling/setFalling/isWalking/setWalking/isJumping/setJumping`, `setId`: no callers.
- In `Tile`: `velX/velY` and their setters, `setX/setY/setSolid/setID/isSolid`: no callers.
- In `Player`: `hasSpecialEffect`, `getEffect`, `tickCount`, `key`, debug prints, the dormant `ID.Bounds` branch.
- `private Main main` / `private Player player` fields that are never assigned, in `Zombie`, `Boss`, `Menu`, `HUD`, `KeyInput`, `MouseInput`; drop the matching `main` constructor parameters.
- Static `isDead` plus `isDead()` on `Zombie` and `Boss`, and `Bullet.ifShotHits` plus `hit()`: written, never read.

### R2 — One physics and collision implementation (~210 lines, medium risk)

`Player`, `Zombie`, and `Boss` each contain: gravity integration, the tile loop, and four `collide*` methods. That is about 45 lines three times over. Move it into `GameObject`:

```java
// GameObject
protected void applyPhysics(List<Tile> tiles) {        // one copy
    x += velX;  y += velY;  velY = Math.min(velY + GRAVITY, MAX_FALL);
    for (Tile t : tiles) {
        if (t.id != ID.Tile || !getBounds().intersects(t.getBounds())) continue;
        Rectangle r = t.getBounds();
        if      (edge(BOTTOM).intersects(r)) { y = r.y - height;   velY = 0; onLand(); }
        else if (edge(TOP).intersects(r))    { y = r.y + r.height; velY = 1; onCeiling(); }
        if      (edge(LEFT).intersects(r))   { x = r.x + r.width;  velX = 0; onWall(); }
        else if (edge(RIGHT).intersects(r))  { x = r.x - width;    velX = 0; onWall(); }
    }
}
protected void onLand() {}  protected void onCeiling() {}  protected void onWall() {}
```

Subclasses keep only what is genuinely different, as overrides of the three hooks: the player re-arms its jump, the zombie adds its upward kick on `onWall()`.

⚠ **B7, B8.** The three copies disagree on how far to push an entity out of a wall or ceiling (each uses its own width or height rather than the tile's), and all three truncate `y` to an integer each tick. One shared method cannot reproduce three different wrong answers, so this step uses the correct ones. Expect the player and zombies to fall smoothly and the boss to stop teleporting off walls. Check the jump still reaches the same platforms; if not, adjust the jump strength constant.

### R3 — Table-driven asset loading (~150 lines, low risk)

`Main` declares about 50 static sprite and sheet fields and `init()` repeats "make a sheet, loop, cut frames" a dozen times. `Sprite`, `SpriteSheet`, and `MapLoader` are three classes that each wrap `ImageIO.read`. Replace all of it with one helper and plain `BufferedImage[]`:

```java
// Assets: the only place images are loaded
static BufferedImage image(String path) { ... ImageIO.read(Assets.class.getResource(path)) ... }
static BufferedImage[] strip(String path, int frames, int w, int h) {
    BufferedImage sheet = image(path);
    BufferedImage[] out = new BufferedImage[frames];
    for (int i = 0; i < frames; i++) out[i] = sheet.getSubimage(i * w, 0, w, h);
    return out;
}
```

```java
// Main.init() becomes a list
playerWalk  = new BufferedImage[][] { strip("/res/player/PWalkingLeft.png", 5, 64, 64),
                                      strip("/res/player/PWalkingRight.png", 5, 64, 64) };
zombieWalk  = new BufferedImage[][] { strip("/res/enemies/ZWalkingLeft.png", 3, 64, 64), ... };
```

The lava strip is the one irregular case (frames every 96 px, 55 px wide); give `strip` an optional stride parameter.

### R4 — Index sprites by facing; `Boss extends Zombie` (~150 lines)

**Facing.** Every render method has an `if (facing == 0) {...} else if (facing == 1) {...}` whose two halves differ only in which array is used. With sprites stored as `[facing][frame]` (R3), `Player.render` drops from about 35 lines to:

```java
BufferedImage img = shoot   ? shootFrames[facing][phaseShoot]
                  : jumping ? jumpFrames[facing][0]
                  : still   ? walkFrames[facing][0]
                  :           walkFrames[facing][phaseWalking];
g.drawImage(img, (int) x, (int) y, null);
```

The same applies to `Zombie.render`, `Boss.render`, and the two bullet-direction branches in `KeyInput`.

**Boss.** `Boss.chasePlayer` is `Zombie.chasePlayer` with a shooting block appended; `handlePhases`, the fields, and the collision code are copies. Make `Boss extends Zombie` and keep only: health and the hit handler, the shooting check, its sprites, and the differences in jump rules. That takes `Boss` from 135 lines to roughly 35.

Also share one `animate()` in `GameObject` for the "count to N, advance frame" logic that `Player`, `Zombie`, `Boss`, and `Lava` each implement.

⚠ **B9.** The boss's right-facing branch is missing its walk animation, so it is invisible when walking right. The indexed version draws it. Keeping it invisible would take extra code.

### R5 — Collapse the three identical wave blocks (~25 lines)

`Main.tick` has the same seven-line block under `if (levelCount == 0)`, `== 1`, and `== 2`. Since `levelCount` is always one of those, one unconditional copy is equivalent. `changeLevel()`'s `if/else if` chain becomes an array lookup: `handler.LoadImageLevel(levels[Handler.levelCount])`. The unreachable `else if (gameState == Menu || End)` branch goes too.

### R6 — Loop and bootstrap leftovers in `Main` (~25 lines)

- `stop()` is unreachable and would deadlock; remove it and the `running` flag (`while (true)`).
- The two extra `translate` calls and the unused `setColor` at the end of the game branch of `render`.
- The five-way `gameState == ... ||` test before `menu.render` is just `else`.
- `Graphics g2d = (Graphics2D) g` aliasing.
- The `sun.java2d.opengl` property is set too late to do anything; remove it or move it to the first line of `main`.

### R7 — Simplify input handlers (~100 lines)

`KeyInput` and `MouseInput` loop over every object to find the player, then act. `Main.player` is already available, so the loops (and in `MouseInput`, a second nested loop) go away.

- `KeyInput.keyPressed`: A and D are the same block with a sign and a facing value; make it one helper `walk(int dir)`. The `still`/`walking` condition simplifies to "walking unless in the air."
- `KeyInput.keyReleased`: the Space block appears twice; A and D are identical.
- `keyDown[]` is only read for index 0; replace with one boolean.
- `MouseInput`: the `facing == 1` and `facing == 0` branches are identical. Keep one. Note the unbraced `if (bullet.size() < 6)` only guards one statement today; preserve that (do not add braces) unless you are fixing B4 in the same commit.

### R8 — Table-driven menu (~90 lines)

- `Help` and `GHelp` render identically and differ only in where Back goes. Keep both states, but draw them with one method and store the return state.
- Every screen repeats "draw rectangle, draw label" in `render` and repeats the same rectangle in `mouseReleased`. Define each screen's buttons once:

```java
record Button(String label, int x, int y, Runnable action) {}   // 200×64 everywhere
```

`render` loops over the current screen's buttons; `mouseReleased` loops over the same list and runs the action of the one that was hit. The three font objects become constants.

Keep the existing coordinates exactly, including the left-aligned title screen and the mixed use of `Main.WIDTH` and the frame width, so nothing moves on screen.

### R9 — Trim `Handler` (~55 lines)

- `clearEnemies()` and `clearAll()` do the same removal; with a lambda both are `object.removeIf(o -> o.getId() != ID.Player)`. `clearAll`'s extra `addObject` never runs in the state it is called from, and its only caller adds the player itself.
- `LoadImageLevel`'s five `if (red == .. && green == .. && blue == ..)` blocks become a lookup from packed RGB to tile kind.
- `makeWave` adds two zombies per iteration with two near-identical lines; loop to `2 * n` with one line. (The x offset differs, 64 vs 100; fold it into the random range or keep a two-element array.)
- `getII/getJJ`, `addTile`, `removeObject`, `clearBullet` are one-line wrappers around list calls; inline the ones with a single caller.
- `Handler`'s lists are static but every caller goes through an instance; `Player` and `Boss` create throwaway `new Handler()` instances. Remove those initialisers.

### R10 — One `Tile` class (~85 lines)

`Grass`, `Stone`, `FloatPlat`, `HealthPack`, and `Lava` differ only in which image they draw (lava cycles through five). Replace the hierarchy with one concrete class:

```java
public class Tile {
    public final int x, y, width, height;
    public final ID id;
    private final BufferedImage[] frames;      // length 1 for static tiles
    private int tick;
    ...
    public void render(Graphics g) {
        g.drawImage(frames[(tick++ / 10) % frames.length], x, y, width, height, null);
    }
    public Rectangle getBounds() { return new Rectangle(x, y, width, height); }
}
```

Six files become one. The level loader picks the frames and `ID` from its colour table (R9).

### R11 — One `Bullet` class (~20 lines)

`BulletBoss` exists only to draw a different image; give `Bullet` an image field and use the existing `ID.BossBullet` for the "is this the boss's bullet" checks that currently use `instanceof`. Remove the `velX/velY/id` fields that shadow `GameObject`'s. `collisionWithBlock` loops over every bullet inside every bullet's tick; each bullet only needs to check itself.

### R12 — Small-class trims (~45 lines)

- `Sound`: `play()` and `loop()` are the same method apart from one call; share it. Music stays loaded-but-not-playing, as today.
- `Camera`: unused setters and commented code.
- `HUD`: the three rectangles share the same position expression; compute it once.
- `Window`: nothing but the `JFrame` setup is needed.

---

## What not to cut

Line count is the goal, but these keep the code readable and are worth their lines:

- **Names.** Do not shorten identifiers or collapse statements onto one line to save rows. That lowers the count without lowering the amount of code.
- **`ID` enum.** It is 12 lines and used everywhere.
- **Separate `Player`, `Zombie`, `Boss` classes.** Their behaviour is different; only their plumbing is shared.
- **Constants.** Naming a number costs a line and is worth it.
- **Resource files.** Deleting unused assets shrinks the repo, not the code. Do it, but it is not part of this count.

## How to do it safely

1. **Branch first**, and commit the pending one-line change in `Main.java` so the starting point is clean.
2. **One reduction per commit**, in the order above. R1 can be several commits.
3. **After each commit**: build, launch, walk through the functionality checklist above. It takes about two minutes.
4. **Record the count** after each step so progress is visible:

```bash
find src/com -name '*.java' -print0 | xargs -0 grep -v '^[[:space:]]*$' | grep -v ':[[:space:]]*\(//\|/\*\|\*\)' | grep -cv ':[[:space:]]*[{}][[:space:]]*$'
```

   This prints the same "code lines" figure used in this document (1,584 today).
5. **For R2**, write three or four tests first (land on a tile, hit a wall from each side, hit a ceiling) so the merged physics is checked by something other than eye.

## Expected trajectory

| After | Approx. code lines | Files |
|---|---:|---:|
| Start | 1,584 | 28 |
| R1 dead code | ~1,450 | 25 |
| R2 physics | ~1,240 | 25 |
| R3 assets | ~1,090 | 23 |
| R4 facing and boss | ~940 | 23 |
| R5–R9 | ~645 | 23 |
| R10–R12 | ~610 | 16 |

R1 through R4 deliver about two thirds of the total and are where to start.
