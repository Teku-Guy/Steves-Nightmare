/**
 * Created by Gustavo_Muratalla on 5/26/16.
 **/
package com.gui;

import java.awt.image.BufferedImage;
import java.io.IOException;

import javax.imageio.ImageIO;

public class MapLoader {

    private BufferedImage image;

    public BufferedImage loadImage(String path){

        java.net.URL url = getClass().getResource(path);
        if (url == null)
            throw new IllegalStateException("Missing level image: " + path);
        try {
            image = ImageIO.read(url);
        } catch (IOException e) {
            e.printStackTrace();
            System.err.println(e);
        }
        return image;
    }
}
