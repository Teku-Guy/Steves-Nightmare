# Steve's Nightmare

#### Java Final Project 2D Shooter
---
This is a 2D Shooter Sidescroller game being developed by Gustavo & Jessus.

## Build and run

`build.sh` is a bash script. It needs a JDK (Java 8 or newer) with `javac`, `java` and `jar` on the `PATH`. From the repository root:

```sh
./build.sh          # compile into build/classes
./build.sh run      # compile, then start the game
./build.sh jar      # compile, then package build/2d-shooter.jar
./build.sh clean    # delete build/
```

Anything after `run` is passed to the JVM. For example, `./build.sh run -Dshooter.mute=true` starts the game without the background music.

The jar holds the game and its resources, so it runs on its own: `java -jar build/2d-shooter.jar` (put `-Dshooter.mute=true` before `-jar` to mute it).

The project also opens in IntelliJ IDEA, where the main class is `com.game.Main`.
