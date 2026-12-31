package com.input;/**
 * Created by Gustavo_Muratalla on 5/10/16.
 */
import com.entity.GameObject;
import com.entity.ID;
import com.entity.Player;
import com.game.Main;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

public class KeyInput extends KeyAdapter {

    public static Handler handler;
    public boolean[] keyDown = new boolean[6];


    public KeyInput(Handler handler){
        this.handler = handler;

        keyDown[0] = false;
        keyDown[1] = false;
        keyDown[2] = false;
        keyDown[3] = false;
        keyDown[4] = false;
        keyDown[5] = false;
    }

    public void keyPressed(KeyEvent e){
        int key = e.getKeyCode();
        for(int i = 0; i < handler.object.size(); i++) {
            GameObject tempObject = handler.object.get(i);

            if (tempObject.getId() == ID.Player) {
                //key Events for player 1

                if (key == KeyEvent.VK_W){
                    keyDown[0] = true;
                    if(Player.jump == 1) {
                        tempObject.setVelY(Player.JUMP_SPEED);
                        Player.jumping = true;
                        Player.still = true;
                        Player.jump = 0;
                    }
                }
                if (key == KeyEvent.VK_S) {
                    keyDown[1] = true;
                    tempObject.setVelY(1);
                    Player.still = true;
                }
                if (key == KeyEvent.VK_D) {
                    keyDown[2] = true;
                    tempObject.setVelX(3);
                    Player.facing = 1;
                    if(keyDown[0] || Player.jumping) {
                        Player.still = true;
                        Player.walking = false;
                    } else {
                        Player.still = false;
                        Player.walking = true;
                    }
                }
                if (key == KeyEvent.VK_A) {
                    keyDown[3] = true;
                    tempObject.setVelX(-3);
                    Player.facing = 0;
                    if(keyDown[0] || Player.jumping) {
                        Player.still = true;
                        Player.walking = false;
                    } else {
                        Player.still = false;
                        Player.walking = true;
                    }
                }

                if (key == KeyEvent.VK_SPACE) {
                    if (!keyDown[4]) {                       // a real press, not an OS key repeat
                        Player.still = false;
                        Player.shoot = true;
                        ((Player) tempObject).pressTrigger();
                    }
                    keyDown[4] = true;
                }






            }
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

        for(int i = 0; i < handler.object.size(); i++){
            GameObject tempObject = handler.object.get(i);
            if(tempObject.getId() == ID.Player){
                //key Events for player 1

                if(key == KeyEvent.VK_W) {
                    keyDown[0] = false;
                    if(Player.jump == 0) {
                        tempObject.setVelY(0);
                        Player.jumping = false;
                        Player.still = true;
                    }
                }
                if(key == KeyEvent.VK_SPACE){
                    keyDown[4] = false;
                    Player.triggerHeld = false;
                    Player.shoot = false;
                    Player.still = true;
                }
                if(key == KeyEvent.VK_S) {
                    keyDown[1] = false;
                    Player.still = true;
                }
                if(key == KeyEvent.VK_D){
                    keyDown[2] = false;
                    tempObject.setVelX(0);
                    Player.still = true;
                    Player.walking = false;
                }
                if(key == KeyEvent.VK_A) {
                    keyDown[3] = false;
                    tempObject.setVelX(0);
                    Player.still = true;
                    Player.walking = false;
                }
            }
        }
    }

}

