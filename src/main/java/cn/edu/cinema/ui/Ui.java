package cn.edu.cinema.ui;

import java.awt.*;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

final class Ui {
  static final Color NAVY = new Color(0x131E35),
      BG = new Color(0xF2F4F8),
      ACCENT = new Color(0xDF4938),
      INK = new Color(0x18233A),
      MUTED = new Color(0x616F84),
      GREEN = new Color(0x087D68),
      LINE = new Color(0xE3E7EE);
  static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

  private static boolean installed;

  static void setup() {
    if (installed) return;
    installed = true;
    com.formdev.flatlaf.FlatLightLaf.setup();
    UIManager.put("defaultFont", new javax.swing.plaf.FontUIResource(font(14, false)));
    UIManager.put("Component.arc", 12);
    UIManager.put("Button.arc", 14);
    UIManager.put("TextComponent.arc", 12);
    UIManager.put("TextField.margin", new Insets(8, 10, 8, 10));
    UIManager.put("PasswordField.margin", new Insets(8, 10, 8, 10));
    UIManager.put("PasswordField.showRevealButton", true);
    UIManager.put("Component.focusWidth", 1);
    UIManager.put("Button.default.borderColor", ACCENT);
    UIManager.put("Button.default.focusedBorderColor", ACCENT);
    UIManager.put("Button.default.hoverBorderColor", ACCENT);
    UIManager.put("Button.default.focusColor", new Color(0xFFDAD2));
    UIManager.put("TabbedPane.selectedBackground", Color.WHITE);
    UIManager.put("Component.focusColor", ACCENT);
    UIManager.put("Component.focusedBorderColor", ACCENT);
    UIManager.put("Component.borderColor", new Color(0xD5DCE6));
    UIManager.put("TabbedPane.underlineColor", ACCENT);
    UIManager.put("TableHeader.background", new Color(0xF5F7FA));
    UIManager.put("TableHeader.foreground", MUTED);
    UIManager.put("TableHeader.height", 40);
    UIManager.put("TableHeader.separatorColor", new Color(0xF5F7FA));
    UIManager.put("TableHeader.bottomSeparatorColor", LINE);
    UIManager.put("ScrollBar.width", 10);
    UIManager.put("ScrollBar.thumbArc", 10);
    UIManager.put("OptionPane.okButtonText", "确定");
    UIManager.put("OptionPane.cancelButtonText", "取消");
    UIManager.put("Label.foreground", INK);
    UIManager.put("Panel.background", Color.WHITE);
  }

  static Font font(int size, boolean bold) {
    return new Font("Microsoft YaHei UI", bold ? Font.BOLD : Font.PLAIN, size);
  }

  static JLabel bold(String text, int size, Color color) {
    JLabel l = label(text, size, color);
    l.setFont(font(size, true));
    return l;
  }

  static JLabel label(String text, int size, Color color) {
    JLabel l = new JLabel(text);
    l.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, size));
    l.setForeground(color);
    return l;
  }

  static JLabel heading(String text) {
    JLabel l = label(text, 24, INK);
    l.setFont(l.getFont().deriveFont(Font.BOLD));
    return l;
  }

  static JPanel panel(LayoutManager layout) {
    JPanel p = new JPanel(layout);
    p.setOpaque(false);
    return p;
  }

  static JPanel card(LayoutManager layout) {
    JPanel p =
        new JPanel(layout) {
          protected void paintComponent(Graphics g) {
            Graphics2D a = CinemaArt.pen(g);
            a.setColor(Color.WHITE);
            a.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 22, 22);
            a.setColor(LINE);
            a.drawRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 22, 22);
            a.dispose();
          }
        };
    p.setOpaque(false);
    p.setBorder(new EmptyBorder(18, 18, 18, 18));
    return p;
  }

  static JButton button(String text, Runnable action) {
    JButton b = new JButton(text);
    b.setFont(font(14, false));
    b.setMargin(new Insets(8, 15, 8, 15));
    b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    b.setForeground(text.startsWith("删除") ? ACCENT : INK);
    b.setBackground(Color.WHITE);
    b.setIconTextGap(7);
    b.putClientProperty("FlatLaf.style", "arc: 14");
    b.addActionListener(e -> action.run());
    return b;
  }

  static JButton primary(String text, Runnable action) {
    JButton b = button(text, action);
    b.setBackground(ACCENT);
    b.setForeground(Color.WHITE);
    b.setFont(font(14, true));
    b.putClientProperty("JButton.buttonType", null);
    b.putClientProperty(
        "FlatLaf.style",
        "borderWidth: 0; focusWidth: 1; hoverBackground: #C93C2C; pressedBackground: #B93427;"
            + " disabledBackground: #E8EBF1; disabledText: #758197");
    return b;
  }

  static JTextField field(String value, int columns) {
    JTextField f = new JTextField(value, columns);
    f.setMargin(new Insets(8, 10, 8, 10));
    return f;
  }

  static void error(Component owner, Throwable e) {
    Throwable cause = e;
    while (cause.getCause() != null && !(cause instanceof java.sql.SQLException))
      cause = cause.getCause();
    String s =
        cause instanceof java.sql.SQLException sql
            ? cn.edu.cinema.service.Database.message(sql)
            : cause.getMessage();
    if (s == null || s.isBlank()) s = cause.getClass().getSimpleName();
    JTextArea a = new JTextArea(s, Math.min(9, 2 + s.length() / 55), 55);
    a.setLineWrap(true);
    a.setWrapStyleWord(true);
    a.setEditable(false);
    a.setOpaque(false);
    JOptionPane.showMessageDialog(owner, a, "操作未完成", JOptionPane.WARNING_MESSAGE);
  }

  static boolean confirm(Component owner, String text) {
    return JOptionPane.showConfirmDialog(
            owner, text, "请确认", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE)
        == JOptionPane.OK_OPTION;
  }

  static LocalDateTime time(Object value) {
    if (value instanceof LocalDateTime t) return t;
    if (value instanceof Timestamp t) return t.toLocalDateTime();
    return LocalDateTime.parse(value.toString().replace(' ', 'T'));
  }

  static boolean bool(Object v) {
    return Boolean.TRUE.equals(v) || (v instanceof Number n && n.intValue() != 0);
  }

  static int number(Object v) {
    return ((Number) v).intValue();
  }

  static String str(Map<String, Object> row, String key) {
    return Objects.toString(row.get(key), "");
  }

  static String money(Object v) {
    return v == null
        ? "0.00"
        : new BigDecimal(v.toString()).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
  }

  static String display(Object v) {
    if (v == null) return "—";
    if (v instanceof Timestamp || v instanceof LocalDateTime) return TIME.format(time(v));
    if (v instanceof Boolean b) return b ? "启用" : "停用";
    if (v instanceof BigDecimal) return money(v);
    return v.toString();
  }

  static final class Grid {
    final JTable table;
    final DefaultTableModel model;
    List<Map<String, Object>> rows = List.of();
    final String[] keys;

    Grid(String[] titles, String... keys) {
      this.keys = keys;
      model =
          new DefaultTableModel(titles, 0) {
            public boolean isCellEditable(int r, int c) {
              return false;
            }
          };
      table =
          new JTable(model) {
            protected void paintComponent(Graphics g) {
              super.paintComponent(g);
              if (getRowCount() != 0 || getHeight() < 110) return;
              Graphics2D a = CinemaArt.pen(g);
              int y = getHeight() / 2 - 22;
              CinemaArt.icon("orders", 32, new Color(0xABBBCC))
                  .paintIcon(this, a, getWidth() / 2 - 16, y - 16);
              String hint = keys[0].equals("movieTitle") && keys.length == 1 ? "暂无匹配的可售场次" : "暂无记录";
              a.setFont(font(14, false));
              a.setColor(MUTED);
              a.drawString(hint, (getWidth() - a.getFontMetrics().stringWidth(hint)) / 2, y + 44);
              a.dispose();
            }
          };
      table.setRowHeight(48);
      table.setForeground(INK);
      table.setBackground(Color.WHITE);
      table.setShowHorizontalLines(true);
      table.setDefaultRenderer(
          Object.class,
          new javax.swing.table.DefaultTableCellRenderer() {
            public Component getTableCellRendererComponent(
                JTable t, Object v, boolean sel, boolean focus, int row, int col) {
              super.getTableCellRendererComponent(t, v, sel, false, row, col);
              setHorizontalAlignment(SwingConstants.CENTER);
              setBorder(new EmptyBorder(0, 5, 0, 5));
              setToolTipText(getText());
              setFont(font(14, col == 0));
              setForeground(
                  switch (getText()) {
                    case "启用", "已售票" -> GREEN;
                    case "停用", "已退票" -> ACCENT;
                    default -> INK;
                  });
              setBackground(sel ? t.getSelectionBackground() : Color.WHITE);
              return this;
            }
          });
      for (int i = 0; i < keys.length; i++) {
        int width =
            switch (keys[i]) {
              case "createdAt", "startTime", "endTime", "changedAt" -> 162;
              case "seats", "movieTitle", "hallName" -> 112;
              case "id", "status", "active" -> 80;
              default -> 100;
            };
        table.getColumnModel().getColumn(i).setPreferredWidth(width);
      }
      table.setShowVerticalLines(false);
      table.setGridColor(LINE);
      table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
      table.setSelectionBackground(new Color(0xFFF0EC));
      table.setSelectionForeground(INK);
      table.setAutoCreateRowSorter(true);
      javax.swing.table.TableRowSorter<?> sorter =
          (javax.swing.table.TableRowSorter<?>) table.getRowSorter();
      for (int i = 0; i < keys.length; i++) {
        if (Set.of(
                "id",
                "orderId",
                "price",
                "totalAmount",
                "durationMinutes",
                "occupancy",
                "netRevenue",
                "capacity",
                "refundCount",
                "soldCount",
                "netTickets",
                "showCount",
                "totalSeats",
                "rowCount",
                "colCount",
                "availableSeats",
                "cleanupMinutes",
                "rowNo",
                "colNo")
            .contains(keys[i]))
          sorter.setComparator(
              i,
              Comparator.comparing(
                  (String text) -> text.equals("—") ? BigDecimal.ZERO : new BigDecimal(text)));
      }
      table.getTableHeader().setReorderingAllowed(false);
      table.getTableHeader().setFont(table.getFont().deriveFont(Font.BOLD));
      table.setFillsViewportHeight(true);
    }

    void set(List<Map<String, Object>> data) {
      rows = data;
      model.setRowCount(0);
      for (Map<String, Object> row : rows) {
        Object[] cells = new Object[keys.length];
        for (int i = 0; i < keys.length; i++) {
          Object v = row.get(keys[i]);
          cells[i] =
              switch (Objects.toString(v, "")) {
                case "PAID" -> "已售票";
                case "REFUNDED" -> "已退票";
                default -> display(v);
              };
        }
        model.addRow(cells);
      }
    }

    Map<String, Object> selected() {
      int r = table.getSelectedRow();
      return r < 0 ? null : rows.get(table.convertRowIndexToModel(r));
    }

    JScrollPane scroll() {
      JScrollPane s = new JScrollPane(table);
      s.setBorder(null);
      s.getViewport().setBackground(Color.WHITE);
      return s;
    }
  }

  static JPanel form(Object... fields) {
    JPanel p = panel(new GridBagLayout());
    GridBagConstraints c = new GridBagConstraints();
    c.insets = new Insets(7, 7, 7, 7);
    c.anchor = GridBagConstraints.WEST;
    c.fill = GridBagConstraints.HORIZONTAL;
    for (int i = 0; i < fields.length; i += 2) {
      c.gridy = i / 2;
      c.gridx = 0;
      c.weightx = 0;
      p.add(new JLabel(fields[i].toString()), c);
      c.gridx = 1;
      c.weightx = 1;
      p.add((Component) fields[i + 1], c);
    }
    return p;
  }

  static <T> void worker(RootPaneContainer owner, Callable<T> job, Consumer<T> done) {
    JComponent glass = (JComponent) owner.getGlassPane();
    glass.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    glass.addMouseListener(new java.awt.event.MouseAdapter() {});
    glass.setVisible(true);
    new SwingWorker<T, Void>() {
      protected T doInBackground() throws Exception {
        return job.call();
      }

      protected void done() {
        glass.setVisible(false);
        try {
          done.accept(get());
        } catch (Exception ex) {
          error((Component) owner, ex);
        }
      }
    }.execute();
  }
}
