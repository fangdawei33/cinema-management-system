package cn.edu.cinema.ui;

import static cn.edu.cinema.ui.CustomerView.*;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

final class BookingView extends JPanel {
  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("M月d日  EEEE", Locale.CHINA);
  private final CardLayout pages = new CardLayout();
  private final JPanel home = Ui.panel(new BorderLayout(0, 18));
  private final JPanel films = Ui.panel(new GridLayout(1, 3, 18, 0));
  private final JPanel details = Ui.panel(new BorderLayout(0, 14));
  private final JPanel sessions = Ui.panel(new BorderLayout(0, 12));
  private final JPanel rows = Ui.panel(new GridLayout(0, 1, 0, 10));
  private final JLabel heading = Ui.bold("", 22, INK);
  private final JLabel counter = Ui.label("", 14, MUTED);
  private final FilmBanner banner;
  private final Consumer<Map<String, Object>> choose;
  private final Runnable refresh;
  private final Map<String, List<Map<String, Object>>> schedule = new LinkedHashMap<>();

  private enum Phase {
    NOW("正在热映"),
    SOON("即将上映"),
    PAST("往期放映");
    final String label;

    Phase(String label) {
      this.label = label;
    }
  }

  private final Map<Phase, JButton> filters = new EnumMap<>(Phase.class);
  private final Map<Phase, List<Map<String, Object>>> catalog = new EnumMap<>(Phase.class);
  private Phase phase = Phase.NOW;
  private final List<String> titles = new ArrayList<>();
  private final JButton previous = button("‹", false, () -> change(-3)),
      next = button("›", false, () -> change(3));
  private JPanel detailProgress;
  private final List<JLabel> steps = new ArrayList<>();

  void showStep(int step) {
    for (int i = 0; i < steps.size(); i++)
      steps.get(i).setForeground(i + 1 == step ? ACCENT : MUTED);
  }

  private final JButton back = button("‹   返回片单", false, this::home);
  private int first;
  private Movie selected;
  private Map<String, Object> screening;
  private final JPanel seatTicket =
      new JPanel() {
        protected void paintComponent(Graphics g) {
          if (screening == null) return;
          Graphics2D a = CinemaArt.pen(g);
          int w = getWidth(), h = getHeight();
          int ph = Math.max(68, Math.min(214, h - 116)), pw = ph * 2 / 3;
          selected.poster(a, 0, 0, pw, ph, 20);
          a.setColor(INK);
          a.setFont(Ui.font(21, true));
          a.drawString(Movie.clip(a, selected.title(), w - pw - 17), pw + 16, ph / 2 - 15);
          a.setFont(Ui.font(14, false));
          a.setColor(MUTED);
          a.drawString(selected.genre(), pw + 16, ph / 2 + 10);
          a.drawString(Movie.duration(screening), pw + 16, ph / 2 + 34);
          int y = ph + 32;
          LocalDateTime start = Ui.time(screening.get("startTime"));
          line(a, "影厅", Ui.str(screening, "hallName"), y);
          line(
              a,
              "场次",
              start.format(DateTimeFormatter.ofPattern("M月d日   HH:mm"))
                  + " – "
                  + CLOCK.format(Ui.time(screening.get("endTime"))),
              y + 34);
          line(a, "单价", "¥ " + Ui.money(screening.get("price")) + " / 张", y + 68);
          a.dispose();
        }

        private void line(Graphics2D a, String key, String value, int y) {
          a.setFont(Ui.font(14, false));
          a.setColor(MUTED);
          a.drawString(key, 0, y);
          a.setColor(INK);
          a.setFont(Ui.font(15, true));
          a.drawString(Movie.clip(a, value, getWidth() - 60), 60, y);
        }
      };

  BookingView(
      FilmBanner banner,
      JTextField search,
      Runnable refresh,
      Consumer<Map<String, Object>> choose) {
    super();
    setOpaque(false);
    setLayout(pages);
    this.banner = banner;
    this.choose = choose;
    this.refresh = refresh;
    home.add(banner, BorderLayout.NORTH);
    JPanel shelf = Ui.panel(new BorderLayout(0, 14));
    JPanel toolbar = Ui.panel(new BorderLayout());
    JPanel start = Ui.panel(new FlowLayout(FlowLayout.LEFT, 12, 6));
    for (Phase p : Phase.values()) {
      JButton tab =
          new JButton(p.label) {
            protected void paintComponent(Graphics g) {
              super.paintComponent(g);
              if (isSelected()) {
                Graphics2D a = CinemaArt.pen(g);
                a.setColor(ACCENT);
                a.fillRoundRect(33, getHeight() - 3, getWidth() - 66, 3, 3, 3);
                a.dispose();
              }
            }
          };
      tab.setContentAreaFilled(false);
      tab.setBorder(null);
      tab.setOpaque(false);
      tab.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
      tab.setPreferredSize(new Dimension(104, 44));
      tab.addActionListener(e -> filter(p));
      filters.put(p, tab);
      start.add(tab);
    }
    start.add(counter);
    toolbar.add(start, BorderLayout.WEST);
    JPanel tools = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 8, 1));
    field(search);
    search.setColumns(12);
    search.putClientProperty("JTextField.leadingIcon", CinemaArt.icon("search", 16, MUTED));
    tools.add(search);
    JButton reload = button("", false, refresh);
    reload.setIcon(CinemaArt.icon("reload", 17, INK));
    reload.setToolTipText("搜索 / 刷新");
    reload.setPreferredSize(new Dimension(40, 40));
    tools.add(reload);
    for (JButton b : new JButton[] {previous, next}) {
      b.setFont(Ui.font(22, true));
      b.setPreferredSize(new Dimension(42, 40));
      b.setMargin(new Insets(0, 0, 3, 0));
      tools.add(b);
    }
    toolbar.add(tools, BorderLayout.EAST);
    shelf.add(toolbar, BorderLayout.NORTH);
    shelf.add(films);
    home.add(shelf);
    add(home, "home");
    JPanel hero =
        new JPanel() {
          public Dimension getPreferredSize() {
            return new Dimension(1, Math.min(335, (int) (details.getHeight() * .42)));
          }

          protected void paintComponent(Graphics g) {
            if (selected == null) return;
            Graphics2D a = CinemaArt.pen(g);
            int w = getWidth(), h = getHeight();
            a.clip(new RoundRectangle2D.Double(0, 0, w, h, 34, 34));
            selected.panorama(a, w, h, .42);
            int ph = h - 40, pw = ph * 2 / 3;
            selected.poster(a, 24, 20, pw, ph, 18);
            int x = pw + 50, y = h / 2;
            a.setColor(selected.ink());
            a.setFont(Movie.tracking(12, .16f));
            a.drawString(
                selected.english().isEmpty() ? "LUMA CINEMA" : selected.english(), x, y - 76);
            a.setFont(Ui.font(34, true));
            a.setColor(INK);
            a.drawString(Movie.clip(a, selected.title(), w / 2 - x), x, y - 29);
            a.setFont(Ui.font(15, true));
            a.setColor(selected.ink());
            a.drawString(
                selected.genre()
                    + "     /     "
                    + Movie.duration(schedule.get(selected.title()).get(0)),
                x,
                y + 2);
            a.setColor(INK);
            a.setFont(Ui.font(15, false));
            String line = "";
            int base = y + 35;
            for (char ch : selected.plot().toCharArray()) {
              if (a.getFontMetrics().stringWidth(line + ch) > w * .50 - x
                  && "，。！？、".indexOf(ch) < 0) {
                a.drawString(line, x, base);
                line = "";
                base += 25;
              }
              line += ch;
            }
            a.drawString(line, x, base);
            a.dispose();
          }
        };
    JPanel intro = Ui.panel(new BorderLayout(0, 12));
    intro.add(path(back, "影片详情", 1), BorderLayout.NORTH);
    intro.add(hero);
    details.add(intro, BorderLayout.NORTH);
    sessions.add(heading, BorderLayout.NORTH);
    JPanel list = Ui.panel(new BorderLayout());
    list.add(rows, BorderLayout.NORTH);
    JScrollPane pane = scroll(list);
    pane.getViewport().setBackground(BG);
    sessions.add(pane);
    details.add(sessions);
    add(details, "details");
  }

  private JPanel path(JButton back, String name, int step) {
    JPanel bar = Ui.panel(new BorderLayout(18, 0));
    JPanel start = Ui.panel(new FlowLayout(FlowLayout.LEFT, 12, 0));
    start.add(back);
    start.add(Ui.bold(name, 21, INK));
    bar.add(start, BorderLayout.WEST);
    JPanel progress = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 15, 9));
    String[] steps = {"影片与场次", "选择座位", "确认订单", "电子票"};
    for (int i = 0; i < steps.length; i++) {
      if (i > 0) progress.add(Ui.label("——", 12, new Color(0x586888)));
      JLabel item = Ui.bold("0" + (i + 1) + "   " + steps[i], 13, i + 1 == step ? ACCENT : MUTED);
      progress.add(item);
      if (step == 2) this.steps.add(item);
    }
    if (step == 1) detailProgress = progress;
    bar.add(progress, BorderLayout.EAST);
    return bar;
  }

  void showMovies(List<Map<String, Object>> shows) {
    catalog.clear();
    for (var row : shows)
      catalog.computeIfAbsent(Phase.valueOf(Ui.str(row, "phase")), k -> new ArrayList<>()).add(row);
    filter(
        catalog.containsKey(phase) ? phase : catalog.keySet().stream().findFirst().orElse(phase));
    home();
  }

  private void filter(Phase selectedPhase) {
    phase = selectedPhase;
    filters.forEach((key, tab) -> {
      boolean on = key == phase;
      tab.setSelected(on);
      tab.setForeground(on ? ACCENT : MUTED);
      tab.setFont(Ui.font(on ? 21 : 17, on));
      tab.setToolTipText(
          key.label
              + " · "
              + catalog.getOrDefault(key, List.of()).stream()
                  .map(r -> r.get("movieId"))
                  .distinct()
                  .count()
              + " 部");
    });
    schedule.clear();
    for (var row : catalog.getOrDefault(phase, List.of()))
      schedule.computeIfAbsent(Ui.str(row, "movieTitle"), k -> new ArrayList<>()).add(row);
    titles.clear();
    titles.addAll(schedule.keySet());
    banner.updateFilms(schedule.keySet(), phase.label);
    first = 0;
    change(0);
  }

  private void home() {
    pages.show(this, "home");
  }

  private void change(int delta) {
    first = Math.max(0, Math.min(first + delta, Math.max(0, titles.size() - 1)));
    previous.setVisible(titles.size() > 3);
    next.setVisible(titles.size() > 3);
    previous.setEnabled(first > 0);
    next.setEnabled(first + 3 < titles.size());
    films.removeAll();
    int end = Math.min(first + 3, titles.size());
    counter.setText(
        titles.isEmpty()
            ? "共 0 部"
            : (titles.size() > 3 ? (first + 1) + " – " + end + "  /  " : "共 ")
                + titles.size()
                + " 部");

    if (titles.isEmpty()) {
      JLabel empty = Ui.label("暂无匹配影片，请切换分类或更换片名", 16, MUTED);
      empty.setHorizontalAlignment(SwingConstants.CENTER);
      films.add(empty);
    } else {
      for (int i = first; i < end; i++) films.add(movieButton(Movie.of(titles.get(i))));
      for (int i = end; i < first + 3; i++) films.add(Ui.panel(null));
    }
    films.revalidate();
    films.repaint();
  }

  private JButton movieButton(Movie m) {
    var shows = schedule.get(m.title());
    var available = shows.stream().filter(s -> Ui.number(s.get("availableSeats")) > 0).toList();
    BigDecimal price =
        (available.isEmpty() ? shows : available)
            .stream()
                .map(s -> new BigDecimal(s.get("price").toString()))
                .min(BigDecimal::compareTo)
                .orElseThrow();
    boolean past = phase == Phase.PAST;
    boolean ended =
        !Ui.time(shows.get(shows.size() - 1).get("startTime")).isAfter(LocalDateTime.now());
    String when =
        past
            ? "末场  " + dayTime(shows.get(0))
            : ended
                ? "已停止售票"
                : available.isEmpty()
                    ? "已售罄"
                    : phase == Phase.SOON
                        ? "首映  " + dayTime(shows.get(0))
                        : ("下场  " + dayTime(available.get(0)));
    JButton tile =
        new JButton() {
          protected void paintComponent(Graphics g) {
            Graphics2D a = CinemaArt.pen(g);
            boolean hot = getModel().isRollover() || isFocusOwner();
            int w = getWidth(), h = getHeight(), pad = w < 375 ? 12 : 18;
            int height = Math.min(h - 12, Math.min(318, (w - 174) * 3 / 2)), y = (h - height) / 2;
            a.translate(0, y - (hot ? 3 : 0));
            a.setColor(new Color(51, 44, 26, 14));
            a.fillRoundRect(2, 4, w - 4, height, 28, 28);
            a.setPaint(new GradientPaint(0, 0, new Color(0x242e46), 0, height, CARD));
            a.fillRoundRect(1, 0, w - 2, height, 28, 28);
            a.setColor(hot ? m.ink() : LINE);
            a.drawRoundRect(1, 0, w - 2, height, 28, 28);
            int ph = Math.min(height - 2 * pad, (int) (w * .62)), pw = ph * 2 / 3, x = pw + pad * 2;
            m.poster(a, pad, (height - ph) / 2, pw, ph, 16);
            int cy = height / 2;
            a.setColor(INK);
            a.setFont(Ui.font(w < 365 ? 20 : 24, true));
            a.drawString(Movie.clip(a, m.title(), w - x - 12), x, cy - 53);
            a.setFont(Ui.font(w < 365 ? 12 : 14, false));
            a.setColor(MUTED);
            a.drawString(m.genre() + "  ·  " + Movie.duration(shows.get(0)), x, cy - 23);
            a.setFont(Ui.font(14, false));
            a.setColor(INK);
            a.drawString(when, x, cy + 7);
            a.setColor(hot ? m.ink() : m.tint());
            a.fillRoundRect(x, cy + 30, w - x - pad, 40, 40, 40);
            a.setColor(hot ? BG : m.ink());
            a.setFont(Ui.font(14, true));
            String label =
                past
                    ? "放映记录"
                    : available.isEmpty() || ended
                        ? "查看场次"
                        : (phase == Phase.SOON ? "预售 ¥ " : "¥ ")
                            + price.stripTrailingZeros().toPlainString()
                            + " 起";
            a.drawString(label, x + 14, cy + 55);
            int end = w - pad - 16;
            a.setStroke(new BasicStroke(1.7f));
            a.drawLine(end - 17, cy + 50, end, cy + 50);
            a.drawPolyline(
                new int[] {end - 6, end, end - 6}, new int[] {cy + 44, cy + 50, cy + 56}, 3);
            a.dispose();
          }
        };
    tile.setBorder(null);
    tile.setContentAreaFilled(false);
    tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    tile.getAccessibleContext().setAccessibleName("查看" + m.title() + "的场次");
    tile.setToolTipText(m.title());
    tile.addActionListener(e -> openFilm(m.title()));
    return tile;
  }

  static String dayTime(Map<String, Object> row) {
    LocalDateTime t = Ui.time(row.get("startTime"));
    return (t.toLocalDate().equals(LocalDate.now())
            ? "今天"
            : t.format(DateTimeFormatter.ofPattern("MM/dd")))
        + " "
        + CLOCK.format(t);
  }

  void openFilm(String name) {
    if (!schedule.containsKey(name)) return;
    selected = Movie.of(name);
    detailProgress.setVisible(phase != Phase.PAST);

    Map<LocalDate, List<Map<String, Object>>> days = new LinkedHashMap<>();
    for (var show : schedule.get(name)) {
      var time = Ui.time(show.get("startTime"));
      if (phase == Phase.PAST || time.isAfter(LocalDateTime.now()))
        days.computeIfAbsent(time.toLocalDate(), d -> new ArrayList<>()).add(show);
    }
    JPanel title = Ui.panel(new BorderLayout(16, 0));
    sessions.remove(((BorderLayout) sessions.getLayout()).getLayoutComponent(BorderLayout.NORTH));
    title.add(heading, BorderLayout.WEST);
    JComboBox<String> dates = new JComboBox<>();
    for (LocalDate d : days.keySet())
      dates.addItem((d.equals(LocalDate.now()) ? "今天   " : "") + DATE.format(d));
    dates.setBackground(CARD);
    dates.setForeground(INK);
    dates.putClientProperty(
        "FlatLaf.style",
        "borderColor: #36435d; buttonArrowColor: #b1bdd4; buttonBackground: #1b2336;"
            + " popupBackground: #1b2336");
    dates.setPreferredSize(new Dimension(205, 38));
    dates.setVisible(phase != Phase.PAST && !days.isEmpty());
    title.add(dates, BorderLayout.EAST);
    sessions.add(title, BorderLayout.NORTH);
    var groups = new ArrayList<>(days.values());
    dates.addActionListener(e -> listShows(groups.get(dates.getSelectedIndex())));
    listShows(groups.isEmpty() ? List.of() : groups.get(0));
    pages.show(this, "details");
    revalidate();
    repaint();
  }

  private void listShows(List<Map<String, Object>> showList) {
    rows.removeAll();
    heading.setText("选择场次   ·   " + showList.size() + " 场");
    if (phase == Phase.PAST) {
      heading.setText("末场放映记录");
      for (var row : showList) {
        JPanel history = card(new BorderLayout(24, 0));
        history.add(
            Ui.bold(
                Ui.TIME.format(Ui.time(row.get("startTime")))
                    + "  –  "
                    + CLOCK.format(Ui.time(row.get("endTime"))),
                18,
                INK),
            BorderLayout.WEST);
        history.add(Ui.label(Ui.str(row, "hallName"), 16, MUTED));
        history.add(Ui.label("放映结束  ·  已停售", 15, MUTED), BorderLayout.EAST);
        rows.add(history);
      }
      rows.revalidate();
      rows.repaint();
      return;
    }
    if (showList.isEmpty()) rows.add(button("本片暂无可售场次，刷新片单", false, refresh));
    for (var row : showList) {
      int seats = Ui.number(row.get("availableSeats"));
      JPanel line = card(new BorderLayout(15, 0));
      line.setBorder(new EmptyBorder(16, 26, 16, 22));
      JPanel data = Ui.panel(new GridLayout(1, 4, 14, 0));
      JPanel times = Ui.panel(new FlowLayout(FlowLayout.LEFT, 8, 5));
      times.add(Ui.bold(CLOCK.format(Ui.time(row.get("startTime"))), 23, INK));
      times.add(Ui.label(CLOCK.format(Ui.time(row.get("endTime"))) + " 散场", 13, MUTED));
      data.add(times);
      JLabel hall = Ui.bold(Ui.str(row, "hallName"), 17, INK);
      hall.setToolTipText(hall.getText());
      data.add(hall);
      data.add(
          Ui.label(
              seats == 0 ? "已售罄" : "剩余 " + seats + " 座",
              15,
              seats == 0 ? MUTED : new Color(0x83d9bb)));
      data.add(Ui.bold("¥ " + Ui.money(row.get("price")), 20, ACCENT));
      line.add(data);
      JButton b =
          button(
              seats > 0 ? phase == Phase.SOON ? "预售选座" : "选座购票" : "已售罄",
              true,
              () -> choose.accept(row));
      b.setPreferredSize(new Dimension(138, 43));
      b.setEnabled(seats > 0);
      line.add(b, BorderLayout.EAST);
      rows.add(line);
    }
    rows.revalidate();
    rows.repaint();
    SwingUtilities.invokeLater(() -> rows.scrollRectToVisible(new Rectangle(0, 0, 1, 1)));
  }

  void seatLayout(
      JScrollPane seats,
      JLabel selection,
      JLabel names,
      JLabel amount,
      JButton sell,
      Runnable goBack,
      java.util.function.IntConsumer recommend) {
    JPanel page = Ui.panel(new BorderLayout(0, 16));
    page.add(path(button("‹   更换场次", false, goBack), "选择座位", 2), BorderLayout.NORTH);
    JPanel body = Ui.panel(new BorderLayout(18, 0));
    JPanel map = card(new BorderLayout(0, 6));
    map.add(screen(), BorderLayout.NORTH);
    seats.getViewport().setOpaque(false);
    seats.setOpaque(false);
    map.add(seats);
    JPanel legend = Ui.panel(new FlowLayout(FlowLayout.CENTER, 30, 4));
    String[] labels = {"可选", "已选", "已售", "停用"};
    for (int i = 0; i < 4; i++) {
      JLabel l = Ui.label(labels[i], 14, MUTED);
      l.setIcon(new Seat(i, 24, 21, ""));
      l.setIconTextGap(8);
      legend.add(l);
    }
    map.add(legend, BorderLayout.SOUTH);
    body.add(map);
    JPanel side = card(new BorderLayout(0, 12));
    side.setPreferredSize(new Dimension(346, 1));
    side.setBorder(new EmptyBorder(21, 22, 20, 22));
    side.add(Ui.bold("观影信息", 20, INK), BorderLayout.NORTH);
    seatTicket.setOpaque(false);
    JPanel center = Ui.panel(new BorderLayout(0, 8));
    center.add(seatTicket);
    JPanel suggest = Ui.panel(new GridLayout(1, 4, 6, 0));
    suggest.add(Ui.bold("推荐连座", 14, INK));
    for (int i = 2; i <= 4; i++) {
      int count = i;
      JButton choice = button(i + " 人", false, () -> recommend.accept(count));
      choice.setMargin(new Insets(7, 4, 7, 4));
      choice.setToolTipText("重新选择靠近中间的 " + count + " 个连续座位");
      suggest.add(choice);
    }
    center.add(suggest, BorderLayout.SOUTH);
    side.add(center);
    JPanel foot = Ui.panel(new BorderLayout(0, 12));
    foot.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, LINE), new EmptyBorder(13, 0, 0, 0)));
    JPanel picked = Ui.panel(new BorderLayout(0, 6));
    selection.setForeground(MUTED);
    names.setForeground(INK);
    names.setFont(Ui.font(15, true));
    picked.add(selection, BorderLayout.NORTH);
    picked.add(names);
    foot.add(picked, BorderLayout.NORTH);
    JPanel total = Ui.panel(new BorderLayout());
    total.add(Ui.bold("合计", 16, INK), BorderLayout.WEST);
    amount.setForeground(ACCENT);
    amount.setFont(Ui.font(27, true));
    total.add(amount, BorderLayout.EAST);
    foot.add(total);
    sell.setText("确认购票");
    style(sell, true);
    sell.setPreferredSize(new Dimension(1, 49));
    sell.setEnabled(false);
    foot.add(sell, BorderLayout.SOUTH);
    side.add(foot, BorderLayout.SOUTH);
    body.add(side, BorderLayout.EAST);
    page.add(body);
    add(page, "seats");
  }

  void seatPage(Map<String, Object> row) {
    screening = row;
    showStep(2);
    pages.show(this, "seats");
    validate();
    repaint();
  }

  void backToShows() {
    openFilm(selected.title());
  }
}
