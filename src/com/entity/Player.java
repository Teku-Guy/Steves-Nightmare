package com.entity;

import java.awt.*;

/**
 * Created by jessus on 5/10/16.
 */
import java.awt.Graphics;


import com.entity.tiles.Tile;
import com.game.Main;
import com.input.Handler;

import com.gui.Camera;
import com.gui.HUD;
import com.input.MouseInput;


public class Player extends GameObject {

    private Handler handler = new Handler();
    private final Camera cam;

    public int phaseWalking = 0;
    public int phaseShoot = 0;
    public static int facing = 0;

    private int counter = 0;
    public static boolean still = true;
    public static boolean jumping = false;
    public static boolean shoot = false;
    public static boolean walking = true;
    // What the keyboard asks for. KeyInput writes these on the AWT thread and tick() acts on them,
    // so nothing moves while the game is paused and no key changes a speed in the middle of a tick.
    public static volatile int moveDir = 0;               // -1 = A, 1 = D, 0 = neither; the newer one when both are down
    public static volatile boolean jumpHeld = false;      // W is down
    public static volatile boolean jumpPressed = false;   // W went down since the last tick
    private static final float WALK_SPEED = 3;

    // The two triggers. Either one fires, and the gun stops only when both are up.
    public static boolean spaceHeld = false;
    public static boolean mouseHeld = false;
    private static final int TAP_DELAY = 0;     // every fresh press or click fires at once
    private static final int HOLD_DELAY = 20;   // holding: 3 shots per second
    private static final float BULLET_SPEED = 5;
    private int sinceShot = HOLD_DELAY;         // ticks since the last shot
    private float aimX = 1, aimY = 0;           // unit vector from the player's centre towards the cursor
    private int aimFacing = 0;                  // the side the cursor is on: 0 = left, 1 = right

    private float gravity = 0.1f;
    public static final float JUMP_SPEED = -7.5f;    // about 285 px, the height jumps had before y stopped being rounded
    private final float MAX_SPEED = 10;


    public Player(float x, float y, int width, int height, Handler handler, Camera cam, ID id) {
        super(x, y, width, height, id);
        this.handler = handler;
        this.cam = cam;
    }


    public void render(Graphics g) {

        if (shoot) {
            // Drawn from the aim, not from facing: A and D also write facing, on another thread.
            if(aimFacing == 0){
                g.drawImage(Main.PlayerShootL[phaseShoot].getBufferedImage(), (int) x, (int) y, null);
            }
            if(aimFacing == 1){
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
        jumping = false;               // landed: the jump is over, whether or not W is still down
    }

    @Override
    protected void onCeiling() {
        jumping = false;
    }

    @Override
    protected void onWall(boolean onRight) {
        jumping = false;               // a wall stops sideways movement only; rising and falling carry on
    }

    /** A fresh press of Space or the left mouse button: fires at once. The caller sets its held flag first. */
    public void pressTrigger() {
        // Space pressed on the menu, pause or end screens must not put a bullet into the world.
        if (Main.gameState != Main.STATE.Game) return;
        shoot = true;
        fire(TAP_DELAY);
    }

    /**
     * Points the gun at the cursor. Runs for every shot, so shots from a held trigger follow the
     * cursor, and the player and the camera can move between shots without throwing the aim off.
     */
    private void takeAim() {
        Point cursor = MouseInput.cursor();
        float dx = 0, dy = 0;
        if (cursor != null) {
            // The cursor is in window coordinates; shift it by the camera to get world coordinates.
            dx = cursor.x - (int) cam.getX() - (x + width / 2f);
            dy = cursor.y - (int) cam.getY() - (y + height / 2f);
        }
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        if (distance < 1) {
            // No cursor yet, or it is on the player's centre: shoot straight ahead.
            aimX = facing == 1 ? 1 : -1;
            aimY = 0;
        } else {
            aimX = dx / distance;
            aimY = dy / distance;
            if (dx != 0) facing = dx > 0 ? 1 : 0;    // turn to face the cursor
        }
        aimFacing = facing;
    }

    // Synchronized because a press arrives on the AWT thread while the game thread fires held shots.
    private synchronized void fire(int delay) {
        takeAim();
        if (sinceShot < delay || !handler.canShoot()) return;
        sinceShot = 0;
        // Start the shot centred on the player, which is also where the aim is measured from.
        int bw = 20, bh = 15;
        handler.addBullet(new Bullet(x + (width - bw) / 2f, y + (height - bh) / 2f, bw, bh, ID.Bullet,
                aimX * BULLET_SPEED, aimY * BULLET_SPEED, false));
    }

    /** Turns the keys that are down into this tick's walking speed and jump. */
    private void readKeys() {
        int dir = moveDir;
        velX = dir * WALK_SPEED;
        walking = dir != 0;
        still = !walking;
        if (walking) facing = dir > 0 ? 1 : 0;

        if (jumpPressed) {
            jumpPressed = false;
            if (onGround()) {              // only off something solid, not in mid-air after walking off a ledge
                velY = JUMP_SPEED;
                jumping = true;
            }
        }
        if (!jumpHeld) {
            if (velY < 0) velY = 0;        // letting go of W on the way up cuts the jump short; a fall is left alone
            jumping = false;
        }
    }

    public void tick() {
        sinceShot++;
        shoot = spaceHeld || mouseHeld;
        readKeys();
        if (shoot) fire(HOLD_DELAY);
        move();
        collision();
        handlePhases();

        if(HUD.HEALTH <= 0){
            handler.kill(this);
        }


    }


}
