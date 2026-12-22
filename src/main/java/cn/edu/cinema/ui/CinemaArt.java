package cn.edu.cinema.ui;

import java.awt.*;
import java.awt.font.TextAttribute;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.Random;
import javax.swing.*;

final class CinemaArt {
  static Graphics2D pen(Graphics g) {
    Graphics2D p = (Graphics2D) g.create();
    p.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    p.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    p.setRenderingHint(
        RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    return p;
  }

  static Icon icon(String key, int size, Color color) {
    return new Icon() {
      public int getIconWidth() {
        return size;
      }

      public int getIconHeight() {
        return size;
      }

      public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D p = pen(g);
        p.translate(x, y);
        p.scale(size / 24., size / 24.);
        p.setColor(color != null ? color : c == null ? Ui.INK : c.getForeground());
        p.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (key) {
          case "reload" -> {
            p.drawArc(4, 4, 16, 16, 36, 291);
            p.drawPolyline(new int[] {19, 19, 13}, new int[] {2, 8, 8}, 3);
          }
          case "goldLogo" -> {
            p.setPaint(new GradientPaint(0, 0, new Color(0xffd498), 22, 24, new Color(0xff9362)));
            p.fillRoundRect(0, 0, 24, 24, 7, 7);
            p.setColor(CustomerView.BG);
            p.fillPolygon(new int[] {9, 19, 9}, new int[] {5, 12, 19}, 3);
            for (int i = 5; i <= 19; i += 5) p.fillRoundRect(3, i - 1, 2, 2, 1, 1);
          }
          case "logo" -> {
            p.setColor(Ui.ACCENT);
            p.fillRoundRect(0, 0, 24, 24, 7, 7);
            p.setColor(Color.WHITE);
            p.fillPolygon(new int[] {9, 18, 9}, new int[] {6, 12, 18}, 3);
            for (int i = 5; i <= 19; i += 5) p.fillRoundRect(3, i - 1, 2, 2, 1, 1);
          }
          case "ticket" -> {
            p.draw(new java.awt.geom.RoundRectangle2D.Double(2, 5, 20, 14, 4, 4));
            p.drawLine(15, 5, 15, 8);
            p.drawLine(15, 12, 15, 12);
            p.drawLine(15, 16, 15, 19);
            p.drawLine(6, 10, 11, 10);
            p.drawLine(6, 14, 9, 14);
          }
          case "orders" -> {
            p.drawRoundRect(5, 3, 14, 18, 3, 3);
            for (int i = 8; i <= 16; i += 4) p.drawLine(9, i, i == 16 ? 12 : 15, i);
          }
          case "stats" -> {
            p.drawLine(3, 20, 21, 20);
            p.drawLine(6, 15, 6, 10);
            p.drawLine(12, 15, 12, 4);
            p.drawLine(18, 15, 18, 7);
          }
          case "admin" -> {
            for (int a : new int[] {3, 14})
              for (int b : new int[] {3, 14}) p.drawRoundRect(a, b, 7, 7, 2, 2);
          }
          case "logs" -> {
            p.drawArc(3, 3, 18, 18, 140, 310);
            p.drawPolyline(new int[] {2, 3, 7}, new int[] {3, 7, 7}, 3);
            p.drawPolyline(new int[] {12, 12, 16}, new int[] {7, 12, 14}, 3);
          }
          case "key" -> {
            p.drawRoundRect(5, 10, 14, 11, 3, 3);
            p.drawArc(8, 3, 8, 9, 0, 180);
            p.drawLine(8, 7, 8, 10);
            p.drawLine(16, 7, 16, 10);
            p.drawLine(12, 14, 12, 17);
          }
          case "exit" -> {
            p.drawPolyline(new int[] {11, 4, 4, 11}, new int[] {3, 3, 21, 21}, 4);
            p.drawLine(10, 12, 21, 12);
            p.drawPolyline(new int[] {17, 21, 17}, new int[] {8, 12, 16}, 3);
          }
          case "user" -> {
            p.drawOval(8, 3, 8, 8);
            p.drawArc(4, 14, 16, 13, 0, 180);
          }
          case "search" -> {
            p.drawOval(3, 3, 14, 14);
            p.drawLine(15, 15, 21, 21);
          }
          case "add" -> {
            p.drawLine(5, 12, 19, 12);
            p.drawLine(12, 5, 12, 19);
          }
          case "calendar" -> {
            p.drawRoundRect(3, 5, 18, 16, 4, 4);
            p.drawLine(3, 10, 21, 10);
            p.drawLine(8, 3, 8, 7);
            p.drawLine(16, 3, 16, 7);
          }
          case "money" -> {
            p.drawOval(2, 2, 20, 20);
            p.drawPolyline(new int[] {9, 12, 15}, new int[] {8, 12, 8}, 3);
            p.drawLine(9, 13, 15, 13);
            p.drawLine(12, 12, 12, 16);
          }
          case "percent" -> {
            p.drawOval(3, 4, 6, 6);
            p.drawOval(15, 14, 6, 6);
            p.drawLine(5, 20, 19, 4);
          }
        }
        p.dispose();
      }
    };
  }

  static Image logo() {
    BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = img.createGraphics();
    icon("goldLogo", 64, null).paintIcon(null, g, 0, 0);
    g.dispose();
    return img;
  }

  static JLabel brand(int size) {
    JLabel l = Ui.bold("光影影院", size, Color.WHITE);
    l.setIcon(icon("logo", size + 11, null));
    l.setIconTextGap(11);
    return l;
  }

  // Three original landscape prints, drawn at the current display scale.
  static void landscape(Graphics2D p, int variant) {
    Color[][] colors = {
      {new Color(0x101931), new Color(0x354B81), new Color(0xFF8B69), new Color(0xFFD49A)},
      {new Color(0x102F3B), new Color(0x247F88), new Color(0xE6C699), new Color(0xFFF4BC)},
      {new Color(0x452051), new Color(0xA74468), new Color(0xFF9460), new Color(0xFFF1B1)}
    };
    Color[] palette = colors[variant];
    p.setPaint(
        new LinearGradientPaint(
            0,
            0,
            0,
            600,
            new float[] {0, .42f, .65f, 1},
            new Color[] {palette[0], palette[1], palette[2], palette[0]}));
    p.fillRect(0, 0, 460, 600);
    Random rnd = new Random(101);
    for (int i = 0; i < 135; i++) {
      double r = rnd.nextDouble() * 1.6;
      p.setColor(new Color(255, 249, 231, 80 + rnd.nextInt(150)));
      p.fill(new Ellipse2D.Double(rnd.nextInt(460), rnd.nextInt(310), r, r));
    }
    int sx = variant == 1 ? 161 : 297;
    p.setPaint(
        new RadialGradientPaint(
            sx,
            330,
            174,
            new float[] {0, 1},
            new Color[] {new Color(255, 185, 117, 185), new Color(255, 154, 86, 0)}));
    p.fillRect(0, 135, 460, 380);
    p.setColor(palette[3]);
    p.fillOval(sx - 62, 265, 124, 124);
    for (int i = 0; i < 3; i++) {
      p.setColor(new Color(255, 219, 195, 130 - i * 25));
      p.fillRoundRect(sx - 100 + i * 18, 338 + i * 9, 160 + i * 33, 2 + i, 4, 4);
    }
    for (int i = 0; i < 3; i++) {
      Path2D ridge = new Path2D.Double();
      ridge.moveTo(-10, 440);
      for (int x = -10; x <= 480; x += 12) {
        double y =
            342
                + 31 * i
                + 28 * Math.sin(x / 64. + i * .6)
                + Math.sin(x / 33. + i) * 14
                + rnd.nextInt(10);
        ridge.lineTo(x, y);
      }
      ridge.lineTo(480, 460);
      ridge.closePath();
      p.setColor(new Color[] {new Color(0x9F6577), new Color(0x554971), new Color(0x272F52)}[i]);
      p.fill(ridge);
    }
    p.setPaint(new GradientPaint(0, 409, palette[2], 0, 521, palette[0]));
    p.fillRect(0, 409, 460, 191);
    for (int i = 0; i < 250; i++) {
      int x = rnd.nextInt(460), y = 409 + rnd.nextInt(100);
      p.setColor(Math.abs(x - sx) < 40 ? new Color(255, 225, 157, 150) : new Color(43, 47, 90, 80));
      p.fillRoundRect(x, y, 3 + rnd.nextInt(32), 1 + rnd.nextInt(2), 2, 2);
    }
    // A sailboat and its reflection.
    p.setColor(new Color(0x202541));
    p.fillPolygon(new int[] {218, 253, 247, 224}, new int[] {448, 448, 454, 454}, 4);
    p.fillPolygon(new int[] {235, 235, 220}, new int[] {417, 445, 445}, 3);
    p.fillPolygon(new int[] {239, 239, 251}, new int[] {426, 445, 445}, 3);
    p.setColor(new Color(255, 240, 216, 180));
    p.fillRoundRect(209, 456, 48, 1, 1, 1);
    p.setColor(new Color(0x151C32));
    p.fillPolygon(new int[] {0, 50, 103, 137, 195, 0}, new int[] {372, 389, 435, 455, 481, 489}, 6);
    p.fillPolygon(new int[] {460, 374, 320, 460}, new int[] {378, 435, 464, 467}, 4);
    for (int k = 0; k < 3; k++) {
      int w = 47 + k * 19;
      for (int j = -1; j <= 460 / w + 1; j++) {
        int x = j * w + (k == 1 ? 0 : -w / 2);
        int y = 490 + 32 * k + (int) (10 * Math.cos((x - 230) / 90.));
        p.setPaint(new GradientPaint(x, y, new Color(0x975061), x, y + 25, new Color(0x321E39)));
        p.fillRoundRect(x, y, w - 2, 85, 21, 23);
        p.setColor(new Color(0x16152B));
        p.fillRoundRect(x + 1, y + 3, w - 4, 83, 20, 20);
        p.setColor(new Color(68, 38, 65, 160));
        p.fillRoundRect(x + 4, y + 4, w - 10, 45, 18, 18);
      }
    }
  }

  private static Font coverTitleFont(String title) {
    for (String family : new String[] {"STZhongsong", "Noto Serif CJK SC", "STSong", "SimSun"}) {
      Font font = new Font(family, Font.PLAIN, 39);
      if (!Font.DIALOG.equals(font.getFamily()) && font.canDisplayUpTo(title) < 0) {
        return font.deriveFont(Map.of(TextAttribute.TRACKING, .055f));
      }
    }
    return new Font(Font.SERIF, Font.PLAIN, 39);
  }

  static JPanel cover() {
    var url = CinemaArt.class.getResource("/posters/theater.png");
    Image art = url == null ? null : new ImageIcon(url).getImage();
    String title = "好戏，即将开场";
    Font headline = coverTitleFont(title);
    Font wordmark =
        new Font("Segoe UI", Font.BOLD, 11).deriveFont(Map.of(TextAttribute.TRACKING, .28f));
    Font subtitle = Ui.font(14, false).deriveFont(Map.of(TextAttribute.TRACKING, .10f));
    return new JPanel(null) {
      protected void paintComponent(Graphics g) {
        Graphics2D p = pen(g);
        if (art == null) {
          Graphics2D background = pen(g);
          background.scale(getWidth() / 460., getHeight() / 600.);
          landscape(background, 0);
          background.dispose();
        } else {
          double scale =
              Math.max(
                  (double) getWidth() / art.getWidth(null),
                  (double) getHeight() / art.getHeight(null));
          int w = (int) Math.ceil(art.getWidth(null) * scale),
              h = (int) Math.ceil(art.getHeight(null) * scale);
          Graphics2D background = pen(g);
          background.setRenderingHint(
              RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
          background.drawImage(art, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, this);
          background.dispose();
        }
        double textScale = Math.min(getWidth() / 460., getHeight() / 600.);
        p.scale(textScale, textScale);
        p.setRenderingHint(
            RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        icon("goldLogo", 34, null).paintIcon(this, p, 38, 39);
        p.setColor(Color.WHITE);
        p.setFont(Ui.font(22, true));
        p.drawString("光影影院", 84, 65);
        p.setFont(wordmark);
        p.setColor(new Color(0xffd494));
        p.drawString("LUMA CINEMA", 40, 116);
        p.setColor(new Color(0xfff6e4));
        p.setFont(headline);
        p.drawString(title, 38, 166);
        p.setFont(subtitle);
        p.setColor(new Color(0xe4e8f6));
        p.drawString("电影院排片与售票管理系统", 40, 200);
        p.dispose();
      }
    };
  }

  static Icon poster(String title) {
    int style =
        switch (title) {
          case "星海远航" -> 0;
          case "山城来信" -> 1;
          case "夏日回声" -> 2;
          default -> Math.floorMod(title.hashCode(), 3);
        };
    return new Icon() {
      public int getIconWidth() {
        return 35;
      }

      public int getIconHeight() {
        return 46;
      }

      public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D p = pen(g);
        p.translate(x, y);
        p.clip(new RoundRectangle2D.Double(0, 0, 35, 46, 7, 7));
        if (!FilmBanner.photo(p, title, 35, 46, .5)) {
          p.scale(35. / 460, 46. / 600);
          landscape(p, style);
        }
        p.dispose();
      }
    };
  }
}
