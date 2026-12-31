# Cleanup plan and target design — Steve's Nightmare

What to do **first**, in order, before fixing bugs or adding features, so the code ends up clean and reusable. Each step is small, leaves the game running, and gets its own commit.

Related docs: [ARCHITECTURE.md](ARCHITECTURE.md) (how it works today), [BUGS.md](BUGS.md) (defects, referenced as B1–B20), [IMPROVEMENTS.md](IMPROVEMENTS.md) (the wider wish list; this plan is the ordered subset that comes first).

> If the priority is the smallest possible codebase rather than a reusable engine, follow [REDUCTION_PLAN.md](REDUCTION_PLAN.md) after phase 2 instead of phases 3–7 here. The engine/game split below adds classes.

## Ground rules

1. **One kind of change per commit.** A commit either moves or renames code, or changes behaviour. Never both. This keeps every diff reviewable and every step revertable.
2. **The game must build and start after every step.** Launch it, play one wave, then commit.
3. **Do not fix bugs while refactoring, unless the step says so.** If a refactor would change behaviour, note the bug ID and leave the old behaviour in place until its own commit. The exceptions are called out below, where the clean version cannot reproduce the bug.
4. **Delete rather than comment out.** Git keeps the history.
5. **Work on a branch**, not `master`.

## The target design

"Reusable" here means one thing: **a small engine package that knows nothing about zombies, and a game package that uses it.** A second game could keep `engine` untouched and replace `game`.

```
com.steve
├── engine                     generic, no game rules
│   ├── GameLoop               fixed-timestep loop, frame pacing
│   ├── Screen                 interface: update(), render(g), input hooks
│   ├── ScreenManager          holds the current Screen, switches between them
│   ├── Input                  held keys, mouse position, pressed-this-tick
│   ├── Assets                 loads and caches images and sprite strips by name
│   ├── Animation              frames + ticks per frame + current index
│   ├── Audio                  named clips: play, loop, stop
│   ├── Camera                 follow target, clamp to bounds, screen↔world
│   ├── TileMap                2D grid of tiles, solid lookup by cell
│   ├── Body                   position, size, velocity, onGround flags
│   └── Physics                moveAndCollide(body, map) → contact result
│
└── game                       Steve's Nightmare only
    ├── Main                   builds the window, starts the loop
    ├── Config                 every tunable number in one place
    ├── GameSession            score, level index, wave, health; one per run
    ├── World                  the live entities, bullets, and TileMap
    ├── LevelLoader            level image → TileMap + spawn points
    ├── WaveDirector           when to spawn, when a wave or level is done
    ├── entity
    │   ├── Entity             base: Body + update(world) + render(g)
    │   ├── Player, Zombie, Boss
    │   └── Bullet             owner (player or enemy), damage, lifetime
    ├── tile
    │   └── TileType           enum: GRASS, STONE, PLATFORM, LAVA (solid? damage?)
    └── screen
        ├── TitleScreen, HelpScreen, PauseScreen
        ├── PlayScreen         owns the GameSession and World
        └── GameOverScreen, WinScreen
```

### Design rules that make it reusable

| Rule | Why | What it replaces today |
|---|---|---|
| **No mutable `static` fields.** Constants only. | Anything static cannot be reset, tested, or duplicated. | `Main.player`, `Main.gameState`, `HUD.HEALTH`, `Handler.*` lists and counters, `Player.facing/jump/shoot/...` |
| **`engine` never imports `game`.** | This is the reuse boundary. | `Camera`, `Sprite`, `Handler` all reach into `Main` |
| **Objects receive what they need** through constructors or method parameters. | Dependencies are visible; no hidden globals. | Entities reading `Main.player`, `Handler.tile`, `Main.HEIGHT` |
| **One thread touches game state.** Listeners only record input. | Removes races and the need for copy-on-write lists. | `KeyInput`/`MouseInput` writing velocities from the AWT thread |
| **Logic in `update`, drawing in `render`.** `render` changes nothing. | Animation and rules run at a fixed rate; render can be skipped or repeated. | `handlePhases()` and `limitBullets()` called from `render` |
| **Behaviour lives on the type, not in `ID` checks.** | Adding a tile or enemy means adding a class or enum value, not editing five `if` chains. | `getId() == ID.Lava`, `instanceof BulletBoss` |
| **Every number has a name** in `Config` or on the type that owns it. | Tuning without hunting through code. | 51, 54, 0.1f, -7, 3, 5, 100, 0.89, 2960, ... |

### Key interfaces (sketch)

```java
// engine
public interface Screen {
    void update(Input input);          // called 60 times a second
    void render(Graphics2D g);         // no state changes
    default void onEnter() {}
    default void onExit() {}
}

public final class Body {
    public float x, y, velX, velY;
    public final int width, height;
    public boolean onGround, hitWall, hitCeiling;   // set by Physics each tick
}

public final class Physics {
    // Moves on X then Y, resolving against solid cells after each axis.
    public static void moveAndCollide(Body body, TileMap map, float gravity, float maxFall) { ... }
}

// game
public abstract class Entity {
    protected final Body body;
    public abstract void update(World world, Input input);
    public abstract void render(Graphics2D g);
    public boolean isAlive() { ... }
}
```

---

## The steps

Phases must be done in order. Within a phase the steps are independent unless noted.

### Phase 0 — Safety net

Nothing here changes game code. Do it first so every later step can be checked and undone.

| # | Step | Done when |
|---|---|---|
| 0.1 | Commit the pending one-line change in `Main.java`, then create a branch for the cleanup. | `git status` shows only the untracked `out/` files and `docs/`. |
| 0.2 | Replace `.gitignore` (`out/`, `bin/`, `build/`, `.gradle/`, `.DS_Store`, `.idea/workspace.xml`) and `git rm -r --cached` the compiled output and `.DS_Store`. | `git status` is clean after a build. |
| 0.3 | Add a Gradle build with the `application` plugin and move sources to `src/main/java`, resources to `src/main/resources`. Pure file moves; no code edits. | `./gradlew run` starts the game. |
| 0.4 | Set the Java version explicitly in the build (17 or 21). | Build passes on that version. |
| 0.5 | Add JUnit and a first **characterisation test** that pins today's behaviour for the things about to be refactored: a player falling onto a tile, walking into a wall, a bullet killing a zombie, a level image producing the expected tiles. Tests that pin a known bug should say so in a comment with the bug ID. | `./gradlew test` passes. |
| 0.6 | Move `Scrolly Test/` out of the root (separate repo or `archive/`). **Done 2026-12-30:** it was deleted, and the game moved from `2D Shooter/src` to `src`. | Root contains only the game, docs, and build files. |

### Phase 1 — Remove what is not used

Deleting first means every later step touches less code.

| # | Step | Done when |
|---|---|---|
| 1.1 | Delete unused classes: `Sync`, `Save`, `Bounds`. | Build passes. |
| 1.2 | Delete unused fields and their loading code: `Main.grass`, the four `Bound*` sprites and sheets, `Handler.maps/readMapWidth/readMapHeight/bull/counter/ii/jj` getters that become unused, `KeyInput.tempPhase/keyDown[5]`, the null `main`/`player` fields on `Zombie`, `Boss`, `Menu`, `HUD`, `KeyInput`, `MouseInput`. | No "unused" warnings for fields in the IDE. |
| 1.3 | Delete commented-out code and debug prints (`"Tick Count"`, `"clear"`, `"Removed health pack."`, `"Special Effect Gained"`). | `grep -n "System.out\|System.err"` shows only intentional startup logging. |
| 1.4 | Delete unused resources: the text map files, `levels/level.png`, and the WAV and `.pkf` files that are never loaded. | `res/` contains only files referenced from code. |
| 1.5 | Delete the unused render-time rectangles in `Stone` and `FloatPlat`, and the static `isDead` on `Zombie` and `Boss`. | Build passes. |

### Phase 2 — Mechanical tidy

No structural change; this makes the later diffs readable.

| # | Step | Done when |
|---|---|---|
| 2.1 | Run one formatter over everything (IntelliJ reformat or Spotless) in a single commit. | No other change in that commit. |
| 2.2 | Create `Config` and move every literal into a named constant: tile size, window size, gravity, speeds, jump strength, damage values, health, points, wave sizes, spawn coordinates, bullet size. | No bare gameplay numbers left in entity or handler code. |
| 2.3 | Rename for meaning: `Handler` → `World`, `object` → `entities`, `counterp` → `spawnPending`, `ii/jj` → `spawnX/spawnY`, `fnt2` → `buttonFont`, `Main.Grass` (sprite) vs `Main.grass` style collisions resolved. | Names say what things are. |
| 2.4 | Move classes to packages that match what they do: `World` out of `com.input`, `MapLoader` out of `com.gui`. Create the empty `engine` and `game` packages. | Package names are truthful. |
| 2.5 | Make fields `private` (and `final` where they never change) wherever nothing outside the class uses them. | Compiler confirms. |

### Phase 3 — Remove static state

The core of the cleanup. Do one static at a time, each in its own commit.

| # | Step | Done when |
|---|---|---|
| 3.1 | **Player state.** Turn `Player.facing/still/jump/jumping/shoot/walking/collided` into instance fields. `KeyInput` and `MouseInput` call methods on the player instance instead. | No `Player.` static access outside `Player`. |
| 3.2 | **Health.** Move `HUD.HEALTH` onto `Player` (`getHealth()`, `damage(n)`, `heal()`). `HUD` reads it from the player it is given. | `HUD` has no static fields. |
| 3.3 | **World lists.** Make `World.entities/tiles/bullets` instance fields. Pass the `World` to entities in `update(world)` rather than storing a handler in each one. | No `Handler.`/`World.` static access anywhere. |
| 3.4 | **Session counters.** Create `GameSession` holding `points`, `killCount`, `levelIndex`, `waveCount`, `enemyCount`. Move the wave logic out of `Main.tick` into `WaveDirector`. | `Main` has no gameplay counters. |
| 3.5 | **Restart.** "Try Again" creates a new `GameSession` and `World` instead of resetting fields by hand. This is where B5 disappears; fix it deliberately in this commit. | Restarting from any level gives a correct level 1. |
| 3.6 | **`Main.player` and `Main.gameState`.** The player is reached through the `World`; state changes go through one method (later the `ScreenManager`). | No mutable statics left on `Main` except, temporarily, sprites. |

### Phase 4 — One physics implementation

Depends on Phase 3.

| # | Step | Done when |
|---|---|---|
| 4.1 | Introduce `Body` and put position, size, and velocity in it for `Player`, `Zombie`, `Boss`, `Bullet`. Remove the shadowed `velX/velY/id/jumping/falling/walking` fields. | Each entity has exactly one set of position and velocity fields. |
| 4.2 | Introduce `TileMap` (2D array by column and row) built by `LevelLoader`; `World` holds it. Keep the tile list for rendering for now. | Solid lookup by cell works; a test covers it. |
| 4.3 | Write `Physics.moveAndCollide` with axis-separated resolution and unit tests for landing, walls, ceilings, and all three entity sizes. | Tests pass for 64-px and 192-px bodies. |
| 4.4 | Switch `Player` to it and delete its four `collide*` methods. Then `Zombie`, then `Boss`, one commit each. This intentionally fixes B7, B8, B15; update the characterisation tests that pinned them. | No `collideLeft/Right/Top/Bottom` left in the codebase. |
| 4.5 | Replace `ID` checks on tiles with `TileType` properties (`solid`, `damagePerTick`) and make pickups a small entity or map object with `onTouch(player)`. | `ID` enum can be deleted. |

### Phase 5 — Assets and animation

| # | Step | Done when |
|---|---|---|
| 5.1 | Create `engine.Assets`: load an image or a strip by path, cache it, throw a clear error naming the missing path. | Unit test for a missing file. |
| 5.2 | Create `engine.Animation` (frames, ticks per frame). Advance it in `update`. | One class replaces the four hand-written frame counters. |
| 5.3 | Replace `Main`'s sprite fields and the body of `init()` with a short asset table. Entities hold their own `Animation`s. | `Main` has no static fields other than constants. |

### Phase 6 — Input and the loop

| # | Step | Done when |
|---|---|---|
| 6.1 | Create `engine.Input`: listeners only set flags and store the mouse position; the loop snapshots it once per tick. | Listeners contain no game logic. |
| 6.2 | `Player.update` reads `Input` for movement, jump, and fire (with a cooldown). Mouse aim converts through `Camera.screenToWorld`. This intentionally fixes B4 and B16. | `KeyInput` and `MouseInput` are deleted. |
| 6.3 | Replace the `CopyOnWriteArrayList`s with `ArrayList`s; remove dead entities and bullets in one pass at the end of `update`. | No concurrent collections. |
| 6.4 | Extract `engine.GameLoop` from `Main.run`: fixed update, one render per iteration, sleep to pace. Start the thread only after construction is complete (B13, B14). | CPU use drops well below one core at idle. |

### Phase 7 — Screens

| # | Step | Done when |
|---|---|---|
| 7.1 | Add `engine.Screen` and `ScreenManager`. Wrap today's gameplay as `PlayScreen` with no other change. | Game plays as before through the manager. |
| 7.2 | Split `Menu` into `TitleScreen`, `HelpScreen`, `PauseScreen`, `GameOverScreen`, sharing a small `Button` class used for both drawing and hit-testing. | `Menu` and the `STATE` enum are deleted. |
| 7.3 | Add `WinScreen` and switch to it instead of throwing (B1). | Finishing level 3 shows a screen. |
| 7.4 | Final check of the boundary: `engine` has no import from `game`. | `grep -r "import com.steve.game" engine/` returns nothing. |

---

## Definition of done

The cleanup is finished when all of these hold:

- [ ] `./gradlew build` passes from a fresh clone, with tests.
- [ ] No mutable `static` fields anywhere (constants only).
- [ ] `engine` compiles on its own, with no reference to `game`.
- [ ] Only the game thread reads or writes game state.
- [ ] Gravity and tile collision exist in exactly one place.
- [ ] No `render` method changes state.
- [ ] No gameplay number appears as a bare literal outside `Config`.
- [ ] `Main` is under about 40 lines: build the window, wire the pieces, start the loop.
- [ ] Restarting, finishing, and pausing all work from any point in a run.

## What this plan deliberately leaves out

These come **after** the cleanup, on top of the new structure: remaining bug fixes not absorbed above (B2, B3, B6, B9–B12, B17), new gameplay, audio, HUD redesign, high scores, performance work, packaging. They are listed in [IMPROVEMENTS.md](IMPROVEMENTS.md).

## Rough size

| Phase | Effort |
|---|---|
| 0 Safety net | 2–3 hours |
| 1 Remove unused | 1 hour |
| 2 Mechanical tidy | 2–3 hours |
| 3 Remove statics | 1–2 days |
| 4 Physics | 1 day |
| 5 Assets and animation | half a day |
| 6 Input and loop | half a day |
| 7 Screens | half a day |

Phases 0–2 are low risk and can be done in one sitting. Phase 3 is where the design actually changes; everything after it gets easier because of it.
