package com.input;/**
 * Created by Gustavo_Muratalla on 5/10/16.
 */
import com.entity.Player;
import com.game.Main;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

/**
 * Records which keys are down. It never moves the player itself: Player.tick() reads what is
 * recorded here once per tick, so nothing happens while the game is paused and one key being
 * released cannot undo another that is still held.
 */
public class KeyInput extends KeyAdapter {

    /** Keys that are down right now: 0 = W, 1 = S, 2 = D, 3 = A, 4 = Space. */
    public boolean[] keyDown = new boolean[6];

    public void keyPressed(KeyEvent e){
        int key = e.getKeyCode();

        if (key == KeyEvent.VK_W) {
            keyDown[0] = true;
            Player.jumpHeld = true;
            // A press on the menu, pause or end screens must not turn into a jump when the game resumes.
            if (Main.gameState == Main.STATE.Game) Player.jumpPressed = true;
        }
        if (key == KeyEvent.VK_S) {
            keyDown[1] = true;                           // S does nothing: there is nowhere to climb down
        }
        if (key == KeyEvent.VK_D) {
            keyDown[2] = true;
            Player.moveDir = 1;                          // the newest direction key wins while both are down
        }
        if (key == KeyEvent.VK_A) {
            keyDown[3] = true;
            Player.moveDir = -1;
        }
        if (key == KeyEvent.VK_SPACE) {
            if (!keyDown[4] && Main.player != null) {    // a real press, not an OS key repeat
                Player.spaceHeld = true;
                Main.player.pressTrigger();
            }
            keyDown[4] = true;
        }

        // Pause only from a running game; from Game Over or Win it would let Resume re-enter a finished run.
        if(key == KeyEvent.VK_ESCAPE && Main.gameState == Main.STATE.Game){
            Main.gameState = Main.STATE.GameMenu;
        }
        if (key == KeyEvent.VK_Q){
            System.exit(1);
        }
    }


    public void keyReleased(KeyEvent e){
        int key = e.getKeyCode();

        if (key == KeyEvent.VK_W) {
            keyDown[0] = false;
            Player.jumpHeld = false;
        }
        if (key == KeyEvent.VK_S) {
            keyDown[1] = false;
        }
        if (key == KeyEvent.VK_D) {
            keyDown[2] = false;
            Player.moveDir = keyDown[3] ? -1 : 0;        // fall back to A if it is still held
        }
        if (key == KeyEvent.VK_A) {
            keyDown[3] = false;
            Player.moveDir = keyDown[2] ? 1 : 0;
        }
        if (key == KeyEvent.VK_SPACE) {
            keyDown[4] = false;
            Player.spaceHeld = false;
        }
    }

}
