package cn.edu.cinema;

import cn.edu.cinema.ui.LoginFrame;
import java.awt.Font;
import javax.swing.*;

public final class App {
  public static void main(String[] args) {
    // The first local JDBC handshake may take several seconds. Keep the login UI responsive.
    Thread warmup =
        new Thread(
            () -> {
              try (var connection = cn.edu.cinema.service.Database.open()) {
                // Close returns this connection to the Kingbase pool.
              } catch (Exception ignored) {
                // Interactive login retries and displays any connection error.
              }
            },
            "cinema-jdbc-warmup");
    warmup.setDaemon(true);
    warmup.start();
    SwingUtilities.invokeLater(() -> {
      try {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
      } catch (Exception ignored) {
      }
      Font font = new Font("Microsoft YaHei UI", Font.PLAIN, 14);
      for (Object key : UIManager.getDefaults().keySet())
        if (UIManager.get(key) instanceof javax.swing.plaf.FontUIResource)
          UIManager.put(key, new javax.swing.plaf.FontUIResource(font));
      new LoginFrame().setVisible(true);
    });
  }
}
