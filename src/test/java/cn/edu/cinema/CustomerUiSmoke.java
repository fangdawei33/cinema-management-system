package cn.edu.cinema;

import cn.edu.cinema.service.Database;
import cn.edu.cinema.ui.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Exercises the actual register button and dialog, including automatic customer navigation. */
public final class CustomerUiSmoke {
  private static final String username = "ui_" + UUID.randomUUID().toString().substring(0, 8);

  private static Object field(Object object, String name) throws Exception {
    Field f = object.getClass().getDeclaredField(name);
    f.setAccessible(true);
    return f.get(object);
  }

  private static <T extends Window> T find(Class<T> type) throws Exception {
    Object[] found = {null};
    SwingUtilities.invokeAndWait(() -> {
      for (Window w : Window.getWindows()) if (type.isInstance(w) && w.isShowing()) found[0] = w;
    });
    return type.cast(found[0]);
  }

  private static <T extends Window> T awaitWindow(Class<T> type) throws Exception {
    long deadline = System.currentTimeMillis() + 30000;
    while (System.currentTimeMillis() < deadline) {
      T w = find(type);
      if (w != null) return w;
      Thread.sleep(100);
    }
    throw new AssertionError("Expected visible window " + type.getSimpleName());
  }

  private static void idle(MainFrame frame) throws Exception {
    long deadline = System.currentTimeMillis() + 30000;
    while (System.currentTimeMillis() < deadline) {
      boolean[] busy = {true};
      SwingUtilities.invokeAndWait(() -> {
        try {
          busy[0] = (boolean) field(frame, "busy");
        } catch (Exception e) {
          throw new RuntimeException(e);
        }
      });
      if (!busy[0]) {
        Thread.sleep(200);
        return;
      }
      Thread.sleep(100);
    }
    throw new AssertionError("Database loading did not finish");
  }

  private static void capture(Window window, String file) throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      try {
        BufferedImage image =
            new BufferedImage(window.getWidth(), window.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        window.paintAll(graphics);
        graphics.dispose();
        ImageIO.write(image, "png", Path.of("build/screenshots/" + file + ".png").toFile());
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    });
  }

  private static boolean containsLabel(Container panel, String text) {
    for (var child : panel.getComponents()) {
      if (child instanceof JLabel label && text.equals(label.getText())) return true;
      if (child instanceof Container sub && containsLabel(sub, text)) return true;
    }
    return false;
  }

  private static JButton button(Container root, String title) {
    for (Component child : root.getComponents()) {
      if (!child.isShowing()) continue;
      if (child instanceof JButton b && title.equals(b.getText()) && b.isEnabled()) return b;
      if (child instanceof Container parent) {
        JButton found = button(parent, title);
        if (found != null) return found;
      }
    }
    return null;
  }

  private static void click(Window root, String title) throws Exception {
    SwingUtilities.invokeAndWait(
        () -> Objects.requireNonNull(button(root, title), title).doClick());
  }

  private static void cleanup() throws Exception {
    try (Connection c = Database.open(Path.of(".tools/test.properties"));
        PreparedStatement ps =
            Database.prepare(
                c,
                "DELETE FROM dbo.AppUsers WHERE Username=? AND Role='CUSTOMER' AND NOT"
                    + " EXISTS(SELECT 1 FROM dbo.Orders WHERE UserId=AppUsers.Id)")) {
      ps.setString(1, username);
      ps.executeUpdate();
    }
  }

  public static void main(String[] args) throws Exception {
    Files.createDirectories(Path.of("build/screenshots"));
    try {
      LoginFrame[] login = {null};
      SwingUtilities.invokeAndWait(() -> {
        login[0] = new LoginFrame();
        login[0].setVisible(true);
      });
      capture(login[0], "customer-login");
      // invokeLater allows the modal dialog to run its nested event loop.
      SwingUtilities.invokeLater(() -> {
        try {
          ((JButton) field(login[0], "register")).doClick();
        } catch (Exception e) {
          throw new RuntimeException(e);
        }
      });
      RegisterDialog dialog = awaitWindow(RegisterDialog.class);
      capture(dialog, "customer-register");
      SwingUtilities.invokeAndWait(() -> {
        try {
          ((JTextField) field(dialog, "username")).setText(username);
          ((JTextField) field(dialog, "displayName")).setText("观影体验用户");
          ((JPasswordField) field(dialog, "password")).setText("UiCustomer@2026");
          ((JPasswordField) field(dialog, "confirmation")).setText("UiCustomer@2026");
          ((JButton) field(dialog, "submit")).doClick();
          if (((JButton) field(dialog, "submit")).isEnabled())
            throw new AssertionError("Register submit must disable while busy");
        } catch (Exception e) {
          throw new RuntimeException(e);
        }
      });
      MainFrame frame = awaitWindow(MainFrame.class);
      idle(frame);
      SwingUtilities.invokeAndWait(() -> {
        try {
          if (login[0].isDisplayable() || dialog.isDisplayable())
            throw new AssertionError("Registration did not close login and dialog");
          Map<?, ?> nav = (Map<?, ?>) field(frame, "navButtons");
          if (!nav.keySet().equals(Set.of("ticket", "orders")))
            throw new AssertionError("Customer has admin navigation");
          if (((JPanel) field(frame, "content")).getComponentCount() != 2)
            throw new AssertionError("Customer has admin content panels");
          JPanel films = (JPanel) field(field(frame, "booking"), "films");
          if (!(films.getComponent(0) instanceof JButton))
            throw new AssertionError("Expected upcoming shows");
        } catch (Exception e) {
          throw new RuntimeException(e);
        }
      });
      idle(frame);
      Thread.sleep(850);
      capture(frame, "customer-ticketing");
      JPanel banner = (JPanel) field(frame, "banner");
      JButton play = (JButton) field(banner, "play");
      JButton open = (JButton) field(banner, "open");
      JButton next = (JButton) field(banner, "next");
      SwingUtilities.invokeAndWait(play::doClick);
      SwingUtilities.invokeAndWait(() -> frame.setSize(1080, 690));
      Thread.sleep(300);
      capture(frame, "home-compact");
      SwingUtilities.invokeAndWait(() -> frame.setSize(1536, 960));
      Thread.sleep(350);
      capture(frame, "home");
      SwingUtilities.invokeAndWait(open::doClick);
      Thread.sleep(250);
      capture(frame, "movie-details");
      click(frame, "选座购票");
      idle(frame);
      Thread.sleep(450);
      JPanel seatPanel = (JPanel) field(frame, "seatGrid");
      JButton pay = (JButton) field(frame, "sellButton");
      SwingUtilities.invokeAndWait(() -> {
        if (pay.isEnabled()) throw new AssertionError("Checkout before seat selection");
        var buttons =
            Arrays.stream(seatPanel.getComponents())
                .filter(c -> c instanceof JToggleButton && c.isEnabled())
                .map(c -> (JToggleButton) c)
                .toList();
        if (buttons.size() < 2)
          throw new AssertionError("Two free seats required for checkout preview");
        int center = Math.max(2, buttons.size() / 2 - 4);
        buttons.get(center - 1).doClick();
        buttons.get(center - 2).doClick();
        if (!pay.isEnabled()) throw new AssertionError("Checkout disabled after selection");
      });
      click(frame, "2 人");
      Thread.sleep(290);
      var pair =
          Arrays.stream(seatPanel.getComponents())
              .filter(c -> c instanceof JToggleButton b && b.isSelected())
              .map(c -> c.getAccessibleContext().getAccessibleName())
              .toList();
      if (pair.size() != 2) throw new AssertionError("Seat recommendation");
      capture(frame, "customer-selected");
      SwingUtilities.invokeLater(pay::doClick);
      JDialog review = awaitWindow(JDialog.class);
      if (!review.getTitle().equals("确认订单")) throw new AssertionError("Unexpected checkout");
      capture(review, "customer-checkout");
      capture(frame, "customer-dimmed");
      SwingUtilities.invokeAndWait(review::dispose);
      Thread.sleep(200);
      if (((Set<?>) field(frame, "selectedSeats")).size() != 2)
        throw new AssertionError("Lost seats on cancel");
      SwingUtilities.invokeAndWait(() -> {
        int n = 0;
        for (Component c : seatPanel.getComponents())
          if (c instanceof JToggleButton b && b.isEnabled() && !b.isSelected()) {
            b.doClick(0);
            if (++n == 14) break;
          }
      });
      if (((Set<?>) field(frame, "selectedSeats")).size() > 12) {
        SwingUtilities.invokeLater(pay::doClick);
        JDialog many = awaitWindow(JDialog.class);
        capture(many, "multiple-seats");
        click(many, "返回选座");
        Thread.sleep(150);
      }
      click(frame, "2 人");
      SwingUtilities.invokeAndWait(() -> frame.setSize(1080, 690));
      Thread.sleep(450);
      capture(frame, "customer-compact");
      SwingUtilities.invokeAndWait(() -> {
        if (seatPanel.getComponents().length < 100
            && seatPanel.getPreferredSize().height > seatPanel.getParent().getHeight())
          throw new AssertionError("Seat grid clipped");
        if (Arrays.stream(seatPanel.getComponents())
                .filter(c -> c instanceof JToggleButton b && b.isSelected())
                .count()
            != 2) throw new AssertionError("Resize lost seat selection");
      });
      SwingUtilities.invokeAndWait(() -> {
        for (Component c : seatPanel.getComponents())
          if (c instanceof JToggleButton b && b.isSelected()) b.doClick();
        frame.setSize(1360, 880);
      });
      click(frame, "‹   更换场次");
      click(frame, "‹   返回片单");
      if (!banner.isShowing()) throw new AssertionError("Home did not reopen");
      if (((Map<?, ?>) field(banner, "images")).size() != 3)
        throw new AssertionError("Missing local posters");
      SwingUtilities.invokeAndWait(next::doClick);
      Thread.sleep(510);
      capture(frame, "poster-filter");
      SwingUtilities.invokeAndWait(() -> frame.setSize(1080, 690));
      SwingUtilities.invokeAndWait(open::doClick);
      Thread.sleep(330);
      capture(frame, "details-compact");
      click(frame, "‹   返回片单");
      SwingUtilities.invokeAndWait(() -> frame.setSize(1360, 880));
      SwingUtilities.invokeAndWait(next::doClick);
      Thread.sleep(510);
      capture(frame, "poster-summer");
      SwingUtilities.invokeAndWait(next::doClick);
      Thread.sleep(480);
      int total = ((java.util.List<?>) field(banner, "slides")).size();
      for (int i = 3; i < total; i++) SwingUtilities.invokeAndWait(next::doClick);
      if ((int) field(banner, "index") != 0) throw new AssertionError("Banner wrap");
      if (total >= 6) {
        click(frame, "›");
        Thread.sleep(220);
        capture(frame, "home-more");
        click(frame, "即将上映");
        if (banner.isShowing()) {
          Thread.sleep(300);
          capture(frame, "home-soon");
          SwingUtilities.invokeAndWait(open::doClick);
          if (button(frame, "预售选座") == null) throw new AssertionError("No presale");
          click(frame, "‹   返回片单");
        }
        click(frame, "往期放映");
        if (banner.isShowing()) {
          Thread.sleep(300);
          capture(frame, "home-past");
          SwingUtilities.invokeAndWait(open::doClick);
          Thread.sleep(250);
          if (button(frame, "选座购票") != null || button(frame, "预售选座") != null)
            throw new AssertionError("Past session bookable");
          capture(frame, "past-details");
          click(frame, "‹   返回片单");
        }
        click(frame, "正在热映");
        System.out.println("PASS catalog tabs, pagination, presale, past details without purchase");
      }
      JTextField search = (JTextField) field(frame, "movieSearch");
      SwingUtilities.invokeAndWait(() -> {
        search.setText("山城");
        search.postActionEvent();
      });
      idle(frame);
      Object booking = field(frame, "booking");
      if (!field(booking, "titles").equals(java.util.List.of("山城来信")))
        throw new AssertionError("Search mismatch");
      SwingUtilities.invokeAndWait(
          () -> ((Runnable) search.getClientProperty("JTextField.clearCallback")).run());
      idle(frame);
      if (((java.util.List<?>) field(booking, "titles")).size() < 3)
        throw new AssertionError("Filter not cleared");
      if (total >= 6) {
        for (String movie : new String[] {"长安灯影", "雪线之上"}) {
          SwingUtilities.invokeAndWait(() -> {
            search.setText(movie);
            search.postActionEvent();
          });
          idle(frame);
          if (!banner.isShowing()) continue;
          SwingUtilities.invokeAndWait(open::doClick);
          var sessions = (JPanel) field(booking, "sessions");
          var dates =
              (JComboBox<?>)
                  Arrays.stream(
                          ((JPanel)
                                  ((BorderLayout) sessions.getLayout())
                                      .getLayoutComponent(BorderLayout.NORTH))
                              .getComponents())
                      .filter(v -> v instanceof JComboBox)
                      .findFirst()
                      .orElseThrow();
          for (int i = 0; i < dates.getItemCount(); i++) {
            int index = i;
            SwingUtilities.invokeAndWait(() -> dates.setSelectedIndex(index));
            String expected = movie.equals("长安灯影") ? "已售罄" : "剩余 1 座";
            if (containsLabel(sessions, expected)) {
              if (movie.equals("长安灯影") && button(sessions, "已售罄") != null)
                throw new AssertionError("Sold out enabled");
              Thread.sleep(250);
              capture(frame, movie.equals("长安灯影") ? "show-full" : "show-last");
              System.out.println("PASS " + movie + " " + expected);
              break;
            }
          }
          click(frame, "‹   返回片单");
        }
        SwingUtilities.invokeAndWait(
            () -> ((Runnable) search.getClientProperty("JTextField.clearCallback")).run());
        idle(frame);
      }
      System.out.println(
          "PASS home, movie details, selection, checkout cancellation, resize, back navigation,"
              + " offline carousel, search and clear");
      SwingUtilities.invokeAndWait(() -> {
        try {
          Method nav = MainFrame.class.getDeclaredMethod("navigate", String.class);
          nav.setAccessible(true);
          nav.invoke(frame, "orders");
        } catch (Exception e) {
          throw new RuntimeException(e);
        }
      });
      idle(frame);
      capture(frame, "customer-orders");
      SwingUtilities.invokeAndWait(() -> {
        try {
          Object grid = field(frame, "orderGrid");
          JTable table = (JTable) field(grid, "table");
          if (table.getRowCount() != 0)
            throw new AssertionError("New customer sees someone else's orders");
        } catch (Exception e) {
          throw new RuntimeException(e);
        }
      });
      // Exercise the history dialog using in-memory preview data only. No order is submitted.
      Object grid = field(frame, "orderGrid");
      Method set = grid.getClass().getDeclaredMethod("set", java.util.List.class);
      set.setAccessible(true);
      for (String state : new String[] {"PAID", "REFUNDED"}) {
        var data =
            Map.<String, Object>of(
                "id",
                12345L,
                "status",
                state,
                "totalAmount",
                90,
                "movieTitle",
                "星海远航",
                "hallName",
                "一号激光厅",
                "startTime",
                java.time.LocalDate.now().atTime(18, 0),
                "seats",
                "5排4座、5排5座",
                "createdAt",
                java.time.LocalDateTime.now(),
                "buyer",
                "观影体验用户");
        SwingUtilities.invokeAndWait(() -> {
          try {
            set.invoke(grid, java.util.List.of(data));
            ((JTable) field(grid, "table")).setRowSelectionInterval(0, 0);
          } catch (Exception ex) {
            throw new RuntimeException(ex);
          }
        });
        SwingUtilities.invokeLater(() -> button(frame, "查看电子票").doClick());
        JDialog ticket = awaitWindow(JDialog.class);
        if (!ticket.getTitle().equals("电子电影票")) throw new AssertionError("Ticket missing");
        capture(ticket, "preview-" + state);
        SwingUtilities.invokeAndWait(ticket::dispose);
        Thread.sleep(160);
      }
      System.out.println("PASS ticket history and refunded ticket previews");
      System.out.println(
          "PASS actual registration dialog, duplicate-submit prevention, automatic login,"
              + " customer-only navigation, and private empty orders");
    } finally {
      SwingUtilities.invokeAndWait(() -> {
        for (Window w : Window.getWindows()) w.dispose();
      });
      cleanup();
    }
  }
}
