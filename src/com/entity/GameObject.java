package com.entity;

import com.entity.tiles.Tile;
import com.game.Main;
import com.input.Handler;

import java.awt.Graphics;
import java.awt.Rectangle;

public abstract class  GameObject {

    protected float x, y;
    protected int width, height;
    protected ID id;
    protected float velX, velY;





    public GameObject(float x, float y, int width, int  height, ID id){
        this.x = x;
        this.y = y;
        this.id = id;
        this.width = width;
        this.height = height;
    }

    public abstract void tick();
    public abstract void render(Graphics g);


    public Rectangle getBounds(){
        return new Rectangle((int)getX(), (int)getY(), width, height);
    }

    private static final int PROBE = 5;    // thickness of the strip tested along each edge
    private static final int INSET = 15;   // how much each strip is shortened, so corners do not count

    /** True when the box and the tile overlap. Same answer as Rectangle.intersects, without creating objects. */
    private static boolean overlaps(int bx, int by, int bw, int bh, Tile tile) {
        return tile.x < bx + bw && tile.x + tile.width > bx && tile.y < by + bh && tile.y + tile.height > by;
    }

    /** The row of pixels just under a body's feet, as wide as the strip that decides if it has landed. */
    static Rectangle feet(int x, int y, int width, int height) {
        return new Rectangle(x + INSET / 2, y + height, width - INSET, 1);
    }

    /** True when a solid tile is directly under the object's feet. */
    protected boolean onGround() {
        Rectangle feet = feet((int) x, (int) y, width, height);
        for (int i = 0; i < Handler.tile.size(); i++) {
            Tile tile = Handler.tile.get(i);
            if (tile.getId() == ID.Tile && overlaps(feet.x, feet.y, feet.width, feet.height, tile)) return true;
        }
        return false;
    }

    /**
     * Keeps the object inside the level, without rounding its position. The level's sides act as
     * walls and its top as a ceiling, whether or not the map has tiles drawn there.
     */
    protected void clampToLevel() {
        x = Main.clamp(x, 0, Handler.levelWidth - width);
        if (y < 0) {
            y = 0;
            if (velY < 0) velY = 0;    // or a jump would hang at the top until its upward speed ran out
        }
        if (y > Handler.levelHeight - height) y = Handler.levelHeight - height;
    }

    /**
     * Pushes the object out of every solid tile it overlaps. A thin strip along each edge decides
     * which side hit; the object is then placed flush against that side of the tile.
     * Subclasses add their own reactions through the on... methods.
     */
    protected void collideWithTiles() {
        for (int i = 0; i < Handler.tile.size(); i++) {
            Tile tile = Handler.tile.get(i);
            if (tile.getId() != ID.Tile) continue;
            if (!overlaps((int) x, (int) y, width, height, tile)) continue;   // most tiles are nowhere near
            Rectangle t = tile.getBounds();

            Rectangle r = getBounds();
            if (new Rectangle(r.x + INSET / 2, r.y + r.height - PROBE, r.width - INSET, PROBE).intersects(t)) {
                y = t.y - height;                  // landed on top of the tile
                velY = 0;
                onFloor();
            }
            r = getBounds();
            if (new Rectangle(r.x + INSET / 2, r.y, r.width - INSET, PROBE).intersects(t)) {
                y = t.y + t.height;                // head hit the underside
                velY = 1;
                onCeiling();
            }
            r = getBounds();
            if (new Rectangle(r.x, r.y + INSET / 2, PROBE, r.height - INSET).intersects(t)) {
                x = t.x + t.width;                 // tile is on the left
                velX = 0;
                onWall(false);
            }
            r = getBounds();
            if (new Rectangle(r.x + r.width - PROBE, r.y + INSET / 2, PROBE, r.height - INSET).intersects(t)) {
                x = t.x - width;                   // tile is on the right
                velX = 0;
                onWall(true);
            }
        }
    }

    /** Called after the object has been pushed out of a tile, once for each side that hit. */
    protected void onFloor() {}
    protected void onCeiling() {}
    /** @param onRight true when the wall is on the object's right-hand side */
    protected void onWall(boolean onRight) {}




    public void setX(float x){
        this.x = x;
    }

    public void setY(float y){
        this.y = y;
    }

    public float getX(){
        return x;
    }

    public float getY(){
        return y;
    }

    public void setId(ID id){
        this.id = id;
    }

    public ID getId(){
        return id;
    }

    public void setVelX(float velX){
        this.velX = velX;
    }

    public void setVelY(float velY){
        this.velY = velY;
    }

    public float getVelX(){
        return velX;
    }

    public float getVelY(){
        return velY;
    }

}
