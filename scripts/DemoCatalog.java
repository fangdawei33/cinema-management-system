import cn.edu.cinema.service.Database;
import cn.edu.cinema.service.Passwords;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Additive course fixtures. Only new shows are shifted to simulate completed screenings. */
class DemoCatalog {
  static final String[] titles = {
    "星海远航", "山城来信", "夏日回声", "雪线之上", "雾港夜航", "长安灯影", "蓝鲸之歌", "弯道追光", "云端小镇", "大漠驼铃", "月光奏鸣曲", "萤火森林"
  };
  static final int[] minutes = {120, 105, 95, 116, 108, 122, 91, 112, 99, 103, 110, 89};
  static final String large = "三号杜比厅", small = "四号臻享厅";
  final Connection db;
  final int[] films = new int[titles.length];
  int admin, viewer, a, b, added;
  LocalDate day;

  DemoCatalog(Connection c) {
    db = c;
  }

  static Connection local() throws Exception {
    Path config = Path.of(".tools/test.properties");
    if (java.nio.file.Files.exists(config)) return Database.open(config);
    var console = System.console();
    if (console == null) throw new SQLException("Run from a local console.");
    char[] secret = console.readPassword("Local KingbaseES system password: ");
    try {
      return DriverManager.getConnection(
          "jdbc:kingbase8://127.0.0.1:54321/cinema_db", "system", new String(secret));
    } finally {
      Arrays.fill(secret, '\0');
    }
  }

  public static void main(String[] args) throws Exception {
    if (args.length != 1 || !List.of("--check", "--install", "--extend").contains(args[0]))
      throw new IllegalArgumentException("Use --check, --install or --extend");
    try (Connection c = local()) {
      if (!c.getMetaData()
          .getURL()
          .split("\\?")[0]
          .equals("jdbc:kingbase8://127.0.0.1:54321/cinema_db"))
        throw new SQLException("Local cinema_db required.");
      c.setAutoCommit(false);
      try {
        DemoCatalog demo = new DemoCatalog(c);
        demo.populate(args[0].equals("--extend"));
        if (args[0].equals("--check")) c.rollback();
        else c.commit();
        System.out.println(args[0] + " OK. New shows: " + demo.added + "; base day: " + demo.day);
      } catch (Exception e) {
        c.rollback();
        throw e;
      }
    }
  }

  PreparedStatement prepare(String sql, Object... args) throws SQLException {
    PreparedStatement p = db.prepareStatement(sql);
    p.setQueryTimeout(30);
    for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
    return p;
  }

  void exec(String sql, Object... args) throws SQLException {
    try (var p = prepare(sql, args)) {
      p.execute();
    }
  }

  int number(String sql, Object... args) throws SQLException {
    try (var p = prepare(sql, args);
        var r = p.executeQuery()) {
      if (!r.next()) throw new SQLException("Missing row: " + sql);
      int n = r.getInt(1);
      if (r.next()) throw new SQLException("Ambiguous data: " + sql);
      return n;
    }
  }

  int user(String name, String display, boolean extend) throws Exception {
    if (!extend)
      exec(
          "EXEC public.usp_RegisterCustomer ?,?,?",
          name,
          display,
          Passwords.hash("Cinema@2026".toCharArray()));
    return number(
        "SELECT Id FROM public.AppUsers WHERE Username=? AND Role='CUSTOMER' AND Active=1", name);
  }

  int hall(String name, int rows, int cols, boolean extend) throws Exception {
    if (!extend) exec("EXEC public.usp_SaveHall ?,NULL,?,?,?", admin, name, rows, cols);
    int hall =
        number(
            "SELECT Id FROM public.Halls WHERE Name=? AND [RowCount]=? AND ColCount=?",
            name,
            rows,
            cols);
    if (!extend)
      for (int col : new int[] {1, cols}) {
        int seat =
            number("SELECT Id FROM public.Seats WHERE HallId=? AND RowNo=1 AND ColNo=?", hall, col);
        exec("EXEC public.usp_SetSeatActive ?,?,0", admin, seat);
      }
    return hall;
  }

  void sell(int show, int hall, int from, int count, int actor, boolean refund) throws Exception {
    var ids = new StringJoiner(",");
    try (var p =
            prepare(
                "SELECT Id FROM public.Seats WHERE HallId=? AND Active=1 ORDER BY RowNo,ColNo",
                hall);
        var r = p.executeQuery()) {
      for (int i = 0; i < from + count; i++) {
        if (!r.next()) throw new SQLException("Insufficient seats");
        if (i >= from) ids.add(r.getString(1));
      }
    }
    exec("EXEC public.usp_SellTickets ?,?,?", actor, show, ids.toString());
    if (refund)
      exec(
          "EXEC public.usp_RefundOrder ?,?",
          admin,
          number("SELECT currval('public.Orders_Id_seq')"));
  }

  int show(int index, int hall, int days, int hour, int price) throws Exception {
    LocalDateTime at = day.plusDays(days).atTime(hour, 0);
    LocalDateTime slot = days < 0 ? at.plusDays(100) : at;
    exec(
        "EXEC public.usp_SaveShow ?,NULL,?,?,?,?,15",
        admin,
        films[index],
        hall,
        Timestamp.valueOf(slot),
        BigDecimal.valueOf(price));
    int id =
        number(
            "SELECT Id FROM public.Shows WHERE HallId=? AND StartTime=? AND MovieId=?",
            hall,
            Timestamp.valueOf(slot),
            films[index]);
    if (days < 0) {
      // Archive rows are created in new halls only; no existing screen times are changed.
      exec(
          "UPDATE public.Shows SET StartTime=?,EndTime=? WHERE Id=? AND HallId=? AND StartTime=?",
          Timestamp.valueOf(at),
          Timestamp.valueOf(at.plusMinutes(minutes[index])),
          id,
          hall,
          Timestamp.valueOf(slot));
    }
    added++;
    return id;
  }

  void populate(boolean extend) throws Exception {
    exec("SELECT sys_advisory_xact_lock(31297,hashtext('cinema-config'))");
    LocalDateTime now;
    try (var p = prepare("SELECT CURRENT_TIMESTAMP");
        var r = p.executeQuery()) {
      r.next();
      now = r.getTimestamp(1).toLocalDateTime();
    }
    day = now.toLocalDate();
    admin =
        number(
            "SELECT Id FROM public.AppUsers WHERE Username='admin' AND Role='ADMIN' AND Active=1");
    viewer =
        number(
            "SELECT Id FROM public.AppUsers WHERE Username='viewer' AND Role='CUSTOMER' AND"
                + " Active=1");
    int existing = number("SELECT COUNT(*) FROM public.Halls WHERE Name IN (?,?)", large, small);
    if (!extend && existing > 0) {
      if (existing != 2) throw new SQLException("Demo hall name conflict.");
      System.out.println("Catalog already present. Nothing written.");
      return;
    }
    for (int i = 0; i < films.length; i++) {
      if (!extend && i >= 3) {
        if (number("SELECT COUNT(*) FROM public.Movies WHERE Title=?", titles[i]) > 0)
          throw new SQLException("Duplicate title: " + titles[i]);
        exec("EXEC public.usp_SaveMovie ?,NULL,?,?", admin, titles[i], minutes[i]);
      }
      films[i] =
          number(
              "SELECT Id FROM public.Movies WHERE Title=? AND DurationMinutes=?",
              titles[i],
              minutes[i]);
    }
    int big = hall(large, 5, 8, extend), vip = hall(small, 3, 4, extend);
    if (extend
        && number(
                "SELECT COUNT(*) FROM public.Shows WHERE HallId IN (?,?) AND EndTime>=?",
                big,
                vip,
                Timestamp.valueOf(day.atStartOfDay().minusHours(2)))
            > 0) throw new SQLException("Existing demo schedule is still running.");
    a = user("demo_a", "演示观众甲", extend);
    b = user("demo_b", "演示观众乙", extend);
    if (!extend) {
      for (int i = 0; i < 3; i++) {
        show(9 + i, big, -4 + i, 14, 32 + i * 3);
        show(i, big, -1, 10 + 4 * i, 36 + i * 2);
        show(3 + i, vip, -1, 10 + 4 * i, 40 + i * 2);
      }
    }
    for (int d = 0; d <= 21; d++) {
      for (int i = 0; i < 3; i++) {
        int hour = 10 + 4 * i;
        if (d == 0 && !day.atTime(hour, 0).isAfter(now.plusMinutes(5))) continue;
        int regular = show((i + d) % 6, big, d, hour, 32 + ((d + i) % 5) * 4);
        int premium = show(3 + (i + d) % 3, vip, d, hour, 40 + 5 * i);
        if (d == 1 && i == 0) {
          sell(premium, vip, 0, 2, a, true);
          sell(premium, vip, 0, 2, b, false);
        } else if (d == 1 && i == 1) {
          sell(premium, vip, 0, 4, a, false);
          sell(premium, vip, 4, 6, viewer, false);
        } else if (d == 1 && i == 2) {
          sell(premium, vip, 0, 9, viewer, false);
        } else if (d <= 7 && (d + i) % 2 == 0) {
          sell(premium, vip, 2, 2 + d % 4, viewer, false);
        }
        if (d <= 7) sell(regular, big, 6, 2 + (d * 3 + i * 5) % 15, viewer, false);
      }
      if (d >= 8 && d % 2 == 0) show(6 + (d / 2 - 4) % 3, big, d, 21, 49);
    }
    if (number(
            "SELECT COUNT(*) FROM public.Shows x JOIN public.Shows y ON x.HallId=y.HallId AND"
                + " x.Id<>y.Id AND x.StartTime<=y.StartTime AND"
                + " DATEADD(minute,x.CleanupMinutes,x.EndTime)>y.StartTime WHERE x.HallId IN (?,?)",
            big,
            vip)
        != 0) throw new SQLException("Conflicting shows");
  }
}
