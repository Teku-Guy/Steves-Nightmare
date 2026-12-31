package com.entity.tiles;

import com.entity.ID;
import com.game.Main;
import com.input.Handler;

import java.awt.*;

/**
 * Created by jessus on 5/19/16.
 */
public class Lava extends Tile {
    private static final int TICKS_PER_FRAME = 6;    // 10 frames of animation per second

    public Lava(int x, int y, int width,int height, boolean solid, ID id){
        super(x, y,  width, height, solid, id);
    }

    public void render(Graphics g) {
        int phase = (Handler.ticks / TICKS_PER_FRAME) % Main.LavaFlow.length;
        g.drawImage(Main.LavaFlow[phase].getBufferedImage(), x, y, width, height, null);
    }
}
