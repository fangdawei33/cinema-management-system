package cn.edu.cinema.ui;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** An order review and its receipt are rendered from the same screening snapshot. */
final class TicketDialog extends JDialog {
  private boolean confirmed;
  private final JFrame owner;

  TicketDialog(JFrame owner, Map<String, Object> show, String seats, String amount, Number order) {
    super(owner, order == null ? "确认订单" : "出票成功", true);
    this.owner = owner;
    setUndecorated(true);
    setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    getRootPane().setWindowDecorationStyle(JRootPane.NONE);
    String film = Ui.str(show, "movieTitle");
    boolean paid = order != null;
    boolean history = show.containsKey("status");
    boolean refunded = "REFUNDED".equals(show.get("status"));
    if (history) setTitle("电子电影票");
    Movie movie = Movie.of(film);
    JPanel panel =
        new JPanel(new BorderLayout()) {
          protected void paintChildren(Graphics g) {
            Graphics2D a = (Graphics2D) g.create();
            if (getClientProperty("issued") instanceof Float t) {
              a.translate(0, 28 * (1 - t));
              a.setComposite(AlphaComposite.SrcOver.derive(t));
            }
            super.paintChildren(a);
            a.dispose();
          }
        };
    if (paid && !history) {
      panel.putClientProperty("issued", 0f);
      addWindowListener(
          new java.awt.event.WindowAdapter() {
            public void windowOpened(java.awt.event.WindowEvent e) {
              long start = System.nanoTime();
              new Timer(
                      16,
                      tick -> {
                        float t = Math.min(1, (System.nanoTime() - start) / 360000000f);
                        panel.putClientProperty("issued", 1 - (1 - t) * (1 - t));
                        panel.repaint();
                        if (t >= 1 || !isShowing()) ((Timer) tick.getSource()).stop();
                      })
                  .start();
            }
          });
    }
    panel.setBackground(CustomerView.CARD);
    JPanel art =
        new JPanel(new BorderLayout()) {
          protected void paintComponent(Graphics g) {
            Graphics2D a = CinemaArt.pen(g);
            int width = getWidth(), height = getHeight();
            movie.panorama(a, width, height, .18);
            a.setPaint(
                new GradientPaint(0, 0, new Color(27, 35, 54, 0), 0, height, CustomerView.CARD));
            a.fillRect(0, 0, width, height);
            a.dispose();
          }
        };
    art.setPreferredSize(new Dimension(474, 160));
    art.setBorder(new EmptyBorder(15, 26, 12, 15));
    JPanel top = Ui.panel(new BorderLayout());
    JLabel brand = Ui.bold("光影影院", 14, CustomerView.INK);
    brand.setIcon(CinemaArt.icon("goldLogo", 19, movie.ink()));
    brand.setIconTextGap(8);
    top.add(brand);
    JButton close = CustomerView.button("×", false, this::dispose);
    close.setFont(Ui.font(19, false));
    close.setMargin(new Insets(0, 0, 2, 0));
    close.setPreferredSize(new Dimension(31, 31));
    close.getAccessibleContext().setAccessibleName("关闭");
    top.add(close, BorderLayout.EAST);
    art.add(top, BorderLayout.NORTH);
    JPanel text = Ui.panel(new BorderLayout(0, 6));
    text.add(
        Ui.bold(
            paid
                ? (refunded ? "已退票" : history ? "电子票" : "出票成功") + "   /   订单号  " + order
                : "确认订单   /   ORDER REVIEW",
            13,
            movie.ink()),
        BorderLayout.NORTH);
    JLabel title = Ui.bold(film, film.length() > 14 ? 19 : 27, CustomerView.INK);
    title.setToolTipText(film);
    text.add(title);
    art.add(text, BorderLayout.SOUTH);
    panel.add(art, BorderLayout.NORTH);

    JPanel details = Ui.panel(new BorderLayout(0, 17));
    details.setBorder(new EmptyBorder(7, 26, 17, 26));
    JPanel info = Ui.panel(new GridLayout(1, 2, 12, 0));
    var time = Ui.time(show.get("startTime"));
    info.add(pair("放映时间", time.format(DateTimeFormatter.ofPattern("yyyy/MM/dd   HH:mm"))));
    info.add(pair("影厅", Ui.str(show, "hallName")));
    details.add(info, BorderLayout.NORTH);
    JPanel picked = Ui.panel(new BorderLayout(0, 7));
    int count = seats.split("、").length;
    picked.add(Ui.label("已选座位   ·   " + count + " 张", 13, CustomerView.MUTED), BorderLayout.NORTH);
    JPanel chips = Ui.panel(new GridLayout(0, 4, 8, 7));
    for (String seat : seats.split("、")) {
      JLabel chip = Ui.bold(seat, 14, movie.ink());
      chip.setHorizontalAlignment(SwingConstants.CENTER);
      chip.setPreferredSize(new Dimension(90, 34));
      JPanel surface =
          new JPanel(new BorderLayout()) {
            protected void paintComponent(Graphics g) {
              Graphics2D a = CinemaArt.pen(g);
              a.setColor(movie.tint());
              a.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
              a.setColor(movie.tint());
              a.drawRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 12, 12);
              a.dispose();
            }
          };
      surface.setOpaque(false);
      surface.add(chip);
      chips.add(surface);
    }
    if (count > 12) {
      JScrollPane scroll = CustomerView.scroll(chips);
      scroll.setPreferredSize(new Dimension(1, 117));
      picked.add(scroll);
    } else picked.add(chips);
    details.add(picked);
    panel.add(details);
    JPanel bottom = Ui.panel(new BorderLayout(0, 15));
    bottom.add(
        new JComponent() {
          public Dimension getPreferredSize() {
            return new Dimension(1, 20);
          }

          protected void paintComponent(Graphics g) {
            Graphics2D a = CinemaArt.pen(g);
            a.setColor(new Color(0x52627d));
            a.setStroke(new BasicStroke(1, 0, 0, 1, new float[] {5, 5}, 0));
            a.drawLine(18, 10, getWidth() - 18, 10);
            a.setColor(CustomerView.BG);
            a.fillOval(-10, 0, 20, 20);
            a.fillOval(getWidth() - 10, 0, 20, 20);
            a.dispose();
          }
        },
        BorderLayout.NORTH);
    JPanel summary = Ui.panel(new BorderLayout(0, paid ? 13 : 20));
    summary.setBorder(new EmptyBorder(0, 26, 24, 26));
    JPanel total = Ui.panel(new BorderLayout());
    total.add(
        pair(
            refunded ? "已整单退票" : paid ? "模拟付款成功" : "模拟付款，不会实际扣款",
            history
                ? (refunded ? "原订单金额" : "实付金额")
                : "¥ " + Ui.money(show.get("price")) + "   ×   " + count + " 张"));
    total.add(Ui.bold(amount, 29, CustomerView.ACCENT), BorderLayout.EAST);
    summary.add(total, BorderLayout.NORTH);
    if (paid) {
      JLabel stamp =
          Ui.bold(
              refunded ? "已退票   ·   座位已释放" : "电子电影票   ·   " + count + " 张",
              14,
              refunded ? CustomerView.MUTED : movie.ink());
      stamp.setHorizontalAlignment(SwingConstants.CENTER);
      summary.add(stamp, BorderLayout.CENTER);
    }
    JPanel actions = Ui.panel(new BorderLayout(12, 0));
    if (!paid) {
      JButton back = CustomerView.button("返回选座", false, this::dispose);
      back.setPreferredSize(new Dimension(135, 46));
      actions.add(back, BorderLayout.WEST);
    }
    JButton submit =
        CustomerView.button(
            paid ? "完成" : "确认模拟付款",
            true,
            () -> {
              confirmed = true;
              dispose();
            });
    submit.setPreferredSize(new Dimension(180, 46));
    submit.setIcon(CinemaArt.icon("ticket", 19, CustomerView.BG));
    actions.add(submit);
    summary.add(actions, BorderLayout.SOUTH);
    bottom.add(summary);
    panel.add(bottom, BorderLayout.SOUTH);
    setContentPane(panel);
    getRootPane()
        .registerKeyboardAction(
            e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
    pack();
    setSize(474, getHeight());
    validate();
    if (getGraphicsConfiguration()
        .getDevice()
        .isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT)) {
      java.awt.geom.Area shape =
          new java.awt.geom.Area(
              new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 30, 30));
      int y = bottom.getY();
      for (int x : new int[] {-10, getWidth() - 10})
        shape.subtract(new java.awt.geom.Area(new java.awt.geom.Ellipse2D.Double(x, y, 20, 20)));
      setShape(shape);
    }
    setLocationRelativeTo(owner);
  }

  private static JPanel pair(String name, String value) {
    JPanel p = Ui.panel(new BorderLayout(0, 5));
    p.add(Ui.label(name, 13, CustomerView.MUTED), BorderLayout.NORTH);
    JLabel l = Ui.bold(value, 16, CustomerView.INK);
    l.setToolTipText(value);
    p.add(l);
    return p;
  }

  boolean open() {
    Component old = owner.getGlassPane();
    JComponent shade =
        new JComponent() {
          protected void paintComponent(Graphics g) {
            g.setColor(new Color(3, 6, 13, 179));
            g.fillRect(0, 0, getWidth(), getHeight());
          }
        };
    owner.setGlassPane(shade);
    shade.setVisible(true);
    try {
      setVisible(true);
      return confirmed;
    } finally {
      shade.setVisible(false);
      owner.setGlassPane(old);
    }
  }
}
