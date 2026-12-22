package cn.edu.cinema.ui;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Customer surfaces use local styles so administrator windows keep their daylight theme. */
final class CustomerView {
  static final Color BG = new Color(0x0f1422),
      CARD = new Color(0x1b2336),
      LINE = new Color(0x323d53),
      INK = new Color(0xf6f7ff),
      MUTED = new Color(0xb1bdd4),
      ACCENT = new Color(0xffba7c);
  static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

  static void titleBar(RootPaneContainer window) {
    window.getRootPane().putClientProperty("JRootPane.titleBarBackground", BG);
    window.getRootPane().putClientProperty("JRootPane.titleBarForeground", MUTED);
    ((Window) window).setBackground(BG);
  }

  static JButton button(String text, boolean main, Runnable action) {
    JButton b = Ui.button(text, action);
    style(b, main);
    return b;
  }

  static void style(JButton b, boolean main) {
    b.setBackground(main ? ACCENT : new Color(0x28334b));
    b.setForeground(main ? BG : INK);
    b.setFont(Ui.font(14, true));
    b.putClientProperty(
        "FlatLaf.style",
        "borderWidth: 0; default.borderWidth: 0; default.focusColor: #ffbc86; focusWidth: 1;"
            + " focusColor: #ffdaae; arc: 18; disabledBackground: #344159; disabledText: #b3bfd4; "
            + (main
                ? "hoverBackground: #ffd19c; pressedBackground: #f7a56d"
                : "hoverBackground: #3c4b68; pressedBackground: #313d56"));
  }

  static void field(JTextField text) {
    text.setForeground(INK);
    text.setBackground(new Color(0x1b2336));
    text.setCaretColor(INK);
    text.putClientProperty(
        "FlatLaf.style",
        "arc: 18; borderColor: #36435d; focusedBorderColor: #ffbc86; focusWidth: 0;"
            + " placeholderForeground: #9eaecb");
  }

  static JPanel card(LayoutManager layout) {
    JPanel p =
        new JPanel(layout) {
          protected void paintComponent(Graphics g) {
            Graphics2D a = CinemaArt.pen(g);
            a.setPaint(new GradientPaint(0, 0, new Color(0x202a40), 0, getHeight(), CARD));
            a.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 28, 28);
            a.setColor(LINE);
            a.drawRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 28, 28);
            a.dispose();
          }
        };
    p.setOpaque(false);
    p.setBorder(new EmptyBorder(18, 20, 16, 20));
    return p;
  }

  static JPanel header(
      String user,
      Map<String, JButton> tabs,
      Consumer<String> navigate,
      Runnable password,
      Runnable logout) {
    JPanel bar = Ui.panel(new BorderLayout());
    bar.setBorder(new EmptyBorder(0, 30, 0, 30));
    bar.setPreferredSize(new Dimension(1, 68));
    JPanel start = Ui.panel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    JLabel logo = Ui.bold("光影影院", 21, INK);
    logo.setIcon(CinemaArt.icon("goldLogo", 30, ACCENT));
    logo.setIconTextGap(11);
    logo.setPreferredSize(new Dimension(151, 68));
    start.add(logo);
    JLabel brand = Ui.bold("LUMA  CINEMA", 11, ACCENT);
    brand.setFont(
        new Font("Segoe UI", Font.BOLD, 11)
            .deriveFont(Map.of(java.awt.font.TextAttribute.TRACKING, .15f)));
    brand.setBorder(new EmptyBorder(4, 0, 0, 48));
    start.add(brand);
    for (String key : new String[] {"ticket", "orders"}) {
      JButton b =
          new JButton(key.equals("ticket") ? "电影首页" : "我的订单") {
            protected void paintComponent(Graphics g) {
              super.paintComponent(g);
              if (isSelected() || getModel().isRollover()) {
                Graphics2D a = CinemaArt.pen(g);
                a.setColor(isSelected() ? ACCENT : MUTED);
                a.fillRoundRect(getWidth() / 2 - 16, getHeight() - 10, 32, 3, 3, 3);
                a.dispose();
              }
            }
          };
      b.addActionListener(e -> navigate.accept(key));
      b.setPreferredSize(new Dimension(120, 68));
      b.setMargin(new Insets(0, 0, 0, 0));
      b.setContentAreaFilled(false);
      b.setBorder(null);
      b.setOpaque(false);
      b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
      b.setIcon(CinemaArt.icon(key, 18, null));
      b.setIconTextGap(8);
      start.add(b);
      tabs.put(key, b);
    }
    bar.add(start, BorderLayout.WEST);
    JPopupMenu menu = new JPopupMenu();
    menu.setBackground(CARD);
    menu.setBorder(BorderFactory.createLineBorder(LINE));
    for (String label : new String[] {"修改密码", "退出登录"}) {
      boolean pass = label.equals("修改密码");
      JMenuItem item = new JMenuItem(label, CinemaArt.icon(pass ? "key" : "exit", 16, MUTED));
      item.setBackground(CARD);
      item.setForeground(INK);
      item.setPreferredSize(new Dimension(155, 40));
      item.putClientProperty(
          "FlatLaf.style", "selectionBackground: #344159; selectionForeground: #ffbc86");
      item.addActionListener(e -> (pass ? password : logout).run());
      menu.add(item);
    }
    JButton profile =
        new JButton((user.length() > 10 ? user.substring(0, 9) + "…" : user) + "   ﹀");
    style(profile, false);
    profile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    profile.setIconTextGap(8);
    profile.setToolTipText(user + " · 账号设置");
    profile.setIcon(CinemaArt.icon("user", 18, ACCENT));
    profile.setBackground(BG);
    profile.addActionListener(e ->
        menu.show(
            profile, profile.getWidth() - menu.getPreferredSize().width, profile.getHeight()));
    JPanel end = Ui.panel(new GridBagLayout());
    JLabel date =
        Ui.label(
            LocalDate.now()
                .format(DateTimeFormatter.ofPattern("M月d日  EEEE", java.util.Locale.CHINA)),
            13,
            MUTED);
    date.setIcon(CinemaArt.icon("calendar", 16, MUTED));
    date.setIconTextGap(8);
    end.add(date);
    end.add(Ui.label("      │   ", 14, LINE));
    end.add(profile);
    bar.add(end, BorderLayout.EAST);
    return bar;
  }

  static JScrollPane scroll(JComponent view) {
    JScrollPane s = new JScrollPane(view);
    s.setBorder(BorderFactory.createEmptyBorder());
    s.getViewport().setBackground(CARD);
    s.getVerticalScrollBar().setUnitIncrement(32);
    for (JScrollBar b : new JScrollBar[] {s.getVerticalScrollBar(), s.getHorizontalScrollBar()}) {
      b.setBackground(CARD);
      b.putClientProperty(
          "FlatLaf.style", "thumb: #495878; track: #1b2336; hoverThumbColor: #667694; width: 8");
    }
    return s;
  }

  static JComponent screen() {
    return new JComponent() {
      public Dimension getPreferredSize() {
        return new Dimension(1, 71);
      }

      protected void paintComponent(Graphics g) {
        Graphics2D a = CinemaArt.pen(g);
        int w = getWidth(), mid = w / 2;
        var arc = new QuadCurve2D.Double(w * .16, 22, mid, -1, w * .84, 22);
        var beam = new Path2D.Double();
        beam.append(arc, false);
        beam.lineTo(w * .92, 51);
        beam.lineTo(w * .08, 51);
        beam.closePath();
        a.setPaint(
            new GradientPaint(
                0, 10, new Color(128, 135, 227, 80), 0, 51, new Color(138, 115, 215, 0)));
        a.fill(beam);
        for (int width = 18; width > 2; width -= 3) {
          a.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
          a.setColor(new Color(129, 120, 233, 8));
          a.draw(arc);
        }
        a.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        a.setPaint(
            new LinearGradientPaint(
                w * .16f,
                0,
                w * .84f,
                0,
                new float[] {0, .5f, 1},
                new Color[] {new Color(0x667da6), new Color(0xd4e6ff), new Color(0x667da6)}));
        a.draw(arc);
        a.setFont(Ui.font(13, false));
        String label = "银  幕  中  央";
        a.setColor(new Color(0xc5daf6));
        a.drawString(label, mid - a.getFontMetrics().stringWidth(label) / 2, 40);
        a.dispose();
      }
    };
  }

  static void animateSeat(JToggleButton b) {
    if (b.getClientProperty("timer") instanceof Timer old) old.stop();
    long start = System.nanoTime();
    Timer timer =
        new Timer(
            16,
            e -> {
              float t = Math.min(1, (System.nanoTime() - start) / 210000000f);
              b.putClientProperty("pulse", t);
              b.repaint();
              if (t == 1) ((Timer) e.getSource()).stop();
            });
    b.putClientProperty("timer", timer);
    timer.start();
  }

  record Seat(int state, int width, int height, String number) implements Icon {
    public int getIconWidth() {
      return width;
    }

    public int getIconHeight() {
      return height;
    }

    public void paintIcon(Component c, Graphics g, int x, int y) {
      Graphics2D p = CinemaArt.pen(g);
      p.translate(x, y);
      int w = width, h = height;
      if (c instanceof AbstractButton b && b.getClientProperty("pulse") instanceof Float t) {
        float scale = 1 - .16f * (float) Math.sin(t * Math.PI);
        p.translate(w * (1 - scale) / 2, h * (1 - scale) / 2);
        p.scale(scale, scale);
      }
      boolean hover =
          c instanceof AbstractButton b
              && b.isEnabled()
              && (b.getModel().isRollover() || b.isFocusOwner());
      Color top =
          switch (state) {
            case 1 -> new Color(0xffda9d);
            case 2 -> new Color(0x934f64);
            case 3 -> new Color(0x232d41);
            default -> hover ? new Color(0x846956) : new Color(0x4e6487);
          };
      Color bottom =
          switch (state) {
            case 1 -> new Color(0xfa9757);
            case 2 -> new Color(0x683d52);
            case 3 -> new Color(0x232d41);
            default -> new Color(0x344663);
          };
      int pad = Math.max(2, w / 9), round = Math.min(h / 2, 11);
      p.setPaint(new GradientPaint(0, 0, top, 0, h, bottom));
      p.fillRoundRect(pad, 1, w - 2 * pad, h - 5, round, round);
      Color rim =
          hover || state == 1
              ? ACCENT
              : state == 0
                  ? new Color(0x738aad)
                  : state == 2 ? new Color(0x683d52) : new Color(0x42516b);
      p.setColor(rim);
      p.drawRoundRect(pad, 1, w - 2 * pad, h - 5, round, round);
      p.setStroke(
          new BasicStroke(Math.max(2f, h * .09f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      Path2D arm = new Path2D.Double();
      arm.moveTo(1.5, h * .54);
      arm.lineTo(1.5, h - 5);
      arm.quadTo(1.5, h - 1.5, 6, h - 1.5);
      arm.lineTo(w - 6, h - 1.5);
      arm.quadTo(w - 1.5, h - 1.5, w - 1.5, h - 5);
      arm.lineTo(w - 1.5, h * .54);
      p.draw(arm);
      int cx = w / 2, cy = h / 2 - 1;
      if (state == 0) {
        p.setFont(Ui.font(Math.min(13, Math.max(9, h / 2 - 1)), false));
        p.setColor(hover ? ACCENT : new Color(0xedf4ff));
        p.drawString(
            number,
            cx - p.getFontMetrics().stringWidth(number) / 2,
            cy + (p.getFontMetrics().getAscent() - p.getFontMetrics().getDescent()) / 2);
      } else {
        p.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int d = Math.min(5, h / 5);
        if (state == 1) {
          p.setColor(BG);
          p.drawPolyline(
              new int[] {cx - d, cx - 1, cx + d}, new int[] {cy, cy + d - 1, cy - d + 1}, 3);
        } else {
          p.setColor(state == 2 ? new Color(0xffc8d5) : MUTED);
          if (state == 2) p.drawLine(cx - d, cy, cx + d, cy);
          else {
            p.drawLine(cx - d, cy - d, cx + d, cy + d);
            p.drawLine(cx - d, cy + d, cx + d, cy - d);
          }
        }
      }
      p.dispose();
    }
  }

  static JPanel orders(
      Ui.Grid grid,
      JTextField from,
      JTextField to,
      Runnable query,
      Runnable refund,
      Runnable view) {
    JPanel page = Ui.panel(new BorderLayout(0, 23));
    page.setBorder(new EmptyBorder(20, 0, 0, 0));
    JPanel heading = Ui.panel(new GridLayout(2, 1, 0, 5));
    heading.add(Ui.bold("我的订单", 25, INK));
    heading.add(Ui.label("按下单日期查询，开场前可整单退票。退款为模拟操作。", 14, MUTED));
    page.add(heading, BorderLayout.NORTH);
    JPanel body = card(new BorderLayout(0, 18));
    JPanel bar = Ui.panel(new FlowLayout(FlowLayout.LEFT, 10, 0));
    field(from);
    field(to);
    bar.add(Ui.label("下单日期", 14, MUTED));
    bar.add(from);
    bar.add(Ui.label("至", 14, MUTED));
    bar.add(to);
    bar.add(button("查询订单", true, query));
    bar.add(button("查看电子票", false, view));
    bar.add(button("整单退票", false, refund));
    body.add(bar, BorderLayout.NORTH);
    JTable table = grid.table;
    table.setBackground(CARD);
    table.setForeground(INK);
    table.addMouseListener(
        new MouseAdapter() {
          public void mouseClicked(MouseEvent e) {
            if (e.getClickCount() == 2 && table.rowAtPoint(e.getPoint()) >= 0) view.run();
          }
        });
    table.setGridColor(LINE);
    table.setSelectionBackground(new Color(0x383549));
    table.setSelectionForeground(ACCENT);
    table.getTableHeader().setBackground(LINE);
    table.getTableHeader().setForeground(INK);
    table
        .getTableHeader()
        .putClientProperty(
            "FlatLaf.style", "separatorColor: #36435d; bottomSeparatorColor: #36435d");
    table.setDefaultRenderer(
        Object.class,
        new javax.swing.table.DefaultTableCellRenderer() {
          public Component getTableCellRendererComponent(
              JTable t, Object value, boolean selected, boolean focus, int row, int column) {
            super.getTableCellRendererComponent(t, value, selected, false, row, column);
            setHorizontalAlignment(CENTER);
            setForeground(
                selected
                    ? ACCENT
                    : "已售票".equals(value)
                        ? new Color(0x88dabc)
                        : "已退票".equals(value) ? MUTED : INK);
            setToolTipText(getText());
            return this;
          }
        });
    body.add(scroll(table));
    page.add(body);
    return page;
  }
}
