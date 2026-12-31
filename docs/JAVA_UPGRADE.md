# Java upgrade plan — Steve's Nightmare

How to move the project from Java 8 (language level 7) to a current Java, what breaks, and what the newer language buys you.

Related docs: [REDUCTION_PLAN.md](REDUCTION_PLAN.md) (this upgrade is its step R13), [CLEANUP_PLAN.md](CLEANUP_PLAN.md) (phase 0.4), [BUGS.md](BUGS.md).

## Short version

- **The game already compiles and starts on Java 27 with no source changes.** The upgrade is configuration, not porting.
- The only code that could not move forward was `Scrolly Test/`, because the Applet API no longer exists in JDK 26 and later. It was deleted from the repo on 2026-12-30.
- The real payoff is language features (lambdas, records, `var`, switch expressions) that the reduction plan depends on.

## Where things stand (checked 2026-12-28)

| | |
|---|---|
| Project SDK in `.idea/misc.xml` | 1.8 |
| Language level in `.idea/misc.xml` | 7 (no lambdas, no `var`, no records) |
| Latest Java release | **27**, released 2026-09-15. Not an LTS; supported until 28 arrives in March 2027. |
| Latest LTS release | **25** |
| JDKs installed on this machine | 8, 21, 24, 25, 26 (in `/Library/Java/JavaVirtualMachines`) and 27 (Homebrew `openjdk@27`) |

### What was tested

| Test | Result |
|---|---|
| Compile the game unchanged on JDK 21, 25, 26, 27 | Compiles on all four |
| Launch the game on JDK 27 | Loads all assets, reaches the title screen, loop runs at 60 ticks/s |
| Compile with `--release 7` on JDK 26 | **Error:** release 7 not supported |
| Compile with `--release 8` on JDK 26 | Works, with "source value 8 is obsolete and will be removed" warnings |
| Compile `Scrolly Test` on JDK 21 and 25 | Compiles, with an Applet "marked for removal" warning |
| Compile `Scrolly Test` on JDK 26 | **Error:** `package java.applet does not exist` |

Not tested: playing through the game on a new JDK, and anything on Windows or Linux.

## Which version to target

Two reasonable choices:

| | Java 25 (LTS) | Java 27 (latest) |
|---|---|---|
| Support | Years | Until March 2027, then you move to 28 |
| Other people can build it | Most likely to have it installed | Less likely |
| Language features this project would use | All of them | Same; nothing in 26 or 27 is needed here |
| Upgrade cadence | Every two years | Every six months |

**Recommendation: set the language level to 25 and build with whichever JDK you like, including 27.** Code written for 25 runs on 27. You get long support and lose nothing, because every feature listed below landed in 25 or earlier. If you specifically want to track the newest release, target 27 and expect to bump the version twice a year.

## Steps

### 1. Point the project at the new JDK

Without a build tool, this is three IntelliJ settings (File → Project Structure):

- **Project SDK**: pick the installed JDK (25 or 27).
- **Project language level**: match it.
- **Module `Steves-Nightmare`**: language level "Project default".

That rewrites `languageLevel` and `project-jdk-name` in `.idea/misc.xml`. Commit that file once so the setting is shared.

With Gradle (cleanup plan step 0.3), the version lives in the build file instead and IntelliJ follows it:

```kotlin
java {
    toolchain { languageVersion = JavaLanguageVersion.of(25) }
}
```

The Gradle version must support the JDK you choose. Check Gradle's Java compatibility table before picking 27; very new JDKs sometimes need a Gradle release that is only weeks old.

### 2. Rebuild and run

Delete `out/` first. It holds class files compiled for Java 7/8 and mixing them with new ones is a source of confusing errors. Then build and play one wave.

### 3. Deal with `Scrolly Test`

**Nothing left to do: `Scrolly Test` was deleted from the repo on 2026-12-30.** The original options are kept below for reference.

It extends `java.applet.Applet`, which was removed in JDK 26. Options, in order of effort:

1. **Move it out of this repo** (already suggested in the cleanup plan). It is a separate prototype and nothing uses it.
2. Leave it in place but out of the build, with a note that it needs JDK 25 or earlier.
3. Port it: change `extends Applet` to a `JPanel` in a `JFrame`, move `init()` into the constructor, and add a `main`. About 20 lines. Only worth it if you want to keep running it.

### 4. Clear the new compiler warnings

Compiling with `-Xlint:all` on JDK 27 reports these. None stops the build.

| Count | Warning | Where | Fix |
|---:|---|---|---|
| 61 | Static member accessed through an instance (`handler.tile`, `main.gameState`, `e.BUTTON1`, ...) | Throughout | Use the class name, or remove the statics (cleanup plan phase 3 removes most of these) |
| 19 | Dangling doc comment | Files that start `package com.x;/** Created by ... */` | Move the comment below the imports onto the class, or change `/**` to `/*` |
| 7 | Serializable class with non-serializable field | `Main` (it extends `Canvas`, which is `Serializable`) | Mark the fields `transient`, or ignore; the game never serializes itself |
| 3 | Lossy implicit cast in compound assignment (`+=` mixing `float`/`double`/`long`) | `Player.java:142,168` (`HUD.HEALTH -= .5`) and `Sync.java:170` | Write the literals as floats (`.5f`); the `Sync` one disappears when that file is deleted |
| 1 | `this` escapes from constructor | `Main` passes itself to listeners and `Window` before it is fully built | Fixed by starting the game from `main()` after construction (BUGS.md B13) |

Most of these go away as a side effect of the reduction and cleanup work, so do not spend time on them first.

### 5. Things to check by playing

These are behaviours that changed in the Java runtime between 8 and now. The game starts fine on 27, but these need eyes. The descriptions of the runtime changes here are from general Java knowledge, not from tests on this project:

- **Rendering pipeline on macOS.** Newer JDKs draw through Metal rather than OpenGL on macOS. `Main.main` sets `sun.java2d.opengl=true`, but it does so after the window is created, so it has never had any effect; delete it rather than carry it forward. Watch for tearing or stutter; if you see any, call `Toolkit.getDefaultToolkit().sync()` after `bs.show()`.
- **HiDPI scaling on Windows.** Since Java 9 the runtime scales windows by the system display scale. At 150% the 1000×800 window becomes 1500×1200 on screen and sprites are upscaled, which can look soft. If so, set the interpolation hint to nearest-neighbour for a crisp pixel look.
- **Frame pacing.** The render loop is uncapped (BUGS.md B14). A different pipeline can change how fast it spins, which changes animation speed because animations advance per rendered frame. Fixing B14 removes the dependency.
- **Audio.** Not exercised today because the music is never started. Test it when it is turned on.

## What the newer language gives you

This is the reason to upgrade. Each row is something the current language level (7) cannot do.

| Feature | Since | Use in this project |
|---|---|---|
| Lambdas and method references | 8 | `object.removeIf(o -> o.getId() != ID.Player)` replaces both `clearEnemies` and `clearAll`; menu buttons carry their action as a `Runnable` |
| `var` | 10 | Shorter local declarations in loops and collision code |
| Switch expressions | 14 | Key handling and the level colour table: `switch (key) { case VK_A -> walk(-1); case VK_D -> walk(1); ... }` |
| Text blocks | 15 | Multi-line Help screen text |
| Records | 16 | `record Button(String label, int x, int y, Runnable action) {}` for the menu; spawn points; tile definitions |
| Pattern matching for `instanceof` | 16 | `if (obj instanceof Zombie z) z.hurt();` with no cast |
| Sealed types and pattern `switch` | 17, 21 | Optional: exhaustive handling of tile or entity kinds without the `ID` enum |
| Unnamed variables (`_`) | 22 | Unused lambda and catch parameters |

Runtime benefits you get without changing code: faster startup, better garbage collection defaults, and `jpackage` (since 14) for building a double-clickable app with a bundled runtime, so players do not need Java installed.

## Where this fits in the overall order

Do it early. It is step R13 in the reduction plan and phase 0.4 in the cleanup plan, and several reductions (the table-driven menu, the trimmed `Handler`) are only short because of lambdas and records.

1. Cleanup plan phase 0 (branch, `.gitignore`, build file).
2. **This upgrade**: steps 1–3 above. Half an hour.
3. Reduction plan R1–R12, using the new language features as you go.
4. Warnings (step 4 above): whatever is left after the reduction.
5. Runtime checks (step 5 above) once, at the end, on each OS you care about.

## Staying current afterwards

- **Tracking LTS (25):** next move is to the following LTS when it arrives. Nothing to do until then except JDK patch updates.
- **Tracking latest (27):** a new release every March and September. With no dependencies and no removed APIs in use, each bump should be a one-line version change plus a rebuild. Read the "removed APIs" section of each release's notes before bumping; that is how the Applet removal would have shown up.
- Add a CI build (IMPROVEMENTS.md item 18) so a version bump is verified automatically.
