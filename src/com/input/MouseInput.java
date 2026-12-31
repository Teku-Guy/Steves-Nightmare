package com.input;/**
 * Created by APCS1 on 5/13/2016.
 */

import com.entity.Player;
import com.game.Main;

import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Remembers where the cursor is and holds the trigger while the left button is down.
 * Register it as both a mouse listener and a mouse motion listener.
 */
public class MouseInput extends MouseAdapter {

    // Written on the AWT thread, read by the game thread. Null until the cursor first moves over the game.
    private static volatile Point cursor;

    /**
     * The last known cursor position in window coordinates, or null if the cursor has not been over
     * the game yet. It stays in window coordinates because the camera scrolls under a cursor that is
     * not moving; whoever aims with it converts to world coordinates at that moment.
     */
    public static Point cursor() {
        return cursor;
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        cursor = e.getPoint();
    }

    @Override
    public void mouseDragged(MouseEvent e) {      // AWT sends drags, not moves, while a button is down
        cursor = e.getPoint();
    }

    @Override
    public void mousePressed(MouseEvent e) {
        cursor = e.getPoint();
        // Clicks on the menu, pause, help and end screens belong to their buttons, not to the gun.
        if (Main.gameState != Main.STATE.Game) return;
        if (e.getButton() == MouseEvent.BUTTON1) {
            Player.mouseHeld = true;
            Main.player.pressTrigger();
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (e.getButton() == MouseEvent.BUTTON1) {
            Player.mouseHeld = false;
        }
    }
}
