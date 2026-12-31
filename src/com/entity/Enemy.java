package com.entity;

import com.game.Main;

/**
 * A monster that walks and jumps around the level by following a NavGraph.
 * Zombie and Boss share everything in here; they differ in size, speed, jump and what they do on arrival.
 */
public abstract class Enemy extends GameObject {

    private static final float GRAVITY = 0.1f;
    private static final float MAX_FALL_SPEED = 10;

    private final float speed;        // walking speed, px per tick
    private final float jumpSpeed;    // upward speed at the start of a jump (negative is up)

    protected int heading = 0;        // -1 left, +1 right, 0 standing: the way it is walking now
    private NavGraph.Link plan;       // the jump it is lining up for
    private int takeoffX;             // where it will start that jump

    protected Enemy(float x, float y, int width, int height, ID id, float speed, float jumpSpeed) {
        super(x, y, width, height, id);
        this.speed = speed;
        this.jumpSpeed = jumpSpeed;
    }

    /** How far this enemy's shots carry, in px. Enemies that do not shoot leave it at 0. */
    protected int shotRange() {
        return 0;
    }

    // ---- movement: the same three methods move real enemies and the test body in NavGraph ----

    void placeAt(float x, float y) {
        this.x = x;
        this.y = y;
        velX = 0;
        velY = 0;
    }

    void jump() {
        velY = jumpSpeed;
    }

    /** One tick of movement: walk left (-1), right (+1) or not at all (0), fall, and collide with the level. */
    void stepPhysics(int dir) {
        velX = dir * speed;
        x += velX;
        y += velY;
        velY += GRAVITY;
        if (velY > MAX_FALL_SPEED) velY = MAX_FALL_SPEED;
        clampToLevel();
        collideWithTiles();
    }

    // ---- deciding where to go ----

    /** Picks this tick's walking direction from the map, and starts a jump when it is standing in the right place. */
    protected int chooseHeading(NavGraph nav) {
        float gap = (Main.player.getX() + Main.player.width / 2f) - (x + width / 2f);
        int towardPlayer = Math.abs(gap) < 2 ? 0 : (gap > 0 ? 1 : -1);

        if (nav == null || !nav.hasGoal()) return towardPlayer;
        if (!onGround()) return heading;                         // in the air: keep going the way the move started

        NavGraph.Platform here = nav.platformAt(x, y);
        if (here == null) return towardPlayer;

        NavGraph.Link move = nav.isGoal(here) ? null : nav.nextMove(here);
        if (move == null) {                                      // it has arrived, or there is no way there:
            float next = x + towardPlayer * speed;               // close in on the player without leaving this platform
            return next < here.xMin || next > here.xMax ? 0 : towardPlayer;
        }
        if (!move.jump) return move.dir;                         // walk off the end of the platform

        if (move != plan) {                                      // a new jump: pick a spot in the middle half of its range
            plan = move;
            int room = move.takeMax - move.takeMin;
            takeoffX = move.takeMin + room / 4 + (int) (Math.random() * (room / 2 + 1));
        }
        float toTakeoff = takeoffX - x;
        if (Math.abs(toTakeoff) < 1) {
            jump();
            plan = null;                                         // if it misses, it lines up again somewhere else
            return move.dir;
        }
        return toTakeoff > 0 ? 1 : -1;
    }
}
