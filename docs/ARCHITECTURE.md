# Architecture — Steve's Nightmare (2D Shooter)

How the game is put together and how a frame flows through it. For known defects see [BUGS.md](BUGS.md).

Paths below are relative to `src/`.

## Repository layout

| Path | What it is |
|---|---|
| `src/com/` | The game: ~2,900 lines of Java across 28 files. Pure Java SE (AWT/Swing, `javax.sound`), no third-party dependencies. |
| `src/res/` | Sprites, level images, audio. Loaded from the classpath as `/res/...`. |
| `out/`, `build/` | Compiled output from IntelliJ and `build.sh`. Ignored by git. |
| `.idea/`, `*.iml` | IntelliJ project files. There is no Gradle/Maven build; the project is built and run from IntelliJ. |

Entry point: `com.game.Main.main`. Project JDK is 26 (set in `.idea/misc.xml`).

To build and run without IntelliJ:

```bash
cd src && javac -d ../build $(find com -name '*.java') && cp -R res ../build/ && java -cp ../build com.game.Main
```

## Packages

| Package | Classes | Responsibility |
|---|---|---|
| `com.game` | `Main`, `Sound`, `Sync`, `Save` | Game loop, state machine, asset loading, wave/level progression. `Sync` (vendored from LWJGL) and `Save` (empty) are unused. |
| `com.input` | `Handler`, `KeyInput`, `MouseInput` | `Handler` is the world: it owns every entity, tile and bullet. The other two translate AWT events into player actions. |
| `com.entity` | `GameObject`, `Player`, `Zombie`, `Boss`, `Bullet`, `BulletBoss`, `ID`, `Bounds` | Things that move. `ID` is the enum used for type checks. `Bounds` is never instantiated. |
| `com.entity.tiles` | `Tile`, `Grass`, `Stone`, `FloatPlat`, `Lava`, `HealthPack` | Static level geometry and pickups. |
| `com.gui` | `Window`, `Camera`, `HUD`, `Menu`, `MapLoader` | The `JFrame`, the scrolling camera, the health bar, all menu screens, and a one-method image loader. |
| `com.graphics` | `SpriteSheet`, `Sprite` | Load an image and cut fixed-size frames out of it. |

## The big picture

```mermaid
flowchart LR
    subgraph EDT["AWT event thread"]
        K[KeyInput] 
        M[MouseInput]
        MN[Menu clicks]
    end
    subgraph GT["Game thread (Main.run)"]
        T[tick 60/s] --> R[render, uncapped]
    end
    H[(Handler<br/>static lists:<br/>object, tile, bullet)]
    K -->|keys held, pull the trigger| H
    M -->|cursor position, pull the trigger| H
    MN -->|change Main.gameState| T
    T -->|tick objects + bullets| H
    R -->|draw objects, bullets, tiles| H
```

Three ideas explain most of the code:

1. **`Main` is a `Canvas` that runs its own thread.** It owns the loop, the state machine, and every loaded sprite as a `public static` field (`Main.Grass`, `Main.PlayerWalkL`, ...). Entities draw themselves by reading those statics.
2. **`Handler` is a global world container.** Its three lists (`object`, `tile`, `bullet`) are `static`, so every `Handler` instance sees the same world. They are `CopyOnWriteArrayList`s because input arrives on the AWT thread while the game thread is iterating.
3. **Global mutable state is the communication channel.** `Main.player`, `Main.gameState`, `HUD.HEALTH`, `Handler.killCount/points/levelCount`, and most of `Player`'s flags (`facing`, `jumping`, `shoot`, `still`, `walking`, `moveDir`, `jumpHeld`, `jumpPressed`, `spaceHeld`, `mouseHeld`) are static and written from several classes.

## Startup sequence

1. `Main.main` constructs `Main`.
2. The constructor creates the `Handler`, `Camera`, `Menu`, registers the key and mouse listeners, then creates the `Window`.
3. `Window` builds a 1000×800 `JFrame`, adds the canvas, and calls `main.start()`, which **starts the game thread immediately**.
4. Back in the constructor, the `HUD` and `Player` are created, the player is added to the world, and the first wave is spawned.
5. Meanwhile the game thread runs `init()` (loads level images, sprite sheets, background, music), then `changeLevel()` to build level 1, then enters the loop.

Steps 4 and 5 run concurrently; it works because asset loading is slow (see BUGS.md, B13).

## The game loop

`Main.run` is a fixed-timestep loop: it accumulates elapsed time and calls `tick()` 60 times per second, then calls `render()` once per loop iteration with no frame cap or sleep.

**`tick()`** (only does work in `STATE.Game`):

1. `handler.tick()` — ticks every `GameObject`, then every `Bullet`.
2. Game over if `HUD.HEALTH == 0`.
3. `cam.tick(player)` — centre the camera on the player.
4. `hud.tick()` — clamp health, compute bar colour.
5. Wave/level progression (below).

**`render()`**:

- In `STATE.Game`: translate by the camera, draw the background, `handler.render(g)` (objects, then bullets, then tiles), then the HUD.
- In any other state: `menu.render(g)`.
- Uses a triple-buffered `BufferStrategy`.

Sprite animation counters (`handlePhases()` in `Player`/`Zombie`/`Boss`, and `Lava.render`) advance inside `render`, not `tick`.

## State machine

`Main.gameState` (static enum `STATE`):

| State | Screen | Entered by |
|---|---|---|
| `Menu` | Title: Play / Help / Quit | Initial state |
| `Game` | Gameplay | Play, Resume, Try Again |
| `GameMenu` | Pause: Resume / Help / Quit | Esc (from any state) |
| `Help`, `GHelp` | Help text, reached from title or pause | Help buttons |
| `End` | Game over: Try Again / Quit | Health reaches 0 |

`Menu` is both the renderer for all non-game screens and a `MouseAdapter` whose `mouseReleased` does hit-testing against hard-coded button rectangles. There is no win state.

## World and levels

Levels are 64×64 PNGs (`res/level1.png`, `level2.png`, `level3.png`) where **each pixel is one tile**. `Handler.LoadImageLevel` walks every pixel and maps colour to tile, placing it at `(col × 51, row × 54)`:

| Pixel RGB | Result |
|---|---|
| `0,255,0` | `Grass` (solid, `ID.Tile`) |
| `255,255,255` | `Stone` (solid, `ID.Tile`) |
| `0,0,255` | `FloatPlat` (solid, `ID.Tile`) |
| `255,0,0` | `Lava` (`ID.Lava`, damages, not solid) |
| `255,255,0` | `HealthPack` (`ID.HealthPack`, 32×32 pickup) |
| `100,100,100` | Player spawn point (honoured on the first load only) |
| anything else | empty |

Only the top-left of each image is used: levels 1 and 2 are 43×16 tiles (about 2190×860 px), level 3 extends to 63 columns with a flat boss arena on the right. Level 1 is grass, level 2 is stone over a lava floor, level 3 is floating platforms over lava.

`res/Map.txt`, `Map1.txt`, `Tiles.txt`, `TileSet`, `Bounds*`, and `res/levels/level.png` are leftovers from an earlier text-based tile-map approach and are not read.

## Entities

```
GameObject (abstract: x, y, width, height, velX, velY, id; tick(), render())
├── Player
├── Zombie
├── Boss
└── Bullet
    └── BulletBoss

Tile (abstract, separate hierarchy: int x, y, width, height, solid, id; render())
├── Grass, Stone, FloatPlat   → ID.Tile (solid)
├── Lava                      → ID.Lava
├── HealthPack                → ID.HealthPack
└── Bounds                    → unused
```

### Physics and collision

All three characters use the same hand-rolled scheme, copy-pasted per class:

- Each tick: `x += velX; y += velY; velY += 0.1` (gravity).
- For each solid tile whose rectangle intersects the entity, test four thin (5 px) edge sensors — top, bottom, left, right — inset by 7 px at the corners. Whichever sensor overlaps the tile snaps the entity out along that axis and zeroes the velocity.
- There is no spatial partitioning: every entity checks every tile every tick (about 150–200 tiles per level).

### Player

- `KeyInput` only records what is held: `Player.moveDir` (-1 for A, 1 for D, the newer one when both are down), `Player.jumpHeld`, and `Player.jumpPressed` when W goes down during play. `Player.readKeys()` turns that into movement once per tick: `velX = moveDir * 3`, and a jump (`velY = -7.5`) if W went down and `onGround()` is true. Letting go of W on the way up sets `velY = 0`; it does nothing to a fall. S does nothing.
- `GameObject.clampToLevel()` keeps the player and the enemies inside the level: `x` between 0 and `Handler.levelWidth`, `y` between 0 and `Handler.levelHeight`. The sides act as walls and the top as a ceiling even where the map has no tiles.
- Damage is applied in `Player.collision()`: 0.5 per tick per overlapping zombie, 0.25 per tick in lava, 25 per boss bullet. A health pack restores health to 100 and is removed.
- Health itself lives in `HUD.HEALTH` (static float, 0–100).

### Shooting

Space (`KeyInput`) and the left mouse button (`MouseInput`) are the same trigger. A fresh press calls `Player.pressTrigger()`, which fires at once; while either is held (`Player.spaceHeld`, `Player.mouseHeld`), `Player.tick` fires again every 20 ticks. Nothing fires outside `STATE.Game`.

Every shot is aimed at the cursor when it is fired. `MouseInput` is registered as a mouse listener and a mouse motion listener and keeps the cursor's last position in window coordinates. `Player.takeAim()` shifts that by the camera to get world coordinates and aims from the player's centre at 5 px/tick, so a held trigger follows the cursor and the player can move between shots. It also turns the player to face the cursor. If the cursor has not been over the window yet, or sits on the player's centre, the shot goes straight ahead in the facing direction.

Bullets move in a straight line with no gravity. Each bullet's `tick` removes any bullet touching any tile. Zombies and the boss check for bullet overlap in their own `collision()`.

### Zombie

Walks toward the player at up to 1 px/tick horizontally (`velX = -diffX / distance`). Jumps (`velY = -5`) when the player is more than 100 px above it and it is on the ground. Touching a wall adds an upward kick each tick, which lets it climb. One bullet kills it: `handler.kill()` removes it, increments `killCount`, and adds 100 points.

### Boss

A 192×192 copy of the zombie AI with 1000 HP (100 per player bullet, so 10 hits). When its feet are level with the player's feet it fires a `BulletBoss` horizontally toward the player. Spawned by `makeWave` at x = 2960 when `levelCount == 2`.

## Waves and level progression

State: `Main.enemyCount` (starts at 10), `Main.waveCount`, `Handler.killCount`, `Handler.levelCount` (0–2).

- `Handler.makeWave(n)` spawns `2 × n` zombies at random x in roughly 64–1100, at a fixed y near the bottom of the window (plus the boss on level 3).
- Every tick, if `killCount >= enemyCount`: remove all remaining enemies, increment `enemyCount` and `waveCount`, reset `killCount`, and spawn the next wave.
- When `waveCount` reaches 3: increment `levelCount` and call `changeLevel()`, which clears the tiles and loads the next level image.
- After the third wave of level 3, `levelCount` becomes 3 and the game throws `IllegalStateException("end of game")`.

So a full run is 3 levels × 3 waves, needing 10, 11, 12, ... 18 kills per wave.

## Camera and HUD

`Camera.tick` sets its offset so the player sits at the centre of the window; `render` applies it with `Graphics.translate`. There is no clamping to level edges. The HUD (health bar and "Points") is drawn in world space just above the player's head, so it travels with the player rather than sitting in a screen corner.

## Assets and audio

`Main.init()` loads everything up front into static fields. `SpriteSheet` wraps a `BufferedImage`; `Sprite.fromSheet(sheet, col, row, w, h)` cuts frame `col` out of a horizontal strip. Player and zombie frames are 64×64, boss frames 192×192, tiles 51×54.

`Sound` wraps a `javax.sound.sampled.Clip`. The background track (`backMusic_01.wav`) is loaded but `loop()` is commented out, so the game is currently silent.

## Threading model

- **Game thread**: `tick` and `render`.
- **AWT event thread**: `KeyInput`, `MouseInput`, and `Menu.mouseReleased`. These write static player flags and `Main.gameState`, and a fresh trigger press adds a bullet to the `Handler` list. Key events no longer write the player's velocity.

There is no locking. The `CopyOnWriteArrayList`s prevent `ConcurrentModificationException`; everything else relies on the writes being simple field assignments.
