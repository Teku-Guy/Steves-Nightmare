package com.entity;

import com.entity.tiles.Tile;
import com.input.Handler;

import java.awt.Rectangle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * What the zombies know about a level: where they can stand and how to get from one such place to another.
 *
 * A Platform is a stretch of floor a zombie can walk along. A Link is one move that takes a zombie
 * from one platform to another: walking off the end, or jumping while walking left or right.
 * Links are one-way, because a zombie can drop down a step that it cannot jump back up.
 *
 * The graph is built once for one size of body (zombies and the boss each have their own). After that,
 * one search outward from the platforms next to the player tells every platform which move to make
 * next, and each enemy just looks that up.
 */
public class NavGraph {

    /** A stretch of floor. The numbers are positions of a zombie's top-left corner while it stands there. */
    public static class Platform {
        public final int id, y, xMin, xMax;

        Platform(int id, int y, int xMin, int xMax) {
            this.id = id;
            this.y = y;
            this.xMin = xMin;
            this.xMax = xMax;
        }
    }

    /** One move from a platform to another. */
    public static class Link {
        public final Platform from, to;
        public final boolean jump;           // false: just keep walking and drop off the end
        public final int dir;                // -1 walk left, +1 walk right, during the whole move
        public final int takeMin, takeMax;   // a jump works when started anywhere in this range of x

        Link(Platform from, Platform to, boolean jump, int dir, int takeMin, int takeMax) {
            this.from = from;
            this.to = to;
            this.jump = jump;
            this.dir = dir;
            this.takeMin = takeMin;
            this.takeMax = takeMax;
        }
    }

    private static final int SAMPLE_STEP = 4;      // try a jump every 4 px along a platform
    private static final int MIN_TAKEOFF = 8;      // ignore jumps that work from less than 8 px of floor
    private static final int MAX_MOVE_TICKS = 400; // longer than any jump or fall in a level

    private final List<Rectangle> solid = new ArrayList<Rectangle>();
    private final List<Platform> platforms = new ArrayList<Platform>();
    private final List<List<Link>> linksInto = new ArrayList<List<Link>>();   // by platform id
    private final int width, height;
    private final int shotRange;         // how far the enemy's shots carry; 0 if it does not shoot

    private boolean[] goal;      // by platform id: true where an enemy stops travelling and closes in on the player
    private Link[] nextMove;     // by platform id: first move of the shortest route to a goal

    /**
     * Builds the graph for the tiles that are loaded now. The tester is an enemy of the kind the graph
     * is for; it is never added to the game. Its size decides the platforms, its movement the links,
     * and the range of its shots where it settles when it cannot get to the player.
     */
    public static NavGraph build(Enemy tester) {
        NavGraph graph = new NavGraph(tester.width, tester.height, tester.shotRange());
        graph.findPlatforms();
        graph.findLinks(tester);
        return graph;
    }

    private NavGraph(int width, int height, int shotRange) {
        this.width = width;
        this.height = height;
        this.shotRange = shotRange;
    }

    // ---------------------------------------------------------------- building

    /** A body can stand at (x, y) when it touches no solid tile and has one under its feet. */
    private boolean canStand(int x, int y) {
        return !touchesSolid(new Rectangle(x, y, width, height))
                && touchesSolid(GameObject.feet(x, y, width, height));
    }

    private boolean touchesSolid(Rectangle box) {
        for (Rectangle tile : solid)
            if (box.intersects(tile)) return true;
        return false;
    }

    /** Step 1: slide a body along the top of every row of tiles and collect the stretches where it can stand. */
    private void findPlatforms() {
        int left = Integer.MAX_VALUE, right = Integer.MIN_VALUE;
        TreeSet<Integer> tops = new TreeSet<Integer>();
        for (Tile tile : Handler.tile) {
            if (tile.getId() != ID.Tile) continue;
            solid.add(tile.getBounds());
            tops.add(tile.getY());
            left = Math.min(left, tile.getX());
            right = Math.max(right, tile.getX() + tile.width);
        }
        for (int top : tops) {
            int y = top - height;
            if (y < 0) continue;                         // above the top of the level
            int start = -1;
            for (int x = left - width; x <= right + 1; x++) {
                boolean ok = x <= right && canStand(x, y);
                if (ok && start < 0) start = x;
                if (!ok && start >= 0) {
                    platforms.add(new Platform(platforms.size(), y, start, x - 1));
                    linksInto.add(new ArrayList<Link>());
                    start = -1;
                }
            }
        }
    }

    /**
     * Step 2: find the moves. A test body that nobody sees is run through the real movement code:
     * walk off each end of each platform, and jump from along the platform in both directions.
     * Wherever it lands is where a real enemy would land.
     */
    private void findLinks(Enemy tester) {
        for (Platform from : platforms) {
            for (int dir = -1; dir <= 1; dir += 2) {
                int edge = dir < 0 ? from.xMin : from.xMax;
                Platform to = tryMove(tester, from, edge, dir, false);
                if (to != null && to != from) addLink(new Link(from, to, false, dir, edge, edge));

                // Jumps: try every few pixels. Where the landing place changes between two tries,
                // go back and try each pixel in between, so the ends of every range are exact.
                runTo = null;
                int lastX = from.xMin;
                Platform lastTo = tryMove(tester, from, lastX, dir, true);
                extendRun(from, dir, lastX, lastTo);
                while (lastX < from.xMax) {
                    int x = Math.min(lastX + SAMPLE_STEP, from.xMax);
                    to = tryMove(tester, from, x, dir, true);
                    if (to != lastTo)
                        for (int between = lastX + 1; between < x; between++)
                            extendRun(from, dir, between, tryMove(tester, from, between, dir, true));
                    extendRun(from, dir, x, to);
                    lastX = x;
                    lastTo = to;
                }
                extendRun(from, dir, from.xMax + 1, null);       // closes the last run
            }
        }
    }

    private Platform runTo;          // where the jumps in the current run land
    private int runStart, runEnd;    // first and last take-off x of the current run

    /** Adds one tried jump to the current run, or ends the run and starts a new one if it lands somewhere else. */
    private void extendRun(Platform from, int dir, int x, Platform to) {
        if (to == from) to = null;                               // landing back where it started is not a move
        if (to != runTo) {
            if (runTo != null && runEnd - runStart + 1 >= MIN_TAKEOFF)
                addLink(new Link(from, runTo, true, dir, runStart, runEnd));
            runTo = to;
            runStart = x;
        }
        runEnd = x;
    }

    /** Plays one move with the test body and returns the platform it lands on, or null if it gets nowhere. */
    private Platform tryMove(Enemy tester, Platform from, int startX, int dir, boolean jump) {
        tester.placeAt(startX, from.y);
        if (jump) tester.jump();
        boolean leftTheGround = false;
        for (int tick = 0; tick < MAX_MOVE_TICKS; tick++) {
            tester.stepPhysics(dir);
            if (!tester.onGround()) {
                leftTheGround = true;
                continue;
            }
            if (tester.getVelY() < 0) continue;          // still on the way up
            if (leftTheGround) return platformAt(tester.getX(), tester.getY());
            if (tick >= 2) return null;                  // walked into a wall: it is not going anywhere
        }
        return null;                                     // fell out of the level
    }

    /** Keeps one link per pair of platforms: a walk-off if there is one, otherwise the jump with the most room. */
    private void addLink(Link link) {
        List<Link> into = linksInto.get(link.to.id);
        for (int i = 0; i < into.size(); i++) {
            Link old = into.get(i);
            if (old.from != link.from) continue;
            boolean better = old.jump && (!link.jump || link.takeMax - link.takeMin > old.takeMax - old.takeMin);
            if (better) into.set(i, link);
            return;
        }
        into.add(link);
    }

    // ---------------------------------------------------------------- using

    /** The platform a body at this position is standing on, or null if it is in the air. */
    public Platform platformAt(float x, float y) {
        int px = (int) x, py = (int) y;
        for (Platform p : platforms)
            if (Math.abs(py - p.y) <= 1 && px >= p.xMin && px <= p.xMax) return p;
        return null;
    }

    /** Call once per tick: when the player has moved, plan again. */
    public void update(GameObject player) {
        if (!player.onGround()) return;                  // in the air: keep heading for where they last stood
        int px = (int) player.getX(), py = (int) player.getY();
        if (goal != null && px == plannedX && py == plannedY) return;
        plannedX = px;
        plannedY = py;
        plan(player);
    }

    private int plannedX, plannedY;      // where the player stood when the routes were last worked out

    /**
     * Works out every platform's next move with breadth-first searches that run backwards from where
     * the enemies want to end up.
     *
     * Round 1 starts at every platform where a body can stand and touch the player. Those are 0 moves
     * away. Every platform with a link into one of them is 1 move away, and that link is its next
     * move. Every platform with a link into one of those is 2 moves away, and so on. Each platform is
     * filled in the first time it is found, which is by the shortest route.
     *
     * Some platforms may have no route to any of those (the boss does not fit everywhere). The later
     * rounds take the next best place that is still left over, and send everything that can get there
     * to it. Places it can shoot the player from come first, then the closest.
     */
    private void plan(GameObject player) {
        int n = platforms.size();
        Link[] next = new Link[n];
        boolean[] found = new boolean[n];
        boolean[] stopHere = new boolean[n];
        ArrayDeque<Platform> queue = new ArrayDeque<Platform>();

        for (Platform p : platforms) {
            if (canTouch(p, player)) {
                found[p.id] = stopHere[p.id] = true;
                queue.add(p);
            }
        }
        spread(queue, found, next);

        for (Platform p : nextBestFirst(player)) {
            if (found[p.id]) continue;
            found[p.id] = stopHere[p.id] = true;
            queue.add(p);
            spread(queue, found, next);
        }
        nextMove = next;
        goal = stopHere;
    }

    /** The search itself: works outwards from the platforms in the queue, against the direction of the links. */
    private void spread(ArrayDeque<Platform> queue, boolean[] found, Link[] next) {
        while (!queue.isEmpty()) {
            Platform near = queue.poll();
            for (Link link : linksInto.get(near.id)) {
                if (found[link.from.id]) continue;
                found[link.from.id] = true;
                next[link.from.id] = link;
                queue.add(link.from);
            }
        }
    }

    /** True when a body standing somewhere on the platform would overlap the target. */
    private boolean canTouch(Platform p, GameObject target) {
        int tx = (int) target.getX(), ty = (int) target.getY();
        return p.y < ty + target.height && p.y + height > ty
                && p.xMin < tx + target.width && p.xMax + width > tx;
    }

    /** All platforms, best fallback first: those level with the target and within shooting range, then the nearest. */
    private List<Platform> nextBestFirst(GameObject target) {
        float tx = target.getX() + target.width / 2f, ty = target.getY() + target.height / 2f;
        final double[] distance = new double[platforms.size()];
        final boolean[] canShoot = new boolean[platforms.size()];
        for (Platform p : platforms) {
            float standX = Math.max(p.xMin, Math.min(p.xMax, tx - width / 2f));   // as near the target as the platform allows
            float gap = Math.abs(standX + width / 2f - tx) - (width + target.width) / 2f;
            boolean level = Math.abs((p.y + height) - (target.getY() + target.height)) < 2;
            canShoot[p.id] = level && gap <= shotRange;
            distance[p.id] = Math.hypot(standX + width / 2f - tx, p.y + height / 2f - ty);
        }
        List<Platform> sorted = new ArrayList<Platform>(platforms);
        Collections.sort(sorted, new Comparator<Platform>() {
            public int compare(Platform a, Platform b) {
                if (canShoot[a.id] != canShoot[b.id]) return canShoot[a.id] ? -1 : 1;
                return Double.compare(distance[a.id], distance[b.id]);
            }
        });
        return sorted;
    }

    public boolean hasGoal() {
        return goal != null;
    }

    /** True when an enemy on this platform has arrived: it can touch the player from here, or get no closer. */
    public boolean isGoal(Platform p) {
        return goal != null && goal[p.id];
    }

    /** The move to make from this platform to get closer to the player, or null if there is none. */
    public Link nextMove(Platform from) {
        return nextMove == null ? null : nextMove[from.id];
    }

    public List<Platform> getPlatforms() {
        return platforms;
    }

    public int countLinks() {
        int n = 0;
        for (List<Link> into : linksInto) n += into.size();
        return n;
    }
}
