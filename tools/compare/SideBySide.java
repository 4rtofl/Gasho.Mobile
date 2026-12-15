// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * アプリの画面の画像（左）と Web の見本（右）を横に並べた画像を作る（docs/architecture.md の「画面の見比べ方」）。
 * 2 枚は同じ大きさ（393×852 の 3 倍）を前提にし、違えば右を左の高さに合わせて縮める。上に、それぞれの名前を書く。
 *
 *     java tools/compare/SideBySide.java <アプリの画像> <Web の見本> <出す画像>
 */
public class SideBySide {
    private static final int GAP = 48;
    private static final int LABEL = 96;

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            System.err.println("使い方: java tools/compare/SideBySide.java <アプリの画像> <Web の見本> <出す画像>");
            System.exit(2);
        }
        File appFile = new File(args[0]);
        File webFile = new File(args[1]);
        BufferedImage app = ImageIO.read(appFile);
        BufferedImage web = ImageIO.read(webFile);
        int height = app.getHeight();
        int webWidth = web.getHeight() == height ? web.getWidth() : web.getWidth() * height / web.getHeight();
        BufferedImage out = new BufferedImage(app.getWidth() + GAP + webWidth, height + LABEL, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x30, 0x30, 0x30));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 40));
        g.drawString("アプリ: " + appFile.getName(), 16, 60);
        g.drawString("Web: " + webFile.getName(), app.getWidth() + GAP + 16, 60);
        g.drawImage(app, 0, LABEL, null);
        g.drawImage(web, app.getWidth() + GAP, LABEL, webWidth, height, null);
        g.dispose();
        ImageIO.write(out, "png", new File(args[2]));
    }
}
