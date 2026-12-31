package com.entity;/**
 * Created by jessus on 5/11/16.
 */

import com.entity.tiles.Tile;
import com.game.Main;
import com.input.Handler;

import java.awt.*;


public class Zombie extends Enemy {

    private Handler handler;

    private int phase = 0;
    private int facing = 0;
    private boolean still = false;
    private int counter = 0;
    private boolean isDead = false;

    private static final float SPEED = 1;            // walking speed, px per tick
    private static final float JUMP_SPEED = -7.0f;   // rises about 248 px, a little over 4 tiles

    public Zombie(float x, float y, int width, int height, Handler handler, ID id) {
        super(x, y, width, height, id, SPEED, JUMP_SPEED);
        this.handler = handler;

    }

    private void collision() {
        for (int i = 0; i < Handler.bullet.size(); i++) {
            Bullet tempBullet = Handler.bullet.get(i);
            if (tempBullet instanceof BulletBoss) continue;   // the boss's shots are for the player only
            if (getBounds().intersects(tempBullet.getBounds())) {
                handler.clearBullet(tempBullet);
                isDead = true;
                handler.kill(this);
                return;                // one bullet, one kill: the rest fly on
            }
        }
    }

    private static final int TICKS_PER_FRAME = 4;   // 15 frames of animation per second

    /** Advances the animation; called once per game tick. */
    public void handlePhases(){
        counter++;
        if (counter % TICKS_PER_FRAME == 0) {
            counter = 0;
            phase++;
            phase %= Main.ZWalkL.length;
        }
    }

    public void render(Graphics g) {

        if (facing == 0) {
            if (still) {

                g.drawImage(Main.ZWalkL[0].getBufferedImage(), (int) x, (int) y, null);

            } else {
                g.drawImage(Main.ZWalkL[phase].getBufferedImage(), (int) x, (int) y, null);
            }
        } else if (facing == 1) {
            if (still) {
                g.drawImage(Main.ZWalkR[0].getBufferedImage(), (int) x, (int) y, null);
            } else {
                g.drawImage(Main.ZWalkR[phase].getBufferedImage(), (int) x, (int) y, null);

            }

        }







    }

    public void tick() {
        heading = chooseHeading(Handler.nav);   // the zombies' map says which way to go
        if (heading != 0) facing = heading > 0 ? 1 : 0;
        still = heading == 0;
        stepPhysics(heading);          // moves, then pushes it out of tiles, so it is never drawn inside one
        collision();
        handlePhases();

    }

    public boolean isDead() {
        return isDead;
    }
}
