package com.input;/**
 * Created by APCS1 on 5/13/2016.
 */

import com.entity.*;
import com.gui.Camera;


import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;

import static com.input.Handler.bullet;

public class MouseInput extends MouseAdapter {

    private Handler handler;

    private Camera cam;

    public MouseInput(Handler handler, Camera cam){
        this.handler = handler;
        this.cam = cam;

    }
    public void mousePressed(MouseEvent e) {
        for (int i = 0; i < handler.object.size(); i++) {
            if (handler.object.get(i).getId() == ID.Player) {
                GameObject playerObj = handler.object.get(i);

                // The mouse is in window coordinates; shift it by the camera to get world coordinates.
                float mX = e.getX() - (int) cam.getX();
                float mY = e.getY() - (int) cam.getY();
                // Aim from the player's centre, which is where the bullet sprite appears.
                float originX = playerObj.getX() + playerObj.getBounds().width / 2f;
                float originY = playerObj.getY() + playerObj.getBounds().height / 2f;
                double angle = Math.atan2(mX - originX, mY - originY);
                double bulletVelocity = 5.0;
                double xVelocity = (bulletVelocity) * Math.sin(angle);
                double yVelocity = (bulletVelocity) * Math.cos(angle);

                for (int j = 0; j < handler.object.size(); j++) {
                    GameObject tempObject = handler.object.get(j);
                    if (tempObject.getId() == ID.Player) {

                        if (e.getButton() == MouseEvent.BUTTON1) {
                            Player.facing = mX >= originX ? 1 : 0;   // turn to face the click
                            Player.still = true;
                            Player.shoot = true;
                            ((Player) tempObject).pressTrigger((float) xVelocity, (float) yVelocity);
                        }
                        if (e.getButton() == e.BUTTON3) {
                            //special = true;
                        }
                    }
                }
            }
        }
    }

    public void mouseReleased(MouseEvent e) {
        if (e.getButton() == e.BUTTON1) {
            Player.triggerHeld = false;
            Player.shoot = false;
        }
        if (e.getButton() == e.BUTTON3) {
            //special = false;

        }

    }
}
