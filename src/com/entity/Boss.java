package com.entity;

import com.entity.tiles.Tile;
import com.game.Main;
import com.graphics.Sprite;
import com.input.Handler;

import java.awt.*;

/**
 * Created by APCS1 on 6/3/2016.
 */
public class Boss extends Enemy {

    private int phase = 0;
    private int facing = 0;
    private boolean still = false;
    private int counter = 0;
    private int shootCount = 0;
    private boolean shoot = false;
    private static final float SPEED = 1;            // walking speed, px per tick
    private static final float JUMP_SPEED = -8.0f;   // rises about 324 px, 6 tiles: the least that gets it out of its arena
    private static final int MAX_HEALTH = 1000;
    private static final int FIRE_DELAY = 90;   // ticks between shots (1.5 seconds)
    private static final int SHOT_RANGE = 900;  // its bullets fly 1000 px; settle a little inside that
    private int fireCooldown = FIRE_DELAY;
    private int bossHealth = MAX_HEALTH;
    private Handler handler = new Handler();
    private boolean isDead = false;


    public Boss(float x, float y, int width, int height, Handler handler, ID id){
        super(x, y, width, height, id, SPEED, JUMP_SPEED);
        this.handler = handler;
    }




    @Override
    protected int shotRange() {
        return SHOT_RANGE;
    }

    /** Turns to face the player when level with them, and fires at most once every FIRE_DELAY ticks. */
    private void faceAndShoot() {
        boolean playerOnRight = Main.player.getX() + Main.player.width / 2f > x + width / 2f;
        double playerFeet = Main.player.y + Main.player.height;
        boolean level = Math.abs((y + height) - playerFeet) < 2;
        shoot = level;

        if (level || heading == 0) facing = playerOnRight ? 1 : 0;   // looking at the player
        else facing = heading > 0 ? 1 : 0;                           // looking where it is going

        if (fireCooldown > 0) fireCooldown--;
        if (level && fireCooldown == 0) {
            fireCooldown = FIRE_DELAY;
            if (facing == 1)
                handler.addBullet(new BulletBoss(getX() + width - 72, getY() + 192/2, 72, 48, ID.BossBullet, 5, 0, false));
            else
                handler.addBullet(new BulletBoss(getX(), getY() + 192/2, 72, 48, ID.BossBullet, -5, 0, false));
        }
    }

    private void collision() {
        for (int i = 0; i < Handler.bullet.size(); i++) {
            Bullet tempBullet = Handler.bullet.get(i);
            if (tempBullet instanceof BulletBoss) {
                continue;
            }
            if (getBounds().intersects(tempBullet.getBounds())) {
                handler.clearBullet(tempBullet);
                bossHealth -= 100;
                if(bossHealth <= 0){
                    handler.points += 10000;
                    handler.kill(this);
                    return;
                }
                isDead = true;
                //System.out.println("Dead");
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
            phase %= Main.BWalkL.length;
        }
    }

    public void render(Graphics g) {

        Sprite[] walk = facing == 1 ? Main.BWalkR : Main.BWalkL;
        Sprite[] shooting = facing == 1 ? Main.BossShootR : Main.BossShootL;
        Sprite sprite = shoot ? shooting[shootCount] : walk[still ? 0 : phase];
        g.drawImage(sprite.getBufferedImage(), (int) x, (int) y, null);

        // health bar above the boss
        g.setColor(Color.DARK_GRAY);
        g.fillRect((int) x, (int) y - 20, width, 12);
        g.setColor(Color.RED);
        g.fillRect((int) x, (int) y - 20, width * Math.max(bossHealth, 0) / MAX_HEALTH, 12);
        g.setColor(Color.WHITE);
        g.drawRect((int) x, (int) y - 20, width, 12);
    }
    public void tick() {
        heading = chooseHeading(Handler.bossNav);   // the boss's own map says which way to go
        still = heading == 0;
        stepPhysics(heading);          // moves, then pushes it out of tiles, so it is never drawn inside one
        faceAndShoot();
        collision();
        handlePhases();

    }

    public boolean isDead() {
        return isDead;
    }
}


