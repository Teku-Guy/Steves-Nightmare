package com.gui;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Random;

import com.entity.ID;
import com.entity.Player;
import com.game.Main;
import com.input.Handler;
import com.game.Main.STATE;

/**
 *
 * @author Gustavo_Muratalla
 */
public class Menu extends MouseAdapter{

    private Main main;
    private Handler handler;
    private HUD hud;
    private Random r = new Random();
    private String title = "2D Shooter";

    public Menu(Main main, Handler handler, HUD hud){
        this.main = main;
        this.hud = hud;
        this.handler = handler;
    }
    public void mouseReleased(MouseEvent e){
        int mx = e.getX();
        int my = e.getY();

        if(this.main.gameState == STATE.Menu){
            //play button
            if(mouseOver(mx, my, 50, 450, 200, 64)){
                main.gameState = STATE.Game;
            }

            //help Button
            if(mouseOver(mx, my, 50, 550, 200, 64)){
                main.gameState = STATE.Help;
            }

            //quit button
            if(mouseOver(mx, my, 50, 650, 200, 64)){
                System.exit(1);
            }

        }else if(this.main.gameState == STATE.GameMenu){
            //play button
            if(mouseOver(mx, my, Main.window.frame.getWidth() / 2 - 100, 450, 200, 64)){
                main.gameState = STATE.Game;
            }

            //help Button
            if(mouseOver(mx, my, Main.window.frame.getWidth() / 2 - 100, 550, 200, 64)){
                main.gameState = STATE.GHelp;
            }

            //quit button
            if(mouseOver(mx, my, Main.window.frame.getWidth() / 2 - 100, 650, 200, 64)){
                System.exit(1);
            }

        }
        else if(this.main.gameState == STATE.GHelp) {
            //back button
            if(mouseOver(mx, my, Main.WIDTH / 2-100, 550, 200, 64)){
                main.gameState = STATE.GameMenu;
                return;
            }
        }
        else if(this.main.gameState == STATE.Help) {
           //back button
            if(mouseOver(mx, my, Main.WIDTH / 2-100, 550, 200, 64)){
                main.gameState = STATE.Menu;
                return;
            }
        }

        else if(this.main.gameState == STATE.End || this.main.gameState == STATE.Win){
            //try again / play again
            if(mouseOver(mx, my, Main.WIDTH/2 - 200, 350, 200, 64)){
                main.resetGame();
                return;
            }
            //quit
            if(mouseOver(mx, my, Main.WIDTH / 2 + 10, 350, 200, 64)){
                System.exit(1);
                return;
            }
        }
    }

    private boolean mouseOver(int mx, int my, int x, int y, int width, int height){
        if(mx > x && mx < x + width){
            if(my > y && my < y + height){
                return true;
            }else return false;
        }else return false;
    }

    public void tick(){

    }

    public void render(Graphics g){


        if(main.gameState == STATE.Menu){

            Font fnt = new Font("arial", 1, 70);
            Font fnt2 = new Font("arial", 1, 30);

            g.drawImage(Main.Background, -1801, -1350, null);
            g.setFont(fnt);
            g.setColor(Color.WHITE);
            int w2 = g.getFontMetrics().stringWidth(title) / 2;
            int h2 = g.getFontMetrics().getHeight();
            g.drawString(title, Main.WIDTH / 2 - w2, h2);
            g.setFont(fnt2);
            g.setColor(Color.WHITE);
            g.drawString("Play", 110, 490);
            g.drawRect(50, 450, 200, 64);

            g.drawString("Help", 110, 590);
            g.drawRect(50, 550, 200, 64);

            g.drawString("Quit", 110, 690);
            g.drawRect(50, 650, 200, 64);

        }else if(main.gameState == STATE.GameMenu){

            Font fnt = new Font("arial", 1, 70);
            Font fnt2 = new Font("arial", 1, 30);

            g.drawImage(Main.Background, 0, 0, null);
            g.setFont(fnt);
            g.setColor(Color.WHITE);
            int w2 = g.getFontMetrics().stringWidth("Pause") / 2;
            int h2 = g.getFontMetrics().getHeight();
            g.drawString("Pause", Main.WIDTH / 2 - w2, Main.HEIGHT / 2 - h2);
            g.setFont(fnt2);
            g.setColor(Color.WHITE);
            g.drawString("Resume", Main.WIDTH / 2 - (g.getFontMetrics().stringWidth("Resume") / 2), 490);
            g.drawRect(Main.window.frame.getWidth() / 2 - 100, 450, 200, 64);

            g.drawString("Help", Main.WIDTH / 2 - (g.getFontMetrics().stringWidth("Help") / 2), 590);
            g.drawRect(Main.window.frame.getWidth() / 2 - 100, 550, 200, 64);

            g.drawString("Quit", Main.WIDTH / 2 - (g.getFontMetrics().stringWidth("Quit") / 2), 690);
            g.drawRect(Main.window.frame.getWidth() / 2 - 100, 650, 200, 64);

        }else if(main.gameState == STATE.GHelp){

            Font fnt = new Font("arial", 1, 50);
            Font fnt2 = new Font("arial", 1, 30);
            Font fnt3 = new Font("arial", 1, 15);
            g.drawImage(Main.Background, 0, 0, null);
            g.setFont(fnt);
            g.setColor(Color.WHITE);
            g.drawString("Help", Main.WIDTH / 2 - (g.getFontMetrics().stringWidth("Help") / 2), 100);

            g.setFont(fnt3);
            String s = "Use WASD keys on your keyboard to move your Player and Click your mouse to kill enemies!";
            int w = g.getFontMetrics().stringWidth(s) / 2;
            g.drawString(s, Main.WIDTH / 2 - w, 310);

            g.setFont(fnt2);
            g.drawRect(Main.WIDTH / 2-100, 550, 200, 64);
            g.drawString("Back", Main.WIDTH / 2 - (g.getFontMetrics().stringWidth("Back") / 2), 590);

        }else if(main.gameState == STATE.Help){

            Font fnt = new Font("arial", 1, 50);
            Font fnt2 = new Font("arial", 1, 30);
            Font fnt3 = new Font("arial", 1, 15);
            g.drawImage(Main.Background, 0, 0, null);
            g.setFont(fnt);
            g.setColor(Color.WHITE);
            g.drawString("Help", Main.WIDTH / 2 - (g.getFontMetrics().stringWidth("Help") / 2), 100);

            g.setFont(fnt3);
            String s = "Use WASD keys on your keyboard to move your Player and Click your mouse to kill enemies!";
            int w = g.getFontMetrics().stringWidth(s) / 2;
            g.drawString(s, Main.WIDTH / 2 - w, 310);

            g.setFont(fnt2);
            g.drawRect(Main.WIDTH / 2-100, 550, 200, 64);
            g.drawString("Back", Main.WIDTH / 2 - (g.getFontMetrics().stringWidth("Back") / 2), 590);

        }else if(main.gameState == STATE.End || main.gameState == STATE.Win){
            boolean won = main.gameState == STATE.Win;
            String heading = won ? "You Win!" : "Game Over";
            String message = (won ? "Boss defeated! Your Score: " : "You lost! Your Score: ") + Handler.points;
            String again = won ? "Play Again" : "Try Again";

            g.drawImage(Main.Background, 0, 0, null);
            Font fnt = new Font("arial", 1, 50);
            Font fnt2 = new Font("arial", 1, 30);
            Font fnt3 = new Font("arial", 1, 18);

            g.setFont(fnt);
            g.setColor(Color.WHITE);
            g.drawString(heading, Main.WIDTH / 2 - (g.getFontMetrics().stringWidth(heading) / 2), 70);

            //g.setFont(fnt3);
             g.drawString(message, Main.WIDTH / 2 - (g.getFontMetrics().stringWidth(message) / 2), 210);

            g.setFont(fnt2);
            g.drawRect(Main.WIDTH/2 - 200, 350, 200, 64);
            g.drawString(again, Main.WIDTH / 2 - 100 - (g.getFontMetrics().stringWidth(again) / 2), 390);

            g.setFont(fnt2);
            g.drawRect(Main.WIDTH / 2 + 10, 350, 200, 64);
            g.drawString("Quit", Main.WIDTH / 2 + (g.getFontMetrics().stringWidth("Quit")), 390);

        }

    }

}
