package cn.edu.cinema.ui;

import cn.edu.cinema.service.CinemaService;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Chinese desktop workstation. All database work is executed in SwingWorker. */
public final class MainFrame extends JFrame {
  private final CinemaService service;
  private final CardLayout cards = new CardLayout();
  private final JPanel content = new JPanel(cards);
  private final JLabel status = Ui.label("就绪", 12, Ui.MUTED);
  private final Map<String, JButton> navButtons = new LinkedHashMap<>();
  private boolean busy;
  private final JPanel seatGrid = Ui.panel(new GridBagLayout());
  private final JLabel selection = Ui.label("尚未选座", 14, Ui.MUTED);
  private final JTextField movieSearch = Ui.field("", 16);
  private final JButton sellButton = Ui.primary("确认购票 · 模拟付款", this::sell);
  private final Set<Integer> selectedSeats = new LinkedHashSet<>();
  private Map<String, Object> currentShow;
  private List<Map<String, Object>> currentSeats = List.of();
  private final JTextField orderFrom = Ui.field(LocalDate.now().minusDays(7).toString(), 10),
      orderTo = Ui.field(LocalDate.now().toString(), 10);
  private final Ui.Grid orderGrid =
      new Ui.Grid(
          new String[] {"订单号", "影片", "影厅", "场次时间", "座位", "金额", "状态", "创建时间", "下单人"},
          "id",
          "movieTitle",
          "hallName",
          "startTime",
          "seats",
          "totalAmount",
          "status",
          "createdAt",
          "buyer");
  private final JTextField statsFrom = Ui.field(LocalDate.now().toString(), 10),
      statsTo = Ui.field(LocalDate.now().plusDays(7).toString(), 10);
  private final Ui.Grid statsGrid =
      new Ui.Grid(
          new String[] {"影片", "场次数", "累计售票", "退票数", "有效票数", "净票房", "可售座位", "上座率 %"},
          "movieTitle",
          "showCount",
          "soldCount",
          "refundCount",
          "netTickets",
          "netRevenue",
          "capacity",
          "occupancy");
  private final JLabel revenue = Ui.heading("¥ 0.00"),
      tickets = Ui.heading("0"),
      occupancy = Ui.heading("0.00 %");
  private final Ui.Grid movieGrid =
      new Ui.Grid(new String[] {"影片编号", "影片名称", "片长 / 分钟"}, "id", "title", "durationMinutes");
  private final Ui.Grid hallGrid =
      new Ui.Grid(new String[] {"影厅编号", "影厅名称", "总座位数"}, "id", "name", "totalSeats");
  private final Ui.Grid adminShowGrid =
      new Ui.Grid(
          new String[] {"编号", "影片", "影厅", "开场时间", "结束时间", "票价", "清场间隔 / 分钟", "余座"},
          "id",
          "movieTitle",
          "hallName",
          "startTime",
          "endTime",
          "price",
          "cleanupMinutes",
          "availableSeats");
  private final Ui.Grid logGrid =
      new Ui.Grid(
          new String[] {"日志编号", "订单号", "原状态", "新状态", "操作时间", "操作人"},
          "id",
          "orderId",
          "oldStatus",
          "newStatus",
          "changedAt",
          "actor");

  public MainFrame(CinemaService service) {
    super("影院排片与售票管理系统");
    this.service = service;
    if (service.user().isCustomer()) {
      CustomerView.titleBar(this);
      setTitle("影院购票 · " + service.user().displayName());
    }
    setDefaultCloseOperation(EXIT_ON_CLOSE);
    setIconImage(CinemaArt.logo());
    Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
    setMinimumSize(new Dimension(Math.min(1080, usable.width), Math.min(690, usable.height)));
    setSize(Math.min(1360, usable.width), Math.min(880, usable.height));
    setLocationRelativeTo(null);
    JPanel shell = new JPanel(new BorderLayout());
    JPanel workspace = new JPanel(new BorderLayout(0, 16));
    boolean customer = service.user().isCustomer();
    if (customer) {
      shell.setBackground(CustomerView.BG);
      workspace.setOpaque(false);
      workspace.setBorder(new EmptyBorder(0, 26, 20, 26));
      shell.add(
          CustomerView.header(
              service.user().displayName(),
              navButtons,
              this::navigate,
              this::passwordForm,
              this::logout),
          BorderLayout.NORTH);
    } else {
      shell.setBackground(Ui.BG);
      shell.add(sidebar(), BorderLayout.WEST);

      workspace.setBackground(Ui.BG);
      workspace.setBorder(new EmptyBorder(22, 24, 14, 24));
      JPanel top = Ui.panel(new BorderLayout());
      day.setText(
          LocalDate.now()
              .format(
                  java.time.format.DateTimeFormatter.ofPattern("yyyy年M月d日   EEEE", Locale.CHINA)));
      day.setIcon(CinemaArt.icon("calendar", 16, Ui.MUTED));
      day.setIconTextGap(8);
      top.add(day, BorderLayout.WEST);
      JLabel profile =
          Ui.label(
              service.user().displayName() + "   /   " + service.user().roleName(), 13, Ui.INK);
      profile.setIcon(CinemaArt.icon("user", 18, Ui.MUTED));
      profile.setIconTextGap(7);
      top.add(profile, BorderLayout.EAST);
      workspace.add(top, BorderLayout.NORTH);

      workspace.add(status, BorderLayout.SOUTH);
    }
    content.setOpaque(false);
    if (customer) content.add(ticketPage(), "ticket");
    content.add(orderPage(), "orders");
    if (service.user().isAdmin()) {
      content.add(userPage(), "user");
      content.add(statsPage(), "stats");
      content.add(adminPage(), "admin");
      content.add(logPage(), "logs");
    }
    workspace.add(content, BorderLayout.CENTER);
    shell.add(workspace, BorderLayout.CENTER);
    setContentPane(shell);
    SwingUtilities.invokeLater(() -> navigate(customer ? "ticket" : "admin"));
  }

  private JPanel sidebar() {
    JPanel side = new JPanel();
    side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
    side.setBackground(Ui.NAVY);
    side.setPreferredSize(new Dimension(198, 0));
    side.setBorder(new EmptyBorder(27, 14, 22, 14));
    JLabel brand = CinemaArt.brand(21);
    brand.setBorder(new EmptyBorder(0, 9, 0, 0));
    brand.setAlignmentX(0);
    side.add(brand);
    side.add(Box.createVerticalStrut(37));
    group(side, "管理中心");
    nav(side, "admin", "影院管理");
    nav(side, "user", "用户管理");
    nav(side, "orders", "订单管理");
    nav(side, "stats", "票房统计");
    nav(side, "logs", "订单日志");
    side.add(Box.createVerticalGlue());
    group(side, "账号设置");

    JButton passwordButton = Ui.button("修改密码", this::passwordForm);
    styleNav(passwordButton, "key");
    side.add(passwordButton);
    side.add(Box.createVerticalStrut(8));
    JButton out = Ui.button("退出登录", this::logout);
    styleNav(out, "exit");
    side.add(out);
    return side;
  }

  private void logout() {
    if (!busy && Ui.confirm(this, "退出当前账号？")) {
      new LoginFrame().setVisible(true);
      dispose();
    }
  }

  private void passwordForm() {
    JPasswordField oldPass = new JPasswordField(20),
        newPass = new JPasswordField(20),
        confirm = new JPasswordField(20);
    JPanel form = Ui.form("当前密码", oldPass, "新密码（至少10位）", newPass, "确认新密码", confirm);
    if (JOptionPane.showConfirmDialog(
            this, form, "修改登录密码", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE)
        != JOptionPane.OK_OPTION) return;
    char[] oldValue = oldPass.getPassword(),
        newValue = newPass.getPassword(),
        confirmValue = confirm.getPassword();
    boolean matches = Arrays.equals(newValue, confirmValue);
    Arrays.fill(confirmValue, '\0');
    if (!matches) {
      Arrays.fill(oldValue, '\0');
      Arrays.fill(newValue, '\0');
      JOptionPane.showMessageDialog(this, "两次新密码不一致。");
      return;
    }
    change(
        "正在修改密码…",
        () -> service.changePassword(oldValue, newValue),
        () -> JOptionPane.showMessageDialog(this, "密码已修改，下次登录请使用新密码。"));
  }

  private void group(JPanel side, String text) {
    JLabel l = Ui.label(text, 12, new Color(0x91A3C4));
    l.setBorder(new EmptyBorder(0, 14, 12, 0));
    l.setAlignmentX(0);
    side.add(l);
  }

  private void styleNav(JButton b, String key) {
    b.setFocusPainted(false);
    b.setAlignmentX(0);
    b.setMaximumSize(new Dimension(170, 46));
    b.setPreferredSize(new Dimension(170, 46));
    b.setHorizontalAlignment(SwingConstants.LEFT);
    b.setMargin(new Insets(8, 12, 8, 10));
    b.setIcon(CinemaArt.icon(key, 20, null));
    b.setIconTextGap(12);
    b.setBackground(Ui.NAVY);
    b.setForeground(new Color(0xD8E0F0));
    b.putClientProperty("JButton.buttonType", null);
    b.putClientProperty(
        "FlatLaf.style",
        "borderWidth: 0; hoverBackground: #2D3E5A; pressedBackground: #354768; focusWidth: 1");
  }

  private void nav(JPanel side, String key, String title) {
    JButton b = Ui.button(title, () -> navigate(key));
    styleNav(b, key);
    navButtons.put(key, b);
    side.add(b);
    side.add(Box.createVerticalStrut(8));
  }

  private JPanel page(String title, String subtitle) {
    JPanel p = Ui.panel(new BorderLayout(0, 18));
    JPanel h = Ui.panel(new GridLayout(2, 1, 0, 8));
    h.add(Ui.heading(title));
    h.add(Ui.label(subtitle, 13, Ui.MUTED));
    p.add(h, BorderLayout.NORTH);
    return p;
  }

  private void navigate(String key) {
    if (busy || !navButtons.containsKey(key)) return;
    if (service.user().isCustomer() && !canLeaveSeats()) return;
    if (service.user().isCustomer() && key.equals("orders")) selectedSeats.clear();
    cards.show(content, key);
    navButtons.forEach((k, b) -> {
      boolean active = k.equals(key);
      if (service.user().isCustomer()) {
        b.setSelected(active);
        b.setForeground(active ? CustomerView.ACCENT : CustomerView.MUTED);
        b.setFont(Ui.font(15, active));
        return;
      }
      b.setBackground(active ? new Color(0x30405D) : Ui.NAVY);
      b.setForeground(active ? Color.WHITE : new Color(0xD8E0F0));
      b.setIcon(CinemaArt.icon(k, 20, active ? new Color(0xFF9176) : null));
      b.setFont(Ui.font(14, active));
    });
    switch (key) {
      case "ticket" -> refreshShows();
      case "orders" -> refreshOrders();
      case "stats" -> refreshStats();
      case "admin" -> refreshAdmin();
      case "user" -> refreshUsers();
      case "logs" -> refreshLogs();
    }
  }

  private <T> void run(String message, Callable<T> work, Consumer<T> done) {
    if (busy) return;
    busy = true;
    status.setText(message);
    JComponent glass = (JComponent) getGlassPane();
    glass.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    if (glass.getMouseListeners().length == 0)
      glass.addMouseListener(new java.awt.event.MouseAdapter() {});
    glass.setVisible(true);
    new SwingWorker<T, Void>() {
      protected T doInBackground() throws Exception {
        return work.call();
      }

      protected void done() {
        busy = false;
        glass.setVisible(false);
        status.setText("就绪 · " + Ui.TIME.format(LocalDateTime.now()));
        try {
          done.accept(get());
        } catch (Exception ex) {
          status.setText("操作未完成，请检查提示");
          Ui.error(MainFrame.this, ex);
        }
      }
    }.execute();
  }

  private void change(String message, Checked change, Runnable refresh) {
    run(
        message,
        () -> {
          change.execute();
          return true;
        },
        x -> refresh.run());
  }

  @FunctionalInterface
  private interface Checked {
    void execute() throws Exception;
  }

  private JPanel toolbar(Component... children) {
    JPanel bar = Ui.panel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    for (Component c : children) bar.add(c);
    return bar;
  }

  private BookingView booking;
  private FilmBanner banner;

  private boolean canLeaveSeats() {
    return selectedSeats.isEmpty() || Ui.confirm(this, "离开后会清空当前选座，继续吗？");
  }

  private void changeSession() {
    if (busy || !canLeaveSeats()) return;
    currentSeats = List.of();
    currentShow = null;
    selectedSeats.clear();
    updateSelection();
    booking.backToShows();
  }

  private final JLabel seatNames = Ui.label("", 13, Ui.MUTED);
  private final JLabel amount = Ui.bold("¥ 0.00", 22, Ui.ACCENT);
  private final JLabel day = Ui.label("", 13, Ui.MUTED);

  private JPanel ticketPage() {
    banner =
        new FilmBanner(name -> {
          if (!busy) booking.openFilm(name);
        });
    JScrollPane seatScroll = CustomerView.scroll(seatGrid);
    javax.swing.Timer resize =
        new javax.swing.Timer(
            100,
            e -> {
              if (!currentSeats.isEmpty()) renderSeats();
            });
    resize.setRepeats(false);
    seatScroll.addComponentListener(
        new java.awt.event.ComponentAdapter() {
          public void componentResized(java.awt.event.ComponentEvent e) {
            resize.restart();
          }
        });

    movieSearch.putClientProperty("JTextField.placeholderText", "搜索影片名称");
    movieSearch.putClientProperty("JTextField.leadingIcon", CinemaArt.icon("search", 17, Ui.MUTED));
    movieSearch.putClientProperty("JTextField.showClearButton", true);
    movieSearch.putClientProperty(
        "JTextField.clearCallback",
        (Runnable)
            () -> {
              if (!busy) {
                movieSearch.setText("");
                refreshShows();
              }
            });
    movieSearch.addActionListener(e -> refreshShows());
    booking =
        new BookingView(
            banner,
            movieSearch,
            this::refreshShows,
            row -> {
              if (busy) return;
              booking.seatPage(row);
              loadSeats(row);
            });
    booking.seatLayout(
        seatScroll, selection, seatNames, amount, sellButton, this::changeSession, this::recommend);
    return booking;
  }

  private void refreshShows() {
    if (busy) return;
    String keyword = movieSearch.getText().trim().toLowerCase(Locale.ROOT);
    currentShow = null;
    currentSeats = List.of();
    selectedSeats.clear();
    seatGrid.removeAll();
    seatGrid.revalidate();
    seatGrid.repaint();
    updateSelection();
    run(
        "正在读取影片…",
        () -> service.table("catalog"),
        rows ->
            booking.showMovies(
                rows.stream()
                    .filter(r -> Ui.str(r, "movieTitle").toLowerCase(Locale.ROOT).contains(keyword))
                    .toList()));
  }

  private void loadSeats(Map<String, Object> row) {
    currentShow = null;
    currentSeats = List.of();
    selectedSeats.clear();
    seatGrid.removeAll();
    updateSelection();
    run(
        "正在读取座位…",
        () -> service.table("showSeats", Ui.number(row.get("id"))),
        rows -> {
          if (rows.isEmpty()) {
            JOptionPane.showMessageDialog(this, "本场已结束或没有可用座位，请重新选择。");
            refreshShows();
            return;
          }
          currentShow = row;
          currentSeats = rows;
          selectedSeats.clear();
          renderSeats();
        });
  }

  private void recommend(int count) {
    if (busy || currentShow == null) return;
    var seats = SeatSuggestion.find(currentSeats, count);
    if (seats.isEmpty()) {
      JOptionPane.showMessageDialog(this, "本场没有可用的 " + count + " 人连座，请减少人数或手动选座。");
      return;
    }
    selectedSeats.clear();
    selectedSeats.addAll(seats);
    renderSeats();
    for (Component child : seatGrid.getComponents())
      if (child instanceof JToggleButton b && b.isSelected()) CustomerView.animateSeat(b);
  }

  private void renderSeats() {
    seatGrid.removeAll();
    GridBagConstraints c = new GridBagConstraints();
    int rows = currentSeats.stream().mapToInt(s -> Ui.number(s.get("rowNo"))).max().orElse(1);
    int cols = currentSeats.stream().mapToInt(s -> Ui.number(s.get("colNo"))).max().orElse(1);
    Dimension area = seatGrid.getParent().getSize();
    int gap, h, pad, w;
    int pitch = (area.height - 10) / rows;
    gap = pitch < 25 ? 1 : pitch < 32 ? 2 : Math.min(11, pitch / 9);
    h = Math.max(20, Math.min(49, pitch - gap * 2));
    pad = Math.max(3, Math.min(10, (area.width - 90) / cols / 7));
    w = Math.max(25, Math.min(h + 10, (area.width - 90) / cols - 2 * pad));
    for (Map<String, Object> seat : currentSeats) {
      int id = Ui.number(seat.get("id")),
          r = Ui.number(seat.get("rowNo")),
          col = Ui.number(seat.get("colNo"));
      boolean usable = Ui.bool(seat.get("active")) && !Ui.bool(seat.get("sold"));
      if (col == 1) {
        c.gridx = 0;
        c.gridy = r - 1;
        c.insets = new Insets(0, 0, 0, 11);
        seatGrid.add(Ui.label(String.valueOf(r), 12, CustomerView.MUTED), c);
        c.gridx = cols + 1;
        c.insets = new Insets(0, 11, 0, 0);
        seatGrid.add(Ui.label(String.valueOf(r), 12, CustomerView.MUTED), c);
      }
      c.insets = new Insets(gap, col == cols / 2 + 1 && cols >= 8 ? pad + 23 : pad, gap, pad);
      JToggleButton b = new JToggleButton();
      b.setSelected(selectedSeats.contains(id));
      b.setEnabled(usable);
      b.setRolloverEnabled(true);
      b.setPreferredSize(new Dimension(w, h));
      b.setMargin(new Insets(0, 0, 0, 0));
      b.setBorder(null);
      b.setContentAreaFilled(false);
      b.setOpaque(false);
      b.setFocusPainted(false);
      b.setCursor(Cursor.getPredefinedCursor(usable ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
      b.setIcon(new CustomerView.Seat(0, w - 2, h - 2, String.valueOf(col)));
      b.setSelectedIcon(new CustomerView.Seat(1, w - 2, h - 2, ""));
      b.setDisabledIcon(
          new CustomerView.Seat(Ui.bool(seat.get("active")) ? 2 : 3, w - 2, h - 2, ""));
      b.getAccessibleContext().setAccessibleName(r + "排" + col + "座");
      b.setToolTipText(
          r
              + " 排 "
              + col
              + " 座"
              + (!Ui.bool(seat.get("active")) ? "（停用）" : Ui.bool(seat.get("sold")) ? "（已售）" : ""));
      b.addActionListener(e -> {
        if (busy) {
          b.setSelected(selectedSeats.contains(id));
          return;
        }
        if (b.isSelected() && selectedSeats.size() == 50) {
          b.setSelected(false);
          JOptionPane.showMessageDialog(this, "每笔订单最多选择 50 个座位。");
          return;
        }
        CustomerView.animateSeat(b);
        if (b.isSelected()) selectedSeats.add(id);
        else selectedSeats.remove(id);
        updateSelection();
      });
      c.gridx = col;
      c.gridy = r - 1;
      seatGrid.add(b, c);
    }
    seatGrid.revalidate();
    seatGrid.repaint();
    updateSelection();
  }

  private void updateSelection() {
    int count = selectedSeats.size();
    BigDecimal price =
        currentShow == null ? BigDecimal.ZERO : new BigDecimal(currentShow.get("price").toString());
    selection.setText("已选 " + count + " 座");
    amount.setText("¥ " + Ui.money(price.multiply(BigDecimal.valueOf(count))));
    String names =
        currentSeats.stream()
            .filter(s -> selectedSeats.contains(Ui.number(s.get("id"))))
            .map(s -> s.get("rowNo") + "排" + s.get("colNo") + "座")
            .collect(java.util.stream.Collectors.joining("    "));
    seatNames.setText(
        count == 0 ? "请选择座位" : count > 3 ? names.split("    ")[0] + " 等 " + count + " 个座位" : names);
    seatNames.setToolTipText(
        names.isEmpty()
            ? null
            : "<html>" + names.replaceAll("((?:[0-9]+排[0-9]+座    ){5})", "$1<br>") + "</html>");
    sellButton.setEnabled(count > 0 && currentShow != null);
  }

  private void sell() {
    if (busy || currentShow == null || selectedSeats.isEmpty()) return;
    int showId = Ui.number(currentShow.get("id"));
    List<Integer> seats = new ArrayList<>(selectedSeats);
    String seatNames =
        currentSeats.stream()
            .filter(r -> selectedSeats.contains(Ui.number(r.get("id"))))
            .map(r -> r.get("rowNo") + "排" + r.get("colNo") + "座")
            .reduce((a, b) -> a + "、" + b)
            .orElse("");
    Map<String, Object> show = currentShow;
    String total = amount.getText();
    if (booking != null) booking.showStep(3);
    boolean confirmed;
    try {
      confirmed = new TicketDialog(this, show, seatNames, total, null).open();
    } finally {
      if (booking != null) booking.showStep(2);
    }
    if (!confirmed) return;
    run(
        "正在提交订单…",
        () -> service.sell(showId, seats),
        id -> {
          if (booking != null) booking.showStep(4);
          new TicketDialog(this, show, seatNames, total, id).open();
          refreshShows();
        });
  }

  private void viewTicket() {
    var row = require(orderGrid, "订单");
    if (row == null || busy) return;
    new TicketDialog(
            this,
            row,
            Ui.str(row, "seats"),
            "¥ " + Ui.money(row.get("totalAmount")),
            (Number) row.get("id"))
        .open();
  }

  private JPanel orderPage() {
    if (service.user().isCustomer())
      return CustomerView.orders(
          orderGrid, orderFrom, orderTo, this::refreshOrders, this::refund, this::viewTicket);
    JPanel p = page("订单管理", "按下单日期查询全部订单，开场前可为用户办理整单退票。");
    JPanel body = Ui.card(new BorderLayout(0, 16));
    body.add(
        toolbar(
            new JLabel("创建日期"),
            orderFrom,
            new JLabel("至"),
            orderTo,
            Ui.primary("查询订单", this::refreshOrders),
            Ui.button("代办退票", this::refund)),
        BorderLayout.NORTH);
    body.add(orderGrid.scroll(), BorderLayout.CENTER);
    p.add(body, BorderLayout.CENTER);
    return p;
  }

  private LocalDate[] dates(JTextField from, JTextField to) {
    LocalDate a = LocalDate.parse(from.getText().trim()), b = LocalDate.parse(to.getText().trim());
    if (b.isBefore(a)) throw new IllegalArgumentException("结束日期不能早于开始日期。");
    return new LocalDate[] {a, b};
  }

  private void refreshOrders() {
    try {
      LocalDate[] d = dates(orderFrom, orderTo);
      run(
          "正在查询订单…",
          () -> service.table("orders", d[0], d[1]),
          rows -> {
            orderGrid.set(rows);
            status.setText("共 " + rows.size() + " 笔订单");
          });
    } catch (Exception ex) {
      Ui.error(this, new IllegalArgumentException("请输入有效的日期，格式为 yyyy-MM-dd，结束日期不能早于开始日期。"));
    }
  }

  private Map<String, Object> require(Ui.Grid g, String label) {
    Map<String, Object> r = g.selected();
    if (r == null) JOptionPane.showMessageDialog(this, "请先选择一条" + label + "。");
    return r;
  }

  private void refund() {
    Map<String, Object> row = require(orderGrid, "订单");
    if (row == null) return;
    if (!"PAID".equals(row.get("status"))) {
      JOptionPane.showMessageDialog(this, "该订单已退票，不能重复操作。");
      return;
    }
    if (!Ui.confirm(
        this,
        "订单号："
            + row.get("id")
            + "\n影片："
            + row.get("movieTitle")
            + "\n退款金额：¥ "
            + Ui.money(row.get("totalAmount"))
            + "\n\n确认整单退票并释放全部座位？")) return;
    change(
        "正在提交退票事务…",
        () -> service.refund(((Number) row.get("id")).longValue()),
        () -> {
          JOptionPane.showMessageDialog(this, "退票成功，座位已释放。");
          refreshOrders();
        });
  }

  private final SalesChart salesChart = new SalesChart();

  private JPanel statsPage() {
    JPanel p = Ui.panel(new BorderLayout(0, 14));
    JPanel body = Ui.panel(new BorderLayout(0, 18));
    JPanel upper = Ui.panel(new BorderLayout(0, 16));
    JPanel controls = Ui.panel(new BorderLayout());
    controls.add(Ui.heading("票房统计"), BorderLayout.WEST);
    controls.add(
        toolbar(
            new JLabel("场次日期"),
            statsFrom,
            new JLabel("至"),
            statsTo,
            Ui.primary("查询统计", this::refreshStats)),
        BorderLayout.EAST);
    upper.add(controls, BorderLayout.NORTH);
    JPanel metrics = Ui.panel(new GridLayout(1, 3, 16, 0));
    metrics.add(metric("净票房", revenue));
    metrics.add(metric("有效售出票数", tickets));
    metrics.add(metric("上座率", occupancy));
    upper.add(metrics, BorderLayout.CENTER);
    body.add(upper, BorderLayout.NORTH);
    JPanel table = Ui.card(new BorderLayout(0, 12));
    table.add(Ui.bold("影片票房排行", 17, Ui.INK), BorderLayout.NORTH);
    table.add(statsGrid.scroll(), BorderLayout.CENTER);
    upper.add(salesChart, BorderLayout.SOUTH);
    body.add(table, BorderLayout.CENTER);
    p.add(body, BorderLayout.CENTER);
    return p;
  }

  private JPanel metric(String title, JLabel value) {
    JPanel p = Ui.card(new BorderLayout(0, 9));
    JLabel heading = Ui.label(title, 14, Ui.MUTED);
    Color accent = value == revenue ? Ui.ACCENT : value == tickets ? new Color(0x4165C5) : Ui.GREEN;
    heading.setIcon(
        CinemaArt.icon(
            value == revenue ? "money" : value == tickets ? "ticket" : "percent", 21, accent));
    heading.setIconTextGap(8);
    value.setForeground(accent);
    p.add(heading, BorderLayout.NORTH);
    p.add(value, BorderLayout.CENTER);
    return p;
  }

  private record Report(List<Map<String, Object>> totals, List<Map<String, Object>> daily) {}

  private void refreshStats() {
    try {
      LocalDate[] d = dates(statsFrom, statsTo);
      run(
          "正在汇总经营数据…",
          () -> new Report(service.table("stats", d[0], d[1]), service.table("daily", d[0], d[1])),
          report -> {
            var rows = report.totals();
            statsGrid.set(rows);
            salesChart.update(rows, report.daily(), d[0], d[1]);
            BigDecimal amount = BigDecimal.ZERO;
            long count = 0, capacity = 0;
            for (Map<String, Object> r : rows) {
              amount = amount.add(new BigDecimal(r.get("netRevenue").toString()));
              count += ((Number) r.get("netTickets")).longValue();
              capacity += ((Number) r.get("capacity")).longValue();
            }
            revenue.setText("¥ " + Ui.money(amount));
            tickets.setText(Long.toString(count));
            occupancy.setText(
                String.format(
                    Locale.ROOT, "%.2f %%", capacity == 0 ? 0 : 100.0 * count / capacity));
          });
    } catch (Exception ex) {
      Ui.error(this, new IllegalArgumentException("请输入有效的日期，格式为 yyyy-MM-dd，结束日期不能早于开始日期。"));
    }
  }

  private final JTextField userSearch = Ui.field("", 18);
  private final Ui.Grid userGrid =
      new Ui.Grid(
          new String[] {"用户编号", "用户名", "姓名", "账号状态"}, "id", "username", "displayName", "active");

  private JPanel userPage() {
    JPanel p = page("用户管理", "按用户名或姓名查找用户。停用后，用户无法登录或继续操作，已有订单保留。");
    userSearch.addActionListener(e -> refreshUsers());
    userSearch.putClientProperty("JTextField.placeholderText", "用户名或姓名");
    userSearch.putClientProperty("JTextField.showClearButton", true);
    JPanel body = Ui.card(new BorderLayout(0, 16));
    body.add(
        toolbar(
            userSearch,
            Ui.primary("查询", this::refreshUsers),
            Ui.button("启用账号", () -> setUserActive(true)),
            Ui.button("停用账号", () -> setUserActive(false))),
        BorderLayout.NORTH);
    body.add(userGrid.scroll(), BorderLayout.CENTER);
    p.add(body, BorderLayout.CENTER);
    return p;
  }

  private void refreshUsers() {
    String keyword = userSearch.getText().trim();
    run(
        "正在查询用户…",
        () -> service.table("users", keyword),
        rows -> {
          userGrid.set(rows);
          status.setText("共 " + rows.size() + " 名用户");
        });
  }

  private void setUserActive(boolean active) {
    if (busy) return;
    var row = require(userGrid, "用户记录");
    if (row == null) return;
    String action = active ? "启用" : "停用";
    if (Ui.bool(row.get("active")) == active) {
      JOptionPane.showMessageDialog(this, "该账号已" + action + "。");
      return;
    }
    if (!Ui.confirm(this, "确认" + action + "用户「" + row.get("username") + "」的账号？")) return;
    change("正在" + action + "账号…", () -> service.setUserActive(id(row), active), this::refreshUsers);
  }

  private JPanel adminPage() {
    JPanel p = page("影院管理", "维护影片、影厅及座位，安排场次，已产生订单的场次受到保护。");
    JTabbedPane tabs = new JTabbedPane();
    tabs.setBackground(Ui.BG);
    tabs.setFont(Ui.font(14, true));
    tabs.addTab(
        "影片管理",
        catalog(
            movieGrid,
            Ui.primary("新增影片", () -> movieForm(null)),
            Ui.button(
                "编辑影片",
                () -> {
                  Map<String, Object> r = require(movieGrid, "影片");
                  if (r != null) movieForm(r);
                }),
            Ui.button(
                "删除影片",
                () -> delete(movieGrid, "影片", r -> service.deleteMovie(Ui.number(r.get("id")))))));
    tabs.addTab(
        "影厅与座位",
        catalog(
            hallGrid,
            Ui.primary("新增影厅", () -> hallForm(null)),
            Ui.button(
                "编辑影厅",
                () -> {
                  Map<String, Object> r = require(hallGrid, "影厅");
                  if (r != null) hallForm(r);
                }),
            Ui.button("座位管理", this::seatManager),
            Ui.button(
                "删除影厅",
                () -> delete(hallGrid, "影厅", r -> service.deleteHall(Ui.number(r.get("id")))))));
    tabs.addTab(
        "场次排片",
        catalog(
            adminShowGrid,
            Ui.primary("新增场次", () -> showForm(null)),
            Ui.button(
                "编辑场次",
                () -> {
                  Map<String, Object> r = require(adminShowGrid, "场次");
                  if (r != null) showForm(r);
                }),
            Ui.button(
                "删除场次",
                () ->
                    delete(adminShowGrid, "场次", r -> service.deleteShow(Ui.number(r.get("id")))))));
    p.add(tabs, BorderLayout.CENTER);
    return p;
  }

  private JPanel catalog(Ui.Grid grid, JButton... buttons) {
    JPanel p = Ui.card(new BorderLayout(0, 16));
    JPanel bar = toolbar();
    buttons[0].setIcon(CinemaArt.icon("add", 15, Color.WHITE));
    for (JButton b : buttons) bar.add(b);
    bar.add(Ui.button("刷新", this::refreshAdmin));
    p.add(bar, BorderLayout.NORTH);
    p.add(grid.scroll(), BorderLayout.CENTER);
    return p;
  }

  private void refreshAdmin() {
    run(
        "正在读取基础资料…",
        () -> List.of(service.table("movies"), service.table("halls"), service.table("shows")),
        data -> {
          movieGrid.set(data.get(0));
          hallGrid.set(data.get(1));
          adminShowGrid.set(data.get(2));
        });
  }

  @FunctionalInterface
  private interface RowAction {
    void apply(Map<String, Object> row) throws Exception;
  }

  private void delete(Ui.Grid grid, String kind, RowAction action) {
    Map<String, Object> row = require(grid, kind);
    if (row != null
        && Ui.confirm(this, "确定删除所选" + kind + "（编号 " + row.get("id") + "）？\n存在关联业务记录时，系统将拒绝删除。"))
      change("正在删除…", () -> action.apply(row), this::refreshAdmin);
  }

  private Integer id(Map<String, Object> r) {
    return r == null ? null : Ui.number(r.get("id"));
  }

  private void movieForm(Map<String, Object> row) {
    JTextField title = Ui.field(row == null ? "" : Ui.str(row, "title"), 24);
    JSpinner duration =
        new JSpinner(
            new SpinnerNumberModel(
                row == null ? 120 : Ui.number(row.get("durationMinutes")), 1, 600, 1));
    JPanel fields = Ui.form("影片名称", title, "片长（分钟）", duration);
    while (JOptionPane.showConfirmDialog(
            this,
            fields,
            row == null ? "新增影片" : "编辑影片",
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE)
        == JOptionPane.OK_OPTION) {
      String name = title.getText().trim();
      if (name.isEmpty()) {
        JOptionPane.showMessageDialog(this, "影片名称不能为空。");
        continue;
      }
      change(
          "正在保存影片…",
          () -> service.saveMovie(id(row), name, ((Number) duration.getValue()).intValue()),
          this::refreshAdmin);
      return;
    }
  }

  private void hallForm(Map<String, Object> row) {
    JTextField name = Ui.field(row == null ? "" : Ui.str(row, "name"), 24);
    JSpinner
        rows =
            new JSpinner(
                new SpinnerNumberModel(row == null ? 6 : Ui.number(row.get("rowCount")), 1, 20, 1)),
        cols =
            new JSpinner(
                new SpinnerNumberModel(row == null ? 8 : Ui.number(row.get("colCount")), 1, 30, 1));
    JPanel fields =
        Ui.form(
            "影厅名称",
            name,
            "排数",
            rows,
            "每排座位数",
            cols,
            "说明",
            Ui.label("已有场次的影厅不能变更座位布局", 12, Ui.MUTED));
    while (JOptionPane.showConfirmDialog(
            this,
            fields,
            row == null ? "新增影厅" : "编辑影厅",
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE)
        == JOptionPane.OK_OPTION) {
      String value = name.getText().trim();
      if (value.isEmpty()) {
        JOptionPane.showMessageDialog(this, "影厅名称不能为空。");
        continue;
      }
      change(
          "正在保存影厅与座位…",
          () ->
              service.saveHall(
                  id(row),
                  value,
                  ((Number) rows.getValue()).intValue(),
                  ((Number) cols.getValue()).intValue()),
          this::refreshAdmin);
      return;
    }
  }

  private record Choice(int id, String label) {
    public String toString() {
      return label;
    }
  }

  private void showForm(Map<String, Object> row) {
    if (movieGrid.rows.isEmpty() || hallGrid.rows.isEmpty()) {
      JOptionPane.showMessageDialog(this, "请先创建影片和影厅。");
      return;
    }
    JComboBox<Choice> movie = new JComboBox<>(), hall = new JComboBox<>();
    for (Map<String, Object> r : movieGrid.rows)
      movie.addItem(new Choice(Ui.number(r.get("id")), Ui.str(r, "title")));
    for (Map<String, Object> r : hallGrid.rows)
      hall.addItem(new Choice(Ui.number(r.get("id")), Ui.str(r, "name")));
    if (row != null) {
      select(movie, Ui.number(row.get("movieId")));
      select(hall, Ui.number(row.get("hallId")));
    }
    JTextField
        time =
            Ui.field(
                row == null
                    ? Ui.TIME.format(LocalDateTime.now().plusDays(1).withHour(14).withMinute(0))
                    : Ui.TIME.format(Ui.time(row.get("startTime"))),
                24),
        price = Ui.field(row == null ? "39.00" : Ui.money(row.get("price")), 12);
    JSpinner cleanup =
        new JSpinner(
            new SpinnerNumberModel(
                row == null ? 15 : Ui.number(row.get("cleanupMinutes")), 0, 120, 5));
    JPanel fields =
        Ui.form(
            "影片",
            movie,
            "影厅",
            hall,
            "开场时间",
            time,
            "时间格式",
            Ui.label("yyyy-MM-dd HH:mm", 12, Ui.MUTED),
            "票价（元）",
            price,
            "清场间隔（分钟）",
            cleanup);
    while (JOptionPane.showConfirmDialog(
            this,
            fields,
            row == null ? "新增场次" : "编辑场次",
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE)
        == JOptionPane.OK_OPTION) {
      try {
        LocalDateTime start = LocalDateTime.parse(time.getText().trim(), Ui.TIME);
        BigDecimal amount = new BigDecimal(price.getText().trim());
        if (amount.signum() <= 0 || amount.scale() > 2)
          throw new IllegalArgumentException("票价必须大于 0，且最多两位小数。");
        if (!start.isAfter(LocalDateTime.now()))
          throw new IllegalArgumentException("开场时间必须晚于当前时间。");
        Choice m = (Choice) movie.getSelectedItem(), h = (Choice) hall.getSelectedItem();
        change(
            "正在检查排片冲突并保存…",
            () ->
                service.saveShow(
                    id(row),
                    m.id(),
                    h.id(),
                    start,
                    amount,
                    ((Number) cleanup.getValue()).intValue()),
            this::refreshAdmin);
        return;
      } catch (Exception ex) {
        Ui.error(this, ex);
      }
    }
  }

  private void select(JComboBox<Choice> box, int id) {
    for (int i = 0; i < box.getItemCount(); i++)
      if (box.getItemAt(i).id() == id) {
        box.setSelectedIndex(i);
        return;
      }
  }

  private void seatManager() {
    Map<String, Object> hall = require(hallGrid, "影厅");
    if (hall == null) return;
    int hallId = Ui.number(hall.get("id"));
    run(
        "正在读取影厅座位…",
        () -> service.table("seats", hallId),
        rows -> {
          JDialog dialog = new JDialog(this, Ui.str(hall, "name") + " · 座位管理", true);
          Ui.Grid grid = new Ui.Grid(new String[] {"排号", "列号", "座位状态"}, "rowNo", "colNo", "active");
          grid.set(rows);
          JPanel p = Ui.card(new BorderLayout(0, 14));
          JButton enable = Ui.button("启用所选座位", () -> setSeat(dialog, grid, true, hallId)),
              disable = Ui.button("停用所选座位", () -> setSeat(dialog, grid, false, hallId));
          p.add(toolbar(enable, disable), BorderLayout.NORTH);
          p.add(grid.scroll(), BorderLayout.CENTER);
          p.add(Ui.label("已有场次时，系统限制座位变更以保护售票与统计。", 12, Ui.MUTED), BorderLayout.SOUTH);
          dialog.setContentPane(p);
          dialog.setSize(620, 560);
          dialog.setLocationRelativeTo(this);
          dialog.setVisible(true);
        });
  }

  private void setSeat(JDialog dialog, Ui.Grid grid, boolean active, int hallId) {
    Map<String, Object> seat = grid.selected();
    if (seat == null) {
      JOptionPane.showMessageDialog(dialog, "请先选择一个座位。");
      return;
    }
    Ui.worker(
        dialog,
        () -> {
          service.setSeatActive(Ui.number(seat.get("id")), active);
          return service.table("seats", hallId);
        },
        grid::set);
  }

  private JPanel logPage() {
    JPanel p = page("订单日志", "查看订单创建及退票的状态变更记录，便于追踪业务操作。");
    JPanel body = Ui.card(new BorderLayout(0, 16));
    body.add(toolbar(Ui.primary("刷新日志", this::refreshLogs)), BorderLayout.NORTH);
    body.add(logGrid.scroll(), BorderLayout.CENTER);
    p.add(body, BorderLayout.CENTER);
    return p;
  }

  private void refreshLogs() {
    run("正在读取状态日志…", () -> service.table("logs"), logGrid::set);
  }
}
