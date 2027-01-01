package com.input; /**
 * Created by Gustavo_Muratalla on 5/10/16.
 */

import com.entity.*;
import com.entity.tiles.*;
import com.game.Main;

import java.awt.Graphics;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

public class Handler {

    public static List<GameObject> object = new CopyOnWriteArrayList<GameObject>();
    public static List<Tile> tile = new CopyOnWriteArrayList<Tile>();
    public static List<Bullet> bullet = new CopyOnWriteArrayList<Bullet>();
    public static final int MAX_PLAYER_BULLETS = 5;

    public static int killCount = 0;
    public static int points = 0;
    public static int levelCount = 0;
    /** The zombies' map of the loaded level: where they can stand and how to get between those places. */
    public static NavGraph nav;
    /** The boss's own map: it is bigger and jumps higher, so it fits and lands in different places. Built when it appears. */
    public static NavGraph bossNav;
    private static final int BOSS_START_GAP = 400;   // px between the boss and the player when the fight starts
    /** Bottom edge of the lowest tile in the loaded level, in pixels. */
    public static int levelHeight = 16 * 54;
    /** Right edge of the rightmost tile in the loaded level, in pixels. Levels start at x = 0. */
    public static int levelWidth = 43 * 51;

    /** Game ticks since the program started; animations that have no tick of their own read this. */
    public static int ticks = 0;

    // Enemies spawn at least this far from the player, and no further than this if there is room.
    private static final int SPAWN_MIN_DISTANCE = 400;
    private static final int SPAWN_MAX_DISTANCE = 1200;

    private Random r = new Random();

    public void tick() {
        ticks++;
        if (nav != null && Main.player != null) nav.update(Main.player);   // re-plan when the player changes platform
        if (bossNav != null && Main.player != null) bossNav.update(Main.player);

        // Objects and bullets remove themselves while ticking. Looping over the lists' snapshots
        // means a removal cannot make the loop skip the next entry.
        for (GameObject tempObject : object) {
            tempObject.tick();
        }
        for (Bullet bulletObject : bullet) {
            bulletObject.tick();
        }


    }

    public void render(Graphics g) {
        /*System.out.println(levelCount);
        if (levelCount == 1) {
            LoadImageLevel(Main.level1);
        } else if (levelCount == 2) {
            LoadImageLevel(Main.level2);
        } else if (levelCount == 3) {
            LoadImageLevel(Main.level3);
        }*/

        // Back to front: the level, then the characters, then the shots.
        for (int i = 0; i < tile.size(); i++) {
            Tile tempTile = tile.get(i);
            tempTile.render(g);
        }
        for (int i = 0; i < object.size(); i++) {
            GameObject tempObject = object.get(i);
            tempObject.render(g);
        }
        for (int i = 0; i < bullet.size(); i++) {
            Bullet tempBullet = bullet.get(i);
            tempBullet.render(g);
        }


    }
    public boolean canShoot() {
        int live = 0;
        for (Bullet b : bullet)
            if (!(b instanceof BulletBoss)) live++;
        return live < MAX_PLAYER_BULLETS;
    }

    public void makeWave(int enemy_count) {
        int w = 64, h = 64;
        List<Point> spots = standingSpots(w, h);
        if (spots.isEmpty()) return;               // no level loaded
        float px = Main.player.getX() + Main.player.getBounds().width / 2f;
        float py = Main.player.getY() + Main.player.getBounds().height / 2f;

        // Prefer spots a short walk from the player; if the level has none, take any that is not on top of them.
        List<Point> near = new ArrayList<Point>(), far = new ArrayList<Point>();
        for (Point p : spots) {
            double d = Math.hypot(p.x + w / 2f - px, p.y + h / 2f - py);
            if (d < SPAWN_MIN_DISTANCE) continue;
            far.add(p);
            if (d <= SPAWN_MAX_DISTANCE) near.add(p);
        }
        List<Point> pick = !near.isEmpty() ? near : !far.isEmpty() ? far : spots;

        for (int i = 0; i < enemy_count * 2; i++) {
            Point p = pick.get(r.nextInt(pick.size()));
            int x = p.x + r.nextInt(31) - 15;      // spread zombies that share a spot
            if (!isFree(x, p.y, w, h)) x = p.x;
            addObject(new Zombie(x, p.y, w, h, this, ID.Zombie));
        }
    }

    /** Spawns the boss in the arena at the right-hand end of level 3, standing on its floor. */
    public void spawnBoss() {
        int w = 192, h = 192;
        Point best = new Point(2800, 14 * 54 - h);
        double bestD = Double.MAX_VALUE;
        for (Point p : standingSpots(w, h)) {      // the free spot closest to the middle of the arena
            double d = Math.hypot(p.x - 2800, p.y - (14 * 54 - h));
            if (d < bestD) { bestD = d; best = p; }
        }
        Boss boss = new Boss(best.x, best.y, w, h, this, ID.Boss);
        addObject(boss);
        bossNav = NavGraph.build(new Boss(0, 0, w, h, this, ID.Boss));   // a test boss, never added to the game
        bringPlayerToBoss(boss);
    }

    /** The fight starts face to face: unless the player already stands on the boss's floor, put them on it, a short run away. */
    private void bringPlayerToBoss(Boss boss) {
        GameObject player = Main.player;
        if (player == null || nav == null) return;
        Rectangle bossBox = boss.getBounds(), playerBox = player.getBounds();
        float bossMiddle = bossBox.x + bossBox.width / 2f;
        float half = playerBox.width / 2f;
        // The floor under the boss, as a player-sized body sees it.
        NavGraph.Platform floor = nav.platformAt(bossMiddle - half, bossBox.y + bossBox.height - playerBox.height);
        if (floor == null) return;
        boolean alreadyThere = nav.platformAt(player.getX(), player.getY()) == floor && !playerBox.intersects(bossBox);
        if (alreadyThere) return;

        // BOSS_START_GAP to the left or to the right of the boss, whichever side has the room.
        float left = Math.max(floor.xMin, bossMiddle - BOSS_START_GAP - half);
        float right = Math.min(floor.xMax, bossMiddle + BOSS_START_GAP - half);
        boolean useLeft = bossMiddle - left >= right - bossMiddle;
        player.setX(useLeft ? left : right);
        player.setY(floor.y);
        player.setVelX(0);
        player.setVelY(0);
    }

    /** True when a box of this size touches no solid tile and no lava. */
    public boolean isFree(int x, int y, int w, int h) {
        Rectangle box = new Rectangle(x, y, w, h);
        for (Tile t : tile)
            if ((t.getId() == ID.Tile || t.getId() == ID.Lava) && box.intersects(t.getBounds())) return false;
        return true;
    }

    /** Every place where something w by h can stand: centred on top of a solid tile, with free space around it. */
    public List<Point> standingSpots(int w, int h) {
        List<Point> spots = new ArrayList<Point>();
        for (Tile t : tile) {
            if (t.getId() != ID.Tile) continue;
            int x = t.getX() + (t.width - w) / 2, y = t.getY() - h;
            if (y >= 0 && isFree(x, y, w, h)) spots.add(new Point(x, y));
        }
        return spots;
    }

    public boolean hasBoss() {
        for (GameObject o : object)
            if (o.getId() == ID.Boss) return true;
        return false;
    }

    public void clearEnemies() {
        for (int i = 0; i < object.size(); i++) {
            GameObject tempObject = object.get(i);
            if (tempObject.getId() != ID.Player) {
                object.remove(i);
                i--;

//                //This removes the player after they lost
//                if(Main.gameState != Main.STATE.End)
//                    addObject(new Player((int)tempObject.getX(), (int)tempObject.getY(), 32, 32, this,ID.Player));
            }
        }
    }

    public void kill(GameObject z) {
        if(z != Main.player) {
            killCount++;
            points += 100;
        }
        removeObject(z);
    }

    public void clearBullet(Bullet b) {
        bullet.remove(b);
    }

    public void addObject(GameObject object) {
        this.object.add(object);
    }

    public void addBullet(Bullet bullet) {
        this.bullet.add(bullet);
    }

    public void removeObject(GameObject object) {
        this.object.remove(object);
    }


    public void addTile(Tile newTile) {
        tile.add(newTile);
    }

    public void LoadImageLevel(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();

        //System.out.println("Width: " + w + "Height: "+ h);
        int tilesBefore = tile.size();

        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                int pixel = image.getRGB(i, j);
                int red = (pixel >> 16) & 0xff;
                int green = (pixel >> 8) & 0xff;
                int blue = (pixel) & 0xff;

                if (red == 0 && green == 255 && blue == 0)
                    addTile(new Grass((i * 51), (j * 54), 51, 54, true, ID.Tile));

                if (red == 0 && green == 0 && blue == 255)
                    addTile(new FloatPlat((i * 51), (j * 54), 51, 54, true, ID.Tile));

                if (red == 255 && green == 255 && blue == 255)
                    addTile(new Stone((i * 51), (j * 54), 51, 54, true, ID.Tile));

                if(red == 255 && green == 255 && blue == 0)
                    addTile(new HealthPack((i * 51), (j * 54), 32, 32, true, ID.HealthPack));

                if(red == 255 && green == 0 && blue == 0)
                    addTile(new Lava((i * 51), (j * 54), 51, 54, true, ID.Lava));

                // The grey pixel is where the player starts, on every level.
                if (red == 100 && green == 100 && blue == 100) {
                    Main.player.setX(i * 51);
                    Main.player.setY(j * 54);
                    Main.player.setVelX(0);
                    Main.player.setVelY(0);
                }
            }
        }

        // The images are larger than the maps drawn in them, so measure the tiles, not the image.
        int bottom = 0, right = 0;
        for (int i = tilesBefore; i < tile.size(); i++) {
            Tile t = tile.get(i);
            bottom = Math.max(bottom, t.getY() + t.height);
            right = Math.max(right, t.getX() + t.width);
        }
        if (bottom > 0) levelHeight = bottom;
        if (right > 0) levelWidth = right;

        nav = NavGraph.build(new Zombie(0, 0, 64, 64, this, ID.Zombie));   // a test zombie, never added to the game
        bossNav = null;                            // built when a boss appears

    }

}




