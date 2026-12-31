package com.entity;

import java.awt.*;

/**
 * Created by jessus on 5/10/16.
 */
import java.awt.Graphics;


import com.entity.tiles.Tile;
import com.game.Main;
import com.input.Handler;

import com.gui.HUD;


public class Player extends GameObject {

    private Handler handler = new Handler();

    public int phaseWalking = 0;
    public int phaseShoot = 0;
    public static int facing = 0;

    private int counter = 0;
    public static boolean still = true;
    public static int jump = 0;
    public static boolean jumping = false;
    public static boolean shoot = false;
    public static boolean walking = true;
    public static boolean triggerHeld = false;
    private static final int TAP_DELAY = 0;     // every fresh press or click fires at once
    private static final int HOLD_DELAY = 20;   // holding: 3 shots per second
    private int sinceShot = HOLD_DELAY;         // ticks since the last shot
    private boolean aimed = false;              // true = mouse shot, false = keyboard shot
    private float aimVelX, aimVelY;

    private float gravity = 0.1f;
    public static final float JUMP_SPEED = -7.5f;    // about 285 px, the height jumps had before y stopped being rounded
    private final float MAX_SPEED = 10;


    public Player(float x, float y, int width, int height, Handler handler, ID id) {
        super(x, y, width, height, id);
        this.handler = handler;
    }


    public void render(Graphics g) {

        if (shoot) {
            if(facing == 0){
                g.drawImage(Main.PlayerShootL[phaseShoot].getBufferedImage(), (int) x, (int) y, null);
            }
            if(facing == 1){
                g.drawImage(Main.PlayerShootR[phaseShoot].getBufferedImage(), (int) x, (int) y, null);

            }

        }
        else{
            if (facing == 0) {
                if (jumping) {
                    g.drawImage(Main.PJumpLeft.getBufferedImage(), (int) x, (int) y, null);

                } else if (still) {
                    g.drawImage(Main.PlayerWalkL[0].getBufferedImage(), (int) x, (int) y, null);

                } else if (walking) {
                    g.drawImage(Main.PlayerWalkL[phaseWalking].getBufferedImage(), (int) x, (int) y, null);
                }
            }
            else if (facing == 1) {
                if (jumping) {
                    g.drawImage(Main.PJumpRight.getBufferedImage(), (int) x, (int) y, null);

                } else if (still) {
                    g.drawImage(Main.PlayerWalkR[0].getBufferedImage(), (int) x, (int) y, null);
                } else if (walking) {
                    g.drawImage(Main.PlayerWalkR[phaseWalking].getBufferedImage(), (int) x, (int) y, null);

                }

            }
        }




       /* Graphics2D g2d = (Graphics2D) g;

        g.setColor(Color.cyan);
        g2d.draw(getBounds());

        Rectangle rect = getBounds();

        g.setColor(Color.red);
        g2d.draw(top);
        g.setColor(Color.blue);
        g2d.draw(bottom);
        g.setColor(Color.green);
        g2d.draw(left);
        g.setColor(Color.white);
        g2d.draw(right);
        */


    }


    public void move() {
        x += velX;
        y += velY;

        velY += gravity;
        if (velY > MAX_SPEED) {
            velY = MAX_SPEED;
        }


        clampToLevel();
    }
    private static final int TICKS_PER_FRAME = 4;   // 15 frames of animation per second

    /** Advances the animation; called once per game tick. */
    public void handlePhases(){
        counter++;
        if (counter % TICKS_PER_FRAME == 0) {
            counter = 0;
            phaseWalking++;
            phaseShoot++;
            phaseShoot %= Main.PlayerShootL.length;
            phaseWalking %= Main.PlayerWalkL.length;
        }


    }

    private void collision() {
        for (int i = 0; i < handler.object.size(); i++) {
            GameObject tempObject = handler.object.get(i);
            if (tempObject.getId() == ID.Zombie || tempObject.getId() == ID.Boss) {
                if (getBounds().intersects(tempObject.getBounds())) {
                    HUD.HEALTH -= .5;
                }
            }
        }
        for (int i = 0; i < Handler.bullet.size(); i++) {
            Bullet tempBullet = Handler.bullet.get(i);
            if (tempBullet instanceof BulletBoss) {
                if (getBounds().intersects(tempBullet.getBounds())) {

                    handler.clearBullet(tempBullet);
                    HUD.HEALTH -= 25;
                    System.err.println("clear");


                    //System.out.println("Dead");
                }
            }
        }
        for (int i = 0; i < handler.tile.size(); i++) {
            Tile tempTile = handler.tile.get(i);
            Tile tempLava;
            Tile tempHealth;
            if (tempTile.getId() == ID.Lava) {
                tempLava = handler.tile.get(i);
                Rectangle lavaRect = tempLava.getBounds();
                if (getBounds().intersects(lavaRect)) {
                    HUD.HEALTH -= .25;


                }

            }
            if (tempTile.getId() == ID.HealthPack) {
                tempHealth = handler.tile.get(i);
                Rectangle healthRect = tempHealth.getBounds();
                if (getBounds().intersects(healthRect)) {
                    HUD.HEALTH = 100;
                    handler.tile.remove(i);
                    i--;
                    System.err.println("Removed health pack.");
                }
            }
        }
        collideWithTiles();
    }

    @Override
    protected void onFloor() {
        jump = 1;                      // only landing on top of a tile allows a jump; walls and ceilings do not
    }

    @Override
    protected void onCeiling() {
        jump = 0;
        jumping = false;
    }

    @Override
    protected void onWall(boolean onRight) {
        jumping = false;               // a wall stops sideways movement only; rising and falling carry on
    }

    public void pressTrigger() {                     // keyboard
        aimed = false;
        triggerHeld = true;
        tryFire(TAP_DELAY);
    }

    public void pressTrigger(float velX, float velY) {   // mouse
        aimed = true;
        aimVelX = velX;
        aimVelY = velY;
        triggerHeld = true;
        tryFire(TAP_DELAY);
    }

    private synchronized void tryFire(int delay) {
        if (sinceShot < delay || !handler.canShoot()) return;
        sinceShot = 0;
        float vx = aimed ? aimVelX : (facing == 1 ? 5 : -5);
        float vy = aimed ? aimVelY : 0;
        // Start the shot centred on the player, which is also where the mouse aim is measured from.
        int bw = 20, bh = 15;
        handler.addBullet(new Bullet(x + (width - bw) / 2f, y + (height - bh) / 2f, bw, bh, ID.Bullet, vx, vy, false));
    }

    public void tick() {
        sinceShot++;
        if (triggerHeld) tryFire(HOLD_DELAY);
        move();
        collision();
        handlePhases();

        if(HUD.HEALTH <= 0){
            handler.kill(this);
        }


    }


}
