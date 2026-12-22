package cn.edu.cinema.ui;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.Timer;

/** Artwork is local. Advancing the preview never changes the selected screening. */
final class FilmBanner extends JPanel {
  private record Film(String title, String asset) {}

  private static final List<Film> films =
      List.of(new Film("星海远航", "stars"), new Film("山城来信", "city"), new Film("夏日回声", "summer"));
  private static final Map<String, BufferedImage> images = new HashMap<>();
  private static boolean loading;
  private final List<Film> slides = new ArrayList<>();
  private final Timer cycle = new Timer(5400, e -> advance(1));
  private final Timer fade = new Timer(20, e -> animate());
  private final JButton play, previous, next, open;
  private final Consumer<String> filter;
  private boolean paused, hover;
  private int index;
  private String category = "正在热映";
  private Film last;
  private long started;
  private float progress = 1;

  FilmBanner(Consumer<String> filter) {
    super(null);
    this.filter = filter;
    setOpaque(false);
    setVisible(false);
    open =
        control(
            "打开影片场次",
            () -> {
              if (!slides.isEmpty()) filter.accept(slides.get(index).title());
            });
    previous = control("上一张", () -> advance(-1));
    next = control("下一张", () -> advance(1));
    play = control("暂停轮播", this::pause);
    setComponentZOrder(open, 3);
    addHierarchyListener(e -> {
      if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) sync();
    });
    loadArt();
  }

  private void pause() {
    paused = !paused;
    play.setToolTipText(paused ? "继续轮播" : "暂停轮播");
    play.getAccessibleContext().setAccessibleName(play.getToolTipText());
    sync();
    repaint();
  }

  private void loadArt() {
    if (loading || !images.isEmpty()) return;
    loading = true;
    new SwingWorker<Map<String, BufferedImage>, Void>() {
      protected Map<String, BufferedImage> doInBackground() {
        Map<String, BufferedImage> result = new HashMap<>();
        try (var stream = FilmBanner.class.getResourceAsStream("/posters/cinema.png")) {
          if (stream != null) {
            BufferedImage sheet = ImageIO.read(stream);
            int height = sheet.getHeight() / films.size();
            for (int i = 0; i < films.size(); i++) {
              result.put(
                  films.get(i).title(),
                  sheet.getSubimage(0, i * height + 2, sheet.getWidth(), height - 4));
            }
            return result;
          }
        } catch (IOException | RuntimeException ignored) {
          result.clear();
        }
        for (Film f : films) {
          try (var stream =
              FilmBanner.class.getResourceAsStream("/posters/" + f.asset() + ".jpg")) {
            if (stream == null) continue;
            try (var in = ImageIO.createImageInputStream(stream)) {
              var reader = ImageIO.getImageReaders(in).next();
              try {
                reader.setInput(in);
                int sample = Math.max(1, reader.getWidth(0) / 1200);
                var options = reader.getDefaultReadParam();
                options.setSourceSubsampling(sample, sample, 0, 0);
                result.put(f.title(), reader.read(0, options));
              } finally {
                reader.dispose();
              }
            }
          } catch (IOException | RuntimeException ignored) {
            /* The local landscape is the fallback. */
          }
        }
        return result;
      }

      protected void done() {
        loading = false;
        try {
          images.putAll(get());
        } catch (Exception ignored) {
          return;
        }
        Window root = SwingUtilities.getWindowAncestor(FilmBanner.this);
        if (root != null) root.repaint();
      }
    }.execute();
  }

  static boolean photo(Graphics2D p, String title, int w, int h, double focus) {
    BufferedImage img = images.get(title);
    if (img == null) {
      img = Movie.of(title).extraArt();
      if (img == null) return false;
      focus =
          switch (title) {
            case "雪线之上", "长安灯影", "蓝鲸之歌", "云端小镇", "月光奏鸣曲" -> .32;
            case "大漠驼铃" -> .66;
            default -> .53;
          };
    }
    double scale = Math.max((double) w / img.getWidth(), (double) h / img.getHeight());
    int sw = (int) Math.ceil(img.getWidth() * scale), sh = (int) Math.ceil(img.getHeight() * scale);
    p.setRenderingHint(
        RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    p.drawImage(img, (int) ((w - sw) * .54), (int) ((h - sh) * focus), sw, sh, null);
    return true;
  }

  void updateFilms(Set<String> available, String category) {
    this.category = category;
    String current = slides.isEmpty() ? "" : slides.get(index).title();
    slides.clear();
    for (Film f : films) if (available.contains(f.title())) slides.add(f);
    for (String name : available)
      if (slides.stream().noneMatch(f -> f.title().equals(name))) slides.add(new Film(name, ""));
    index = 0;
    for (int i = 0; i < slides.size(); i++) if (slides.get(i).title().equals(current)) index = i;
    setVisible(!slides.isEmpty());
    for (JButton b : List.of(previous, next, play)) b.setVisible(slides.size() > 1);
    last = null;
    progress = 1;
    fade.stop();
    sync();
    describe();
    revalidate();
    repaint();
  }

  private void describe() {
    if (slides.isEmpty()) return;
    String hint = "查看《" + slides.get(index).title() + "》的场次";
    open.setToolTipText(hint);
    open.getAccessibleContext().setAccessibleName(hint);
  }

  private void sync() {
    cycle.stop();
    if (!isShowing()) {
      fade.stop();
      last = null;
      progress = 1;
      return;
    }
    if (!paused && !hover && slides.size() > 1) cycle.start();
  }

  private void advance(int delta) {
    if (slides.size() < 2) return;
    last = slides.get(index);
    index = Math.floorMod(index + delta, slides.size());
    started = System.nanoTime();
    progress = 0;
    fade.restart();
    describe();
    sync();
    repaint();
  }

  private void animate() {
    progress = Math.min(1, (System.nanoTime() - started) / 360000000f);
    if (progress >= 1) {
      fade.stop();
      last = null;
    }
    repaint();
  }

  private JButton control(String label, Runnable handler) {
    JButton b = new JButton();
    b.setOpaque(false);
    b.setContentAreaFilled(false);
    b.setBorderPainted(false);
    b.setToolTipText(label);
    b.getAccessibleContext().setAccessibleName(label);
    b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    b.addActionListener(e -> handler.run());
    b.addMouseListener(
        new MouseAdapter() {
          public void mouseEntered(MouseEvent e) {
            hover = true;
            sync();
            repaint();
          }

          public void mouseExited(MouseEvent e) {
            hover = false;
            sync();
            repaint();
          }
        });
    b.addFocusListener(
        new FocusAdapter() {
          public void focusGained(FocusEvent e) {
            cycle.stop();
            repaint();
          }

          public void focusLost(FocusEvent e) {
            sync();
            repaint();
          }
        });
    add(b);
    return b;
  }

  public Dimension getPreferredSize() {
    return new Dimension(
        280,
        getParent() == null
            ? 300
            : Math.max(190, Math.min(430, (int) (getParent().getHeight() * .495))));
  }

  public void doLayout() {
    int w = getWidth(), h = getHeight();
    open.setBounds(0, 0, w, h);
    previous.setBounds(w - 139, h - 54, 32, 32);
    next.setBounds(w - 59, h - 54, 32, 32);
    play.setBounds(w - 99, h - 54, 32, 32);
  }

  protected void paintComponent(Graphics g) {
    if (slides.isEmpty()) return;
    Graphics2D p = CinemaArt.pen(g);
    int w = getWidth(), h = getHeight();
    p.clip(new RoundRectangle2D.Double(0, 0, w, h, 36, 36));
    if (last != null) drawFilm(p, last, w, h);
    p.setComposite(AlphaComposite.SrcOver.derive(progress));
    drawFilm(p, slides.get(index), w, h);
    p.setComposite(AlphaComposite.SrcOver);
    if (slides.size() > 1) {
      for (JButton b : List.of(previous, next, play)) {
        int x = b.getX() + 16, y = b.getY() + 16;
        p.setColor(
            new Color(12, 18, 39, b.getModel().isRollover() || b.isFocusOwner() ? 210 : 122));
        p.fillOval(x - 16, y - 16, 32, 32);
        p.setColor(new Color(255, 255, 255, 90));
        p.drawOval(x - 16, y - 16, 32, 32);
        p.setColor(Color.WHITE);
        p.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (b == play) {
          if (paused)
            p.fillPolygon(new int[] {x - 3, x + 5, x - 3}, new int[] {y - 5, y, y + 5}, 3);
          else {
            p.fillRoundRect(x - 4, y - 5, 3, 10, 2, 2);
            p.fillRoundRect(x + 1, y - 5, 3, 10, 2, 2);
          }
        } else {
          int d = b == previous ? -1 : 1;
          p.drawPolyline(
              new int[] {x - 2 * d, x + 2 * d, x - 2 * d}, new int[] {y - 5, y, y + 5}, 3);
        }
      }
      if (slides.size() <= 9) {
        int x = w / 2 - (slides.size() * 14 + 12) / 2;
        for (int i = 0; i < slides.size(); i++) {
          p.setColor(i == index ? Color.WHITE : new Color(255, 255, 255, 145));
          int width = i == index ? 26 : 6;
          p.fillRoundRect(x, h - 21, width, 5, 5, 5);
          x += width + 8;
        }
      }
    }
    if (open.isFocusOwner()) {
      p.setColor(Color.WHITE);
      p.drawRoundRect(3, 3, w - 6, h - 6, 18, 18);
    }
    p.dispose();
  }

  static void backdrop(Graphics2D p, String title, int w, int h, double focus) {
    if (!photo(p, title, w, h, focus)) {
      Graphics2D a = (Graphics2D) p.create();
      a.scale(w / 460., h / 600.);
      CinemaArt.landscape(a, Math.floorMod(title.hashCode(), 3));
      a.dispose();
    }
  }

  private void drawFilm(Graphics2D p, Film f, int w, int h) {
    Movie movie = Movie.of(f.title());
    movie.panorama(p, w, h, .265);
    int x = w / 24;
    int y = h / 2 - 4;
    int size = Math.max(30, Math.min(60, h / 6));
    p.setColor(movie.ink());
    p.setFont(Movie.tracking(12, .17f));
    p.drawString(movie.english().isEmpty() ? "LUMA CINEMA" : movie.english(), x, y - size - 10);
    p.setFont(Ui.font(size, true).deriveFont(Map.of(java.awt.font.TextAttribute.TRACKING, .05f)));
    p.setColor(CustomerView.INK);
    p.drawString(Movie.clip(p, f.title(), (int) (w * .39)), x - 2, y);
    p.setFont(Ui.font(Math.max(14, Math.min(19, h / 19)), false));
    p.setColor(new Color(0xe8ebfa));
    p.drawString(movie.teaser().isEmpty() ? category : movie.teaser(), x, y + Math.min(38, h / 9));
    int bh = Math.min(46, h / 6);
    int by = h - bh - Math.max(12, h / 9);
    p.setColor(open.getModel().isRollover() ? CustomerView.INK : movie.ink());
    p.fillRoundRect(x, by, 144, bh, bh, bh);
    p.setColor(CustomerView.BG);
    p.setFont(Ui.font(15, true));
    p.drawString(
        category.equals("往期放映") ? "放映记录" : category.equals("即将上映") ? "查看预售" : "查看场次",
        x + 24,
        by + bh / 2 + 5);
    int cy = by + bh / 2;
    p.setStroke(new BasicStroke(1.8f));
    p.drawLine(x + 103, cy, x + 120, cy);
    p.drawPolyline(new int[] {x + 114, x + 120, x + 114}, new int[] {cy - 6, cy, cy + 6}, 3);
  }
}
