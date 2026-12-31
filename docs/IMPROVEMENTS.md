# Improvements — Steve's Nightmare (2D Shooter)

Things worth doing that are not defects. Defects are in [BUGS.md](BUGS.md) and are only referenced here by ID where an improvement would also remove one. For how the code is organised today see [ARCHITECTURE.md](ARCHITECTURE.md).

Effort is a rough guide: **S** is under an hour, **M** is an afternoon, **L** is several sessions.

## Summary

| # | Improvement | Area | Effort | Payoff |
|---|---|---|---|---|
| 1 | Add a Gradle build and a runnable jar | Project | S | Anyone can build and run it without IntelliJ |
| 2 | Clean up what git tracks | Project | S | Small clones, quiet `git status` |
| 3 | Write a real README | Project | S | The repo explains itself |
| 4 | Confirm asset licences and add credits | Project | S | Safe to publish |
| 5 | One shared physics and collision implementation | Code | M | Removes three copies; fixes B7, B8, B15 in one place |
| 6 | Replace static global state with owned objects | Code | L | Makes reset, testing, and new features straightforward |
| 7 | Asset manager instead of 50 static fields | Code | M | Adding a sprite becomes one line |
| 8 | Screen/state objects instead of `if (gameState == ...)` chains | Code | M | Each screen owns its update, drawing, and input |
| 9 | Tidy naming, packages, and dead code | Code | S | Easier to navigate |
| 10 | Input as held-key state, read in `tick` | Code | M | Smooth movement; removes the input thread races |
| 11 | Frame pacing and animation timing | Engine | S | Stops using a full CPU core; consistent animation |
| 12 | Cut memory and per-frame work | Engine | M | About 90 MB less RAM; scales to bigger levels |
| 13 | Data-driven levels and spawns | Content | M | New levels without touching Java |
| 14 | Gameplay depth | Game | L | Makes it a game rather than a demo |
| 15 | Audio | Game | M | Currently silent |
| 16 | HUD, menus, and window | UX | M | Looks finished |
| 17 | Save data and high scores | Game | S | Gives the empty `Save` class a purpose |
| 18 | Automated tests and CI | Quality | M | Protects the physics and wave logic from regressions |

---

## Project and tooling

### 1. Add a Gradle build and a runnable jar

The project only builds through IntelliJ module files (`.iml`), and the language level is set to Java 7 on a JDK 8. A minimal Gradle build with the `application` plugin would give `./gradlew run` and `./gradlew jar`, and a standard layout (`src/main/java`, `src/main/resources`) so resources are packaged automatically. Later, `jpackage` can produce a double-clickable app.

This is also the moment to pick a current Java version (17 or 21). Nothing in the code depends on old APIs.

### 2. Clean up what git tracks

- Replace `.gitignore` with rules for `out/`, `bin/`, `build/`, `.gradle/`, `.DS_Store`, and `.idea/workspace.xml`, then `git rm --cached` the files already tracked.
- Remove the unused audio (56 MB of the 68 MB in `res/sounds`) and the leftover text-map resources listed in BUGS.md B19.
- Move `Scrolly Test/` to its own repository or an `archive/` folder so the root is just the game. (Done 2026-12-30: it was deleted.)

Removing files does not shrink existing history. Rewriting history to drop the WAVs would, but it changes every commit hash, so only do it if clone size matters to you.

### 3. Write a real README

The README is three lines. It should have: a screenshot or GIF, how to build and run, the controls (WASD, Space, mouse, Esc, Q), the level colour key from ARCHITECTURE.md, and credits.

### 4. Confirm asset licences and add credits

`Sync.java` carries its LWJGL BSD licence header, which is fine. The origin of the music, sprites, and background image is not recorded anywhere in the repo. Before publishing or sharing a build, note where each came from and under what terms, and replace anything you do not have rights to.

---

## Code structure

### 5. One shared physics and collision implementation

`Player`, `Zombie`, and `Boss` each have their own copy of gravity, the four edge-sensor methods, and the tile loop, and the copies have drifted (different snap-out maths, different side effects). Pull this into `GameObject` or a small `Physics` helper:

- `moveAndCollide(tiles)` that integrates velocity, resolves X and Y separately, and reports `onGround`, `hitWall`, `hitCeiling`.
- Resolve one axis at a time (move X, fix X overlaps; move Y, fix Y overlaps). This is simpler and more robust than four sensor rectangles, and it removes the corner cases where two sensors fire at once.
- Subclasses then only decide what to do with the result (player: allow jump when `onGround`; zombie: hop when `hitWall`).

Doing this fixes B7, B8, and B15 as a side effect and is the single highest-value refactor in the codebase.

### 6. Replace static global state with owned objects

Most communication goes through statics: `Main.player`, `Main.gameState`, `HUD.HEALTH`, `Handler.object/tile/bullet`, `Handler.killCount/points/levelCount`, and seven static flags on `Player`. This is why restarting the game is hard to get right (B5) and why a second player or a second world would be impossible.

Suggested shape:

- `World` (today's `Handler`) owns instance lists of entities, tiles, and bullets, plus the current level.
- `GameSession` owns score, wave, level index, and the `World`. "Try Again" becomes `session = new GameSession()`.
- `Player` owns its own health, facing, and animation state as instance fields.
- Entities receive the `World` they live in; they stop reaching for `Main.*`.

This is the largest change here. It is much easier after item 5, and it can be done one static at a time.

### 7. Asset manager instead of 50 static fields

`Main` declares about 50 static sprite and sheet fields and `init()` is 125 lines of loading. Replace with a small `Assets` class: a map from name to frames, loaded from a list (`"player/walkRight", 5 frames, 64×64`). Add an `Animation` class (frames, ticks per frame, current index) so `Player`, `Zombie`, `Boss`, and `Lava` stop each carrying their own counter and modulo logic. Fail loudly with the missing path when a resource is not found.

### 8. Screen objects instead of state `if` chains

`Main.tick`, `Main.render`, `Menu.render`, and `Menu.mouseReleased` each switch on `gameState`. Give each state a class implementing a small interface (`update()`, `render(g)`, `onClick(x, y)`, `onKey(code)`): `TitleScreen`, `PlayScreen`, `PauseScreen`, `HelpScreen`, `GameOverScreen`, and a new `WinScreen`. The two near-identical Help screens collapse into one that remembers where to go back to. A simple `Button` class (rectangle, label, action) removes the hard-coded coordinates that are currently duplicated between drawing and hit-testing.

### 9. Tidy naming, packages, and dead code

- `Handler` is the game world but lives in `com.input`; `MapLoader` loads images but lives in `com.gui`. Move them to something like `com.world`.
- Fields named `ii`, `jj`, `counterp`, `r`, `fnt2`, and the `ID`-enum checks mixed with `instanceof` make the code harder to follow than it needs to be. Prefer one mechanism; polymorphism (`tile.onPlayerTouch(player)`) would remove most of the `ID` checks.
- Delete what is unused: `Sync`, `Bounds`, the `Bound*` sprites, commented-out blocks, the debug `System.out`/`System.err` prints in `Player`.
- Replace magic numbers with named constants: tile size 51×54, gravity 0.1, jump −7, walk speed 3, bullet speed 5, damage values, window size.

### 10. Input as held-key state, read in `tick`

Today key and mouse events run on the AWT thread and write velocities and static flags straight into the player. Instead, have the listeners only record state (`left`, `right`, `jump`, `fire`, mouse position), and let `Player.tick` read it:

- `velX = (right ? speed : 0) - (left ? speed : 0)` gives correct behaviour when both keys overlap.
- Fire rate becomes a cooldown counted in ticks rather than the OS key-repeat rate.
- All game state is then touched by one thread, so the `CopyOnWriteArrayList`s (which copy the whole array on every add and remove) can become plain `ArrayList`s.

---

## Engine and performance

### 11. Frame pacing and animation timing

Render once per tick, or sleep until the next tick is due, so the loop does not spin. Count rendered frames for the FPS readout. Drive animations from tick counts so they play at the same speed on every machine. If you want movement to stay smooth at other refresh rates later, interpolate render positions between ticks rather than changing the fixed timestep.

### 12. Cut memory and per-frame work

- **Background image**: `Background.png` is 7203×2700, which decodes to about 78 MB in memory. A smaller image that tiles horizontally, drawn with a parallax factor, would look better and cost a few megabytes.
- **Music**: `Clip` loads the whole 12 MB WAV into memory. Stream it through a `SourceDataLine`, or use a shorter loop.
- **Culling**: draw only tiles and entities inside the camera view.
- **Tile lookup**: store tiles in a 2D array indexed by column and row. Collision then checks the handful of cells an entity overlaps instead of every tile, and bullet-versus-tile becomes a single lookup.
- **Per-frame allocation**: `Menu.render` creates new `Font` objects every frame, and `Stone`/`FloatPlat.render` build four unused `Rectangle`s per tile per frame. Create fonts once; delete the rectangles.

None of this is urgent at the current level size. It matters as soon as levels get bigger.

---

## Content and gameplay

### 13. Data-driven levels and spawns

- Add pixel colours for zombie spawn points and the boss spawn, so enemies appear where the level designer intends.
- Replace the three hard-coded `level1/2/3` fields and the `if (levelCount == ...)` chain with a list of levels. A small text or JSON file per level can carry what the image cannot: wave sizes, enemy mix, music, background.
- Honour the player spawn on every level.
- Crop the level images to their real size, or read the level bounds from the image, and use those bounds for the camera and the fall limit instead of the window height.

### 14. Gameplay depth

Roughly in order of value for effort:

- **Feedback**: hit flash, brief invulnerability after taking damage, a death animation, a "Wave 2" banner, kill counter for the current wave.
- **Shooting feel**: fire cooldown, muzzle position at the gun, bullet range, bullets that match their hitbox.
- **Jump feel**: coyote time and jump buffering (a few ticks of leniency either side of leaving a ledge or landing).
- **Enemies**: a fast weak type and a slow tough type; zombies that take two hits; simple ledge awareness so they do not walk into lava or stall under platforms.
- **Boss**: health bar, a telegraphed attack pattern with gaps, contact damage.
- **Pickups**: the health pack already sets an unused `hasSpecialEffect` flag. Give it a purpose (short damage boost or rapid fire) or add a separate pickup for it.
- **Hazards**: make lava affect enemies too, or make it instantly lethal with a respawn.
- **Camera**: clamp to level edges and add slight smoothing or look-ahead in the facing direction.

### 15. Audio

Turn the music on (with a mute key), and add short effects for shooting, zombie death, player hurt, pickup, and wave clear. A tiny `Audio` class that preloads clips by name and plays them without spawning a thread per sound is enough.

### 16. HUD, menus, and window

- Draw the HUD in screen space (fixed corner) rather than above the player's head, and add wave, level, and enemies remaining.
- Centre the title-screen buttons like the pause menu; add hover highlighting and keyboard navigation.
- Make the window non-resizable, or scale the game to the window. Size the canvas rather than the frame so the playable area is exactly 1000×800.
- Request keyboard focus on start, and pause automatically when the window loses focus.
- List every control on the Help screen.
- Enable text and image antialiasing hints for cleaner menus.

### 17. Save data and high scores

`Save` exists as an empty `Serializable` class. The smallest useful version stores the top five scores in a properties file under the user's home directory and shows them on the title and Game Over screens. Avoid Java serialization for this; a plain text format is simpler and survives code changes.

---

## Quality

### 18. Automated tests and CI

The game logic can already be exercised without a window: `Player`, `Zombie`, `Boss`, `Bullet`, and `Handler` can be constructed and ticked headlessly (that is how several entries in BUGS.md were confirmed). After items 5 and 6 this becomes clean enough to keep as JUnit tests:

- collision: landing, walls, ceilings, corner cases, per entity size;
- wave and level progression, including the end of the game and restart;
- level loading: each pixel colour produces the right tile at the right place;
- bullets: lifetime, cap, who they can hit.

Add a GitHub Actions workflow that runs `./gradlew build` on every push. Optionally add a formatter (Spotless) so the mixed indentation and blank-line runs get normalised once and stay that way.

---

## Suggested sequence

1. **Foundation (items 1–3)**: build file, gitignore, README. An hour or two, and everything after is easier.
2. **Correctness**: fix the High bugs in BUGS.md, doing item 5 as the way to fix the physics ones.
3. **Structure (items 10, 7, 8, then 6)**: each step is independently shippable and each makes the next smaller.
4. **Polish (items 11, 13, 15, 16, 17)**: the game starts to feel finished here.
5. **Depth (item 14) and scale (item 12)**: as far as you want to take it.
6. **Tests (item 18)** alongside steps 2 and 3, not after.
