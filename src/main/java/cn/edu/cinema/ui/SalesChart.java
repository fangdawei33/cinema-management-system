package cn.edu.cinema.ui;

import java.awt.*;
import java.awt.geom.Path2D;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.List;
import javax.swing.*;

final class SalesChart extends JComponent {
  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MM/dd");
  private List<Map<String, Object>> totals = List.of();
  private LocalDate start = LocalDate.now();
  private double[] values = {};
  private long days, bucket;
  private int hover = -1;

  SalesChart() {
    addMouseMotionListener(
        new java.awt.event.MouseMotionAdapter() {
          public void mouseMoved(java.awt.event.MouseEvent e) {
            int x = e.getX() - 28, w = getWidth() * 55 / 100 - 56;
            if (values.length == 0 || x < 0 || x > w) {
              setToolTipText(null);
              hover = -1;
              repaint();
              return;
            }
            hover = (int) Math.round((double) x * (values.length - 1) / w);
            LocalDate day = start.plusDays(hover * bucket);
            String label = day.toString();
            if (bucket > 1)
              label += " 至 " + start.plusDays(Math.min(days, (hover + 1) * bucket) - 1);
            setToolTipText(label + "   ¥ " + Ui.money(values[hover]));
            repaint();
          }
        });
    addMouseListener(
        new java.awt.event.MouseAdapter() {
          public void mouseExited(java.awt.event.MouseEvent e) {
            hover = -1;
            repaint();
          }
        });
  }

  public Dimension getPreferredSize() {
    return new Dimension(
        1,
        getParent() == null
                || getParent().getParent() == null
                || getParent().getParent().getHeight() > 625
            ? 183
            : 142);
  }

  void update(
      List<Map<String, Object>> totals,
      List<Map<String, Object>> daily,
      LocalDate start,
      LocalDate end) {
    this.totals = totals;
    this.start = start;
    days = ChronoUnit.DAYS.between(start, end) + 1;
    bucket = Math.max(1, (days + 59) / 60);
    values = new double[(int) ((days + bucket - 1) / bucket)];
    hover = -1;
    for (var r : daily) {
      LocalDate d = LocalDate.parse(Ui.str(r, "dayKey").substring(0, 10));
      values[(int) (ChronoUnit.DAYS.between(start, d) / bucket)] +=
          ((Number) r.get("netRevenue")).doubleValue();
    }
    repaint();
  }

  protected void paintComponent(Graphics g) {
    Graphics2D a = CinemaArt.pen(g);
    int w = getWidth(), h = getHeight(), split = w * 55 / 100;
    a.setColor(Color.WHITE);
    a.fillRoundRect(0, 0, split, h, 22, 22);
    a.fillRoundRect(split + 16, 0, w - split - 16, h, 22, 22);
    a.setColor(Ui.INK);
    a.setFont(Ui.font(16, true));
    a.drawString("净票房趋势", 20, 29);
    a.drawString("影片上座率", split + 36, 29);
    a.setColor(Ui.MUTED);
    a.setFont(Ui.font(12, false));
    a.drawString(bucket <= 1 ? "每日 · 元" : "每 " + bucket + " 天 · 元", 118, 29);
    a.drawString("净票房前三", split + 134, 29);
    if (values.length > 0) {
      int left = 28, right = split - 28, base = h - 34, top = 57;
      double peak = Arrays.stream(values).max().orElse(0);
      a.setColor(Ui.LINE);
      for (int i = 0; i <= 2; i++)
        a.drawLine(left, base - (base - top) * i / 2, right, base - (base - top) * i / 2);
      int n = values.length;
      Path2D path = new Path2D.Double();
      int labelStep = Math.max(1, (n + 4) / 5);
      for (int i = 0; i < n; i++) {
        int x = n == 1 ? (left + right) / 2 : left + (right - left) * i / (n - 1);
        int y = base - (int) Math.round((base - top) * values[i] / Math.max(peak, .01));
        if (i == 0) path.moveTo(x, y);
        else path.lineTo(x, y);
        if (i % labelStep == 0 || i == n - 1 && n % labelStep != 2) {
          a.setColor(Ui.MUTED);
          a.drawString(DATE.format(start.plusDays(i * bucket)), x - 16, base + 22);
        }
        if (n <= 14 || i == hover) {
          a.setColor(new Color(0x456cd3));
          a.fillOval(x - 3, y - 3, 7, 7);
          if (i == hover || values[i] == peak && i == firstPeak(peak)) {
            String text = "¥ " + Ui.money(values[i]);
            int width = a.getFontMetrics().stringWidth(text);
            a.drawString(text, Math.min(right - width, Math.max(left, x - width / 2)), y - 9);
          }
        }
      }
      if (n > 1) {
        a.setColor(new Color(0x456cd3));
        a.setStroke(new BasicStroke(2.4f));
        a.draw(path);
        path.lineTo(right, base);
        path.lineTo(left, base);
        path.closePath();
        a.setPaint(
            new GradientPaint(
                0, top, new Color(70, 110, 222, 70), 0, base, new Color(70, 110, 222, 8)));
        a.fill(path);
      }
    }
    for (int i = 0; i < Math.min(3, totals.size()); i++) {
      int y = 45 + (h - 48) * (2 * i + 1) / 6;
      var row = totals.get(i);
      double pct = row.get("occupancy") instanceof Number v ? v.doubleValue() : 0;
      a.setFont(Ui.font(13, true));
      a.setColor(Ui.INK);
      a.drawString(Movie.clip(a, Ui.str(row, "movieTitle"), 101), split + 36, y + 4);
      int track = w - split - 242;
      a.setColor(new Color(0xf0f2f6));
      a.fillRoundRect(split + 148, y - 5, track, 10, 10, 10);
      a.setColor(new Color[] {Ui.GREEN, new Color(0x5277d9), Ui.ACCENT}[i]);
      a.fillRoundRect(split + 148, y - 5, (int) (track * pct / 100), 10, 10, 10);
      a.drawString(Ui.money(pct) + "%", w - 77, y + 4);
    }
    if (totals.isEmpty()) {
      a.setColor(Ui.MUTED);
      a.drawString("所选日期没有排片", split + 36, h / 2 + 8);
    }
    a.dispose();
  }

  private int firstPeak(double peak) {
    for (int i = 0; i < values.length; i++) if (values[i] == peak) return i;
    return -1;
  }
}
