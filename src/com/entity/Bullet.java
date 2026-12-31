package com.entity;/**
 * Created by jessus on 5/14/16.
 */

import com.game.Main;
import com.input.Handler;

import java.awt.*;

public class Bullet extends GameObject {

    /** Ticks a shot flies before it disappears: 100 ticks at speed 5 is 500 px. */
    public static final int LIFETIME = 100;

    // The sprite is a 64x64 image with the bullet drawn in its middle; (x, y) is the hitbox,
    // so the image is shifted to put the drawn bullet on top of it.
    private static final int SPRITE_OFFSET_X = 21, SPRITE_OFFSET_Y = 25;

    protected int life = LIFETIME;      // ticks left

    public boolean ifShotHits = false;


    public Bullet(float x, float y, int width, int height, ID id, float velX, float velY, boolean ifShotHits) {
        super(x, y, width, height, id);
        this.velX = velX;
        this.velY = velY;
        this.ifShotHits = ifShotHits;
    }

    public void render(Graphics g) {
        g.drawImage(Main.Bullet.getBufferedImage(), (int) x - SPRITE_OFFSET_X, (int) y - SPRITE_OFFSET_Y, null);
    }

    /** True when this bullet is touching any tile. */
    private boolean hitsTile() {
        Rectangle me = getBounds();
        for (int i = 0; i < Handler.tile.size(); i++)
            if (me.intersects(Handler.tile.get(i).getBounds())) return true;
        return false;
    }

    public void tick() {
        x += velX;
        y += velY;
        life--;
        if (life <= 0 || hitsTile())
            Handler.bullet.remove(this);
    }

    public void hit() {
        this.ifShotHits = true;
    }

}
