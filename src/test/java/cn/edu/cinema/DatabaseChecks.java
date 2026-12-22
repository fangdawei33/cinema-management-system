package cn.edu.cinema;

import cn.edu.cinema.service.Database;
import java.sql.*;
import java.util.UUID;

/**
 * Each test uses real Kingbase procedures and checks the precise reason for rejection. A fresh
 * hall, user-independent fixture and every successful mutation are rolled back.
 */
public final class DatabaseChecks {
  private final Connection db;
  private int passed;

  private DatabaseChecks(Connection db) {
    this.db = db;
  }

  private long number(String sql) throws SQLException {
    try (var st = db.createStatement();
        var rs = st.executeQuery(sql)) {
      if (!rs.next()) throw new SQLException("缺少测试前置数据");
      return rs.getLong(1);
    }
  }

  private void exec(String sql) throws SQLException {
    try (var st = db.createStatement()) {
      st.setQueryTimeout(15);
      st.execute(sql);
    }
  }

  private void check(String name, boolean correct) {
    if (!correct) throw new AssertionError(name);
    System.out.printf("DB%02d  通过  %s%n", ++passed, name);
  }

  private void reject(String name, int code, String sql) throws SQLException {
    Savepoint point = db.setSavepoint();
    try {
      exec(sql);
      throw new AssertionError(name + " 未被拒绝");
    } catch (SQLException e) {
      db.rollback(point);
      if (Database.errorCode(e) != code) throw e;
      check(name + "  错误码 " + code, true);
    } finally {
      db.releaseSavepoint(point);
    }
  }

  private void run() throws SQLException {
    String key = "IT-DB-" + UUID.randomUUID().toString().substring(0, 8);
    long admin =
        number(
            "SELECT Id FROM public.AppUsers WHERE Username='admin' AND Role='ADMIN' AND Active=1");
    long buyer =
        number(
            "SELECT Id FROM public.AppUsers WHERE Username='viewer' AND Role='CUSTOMER' AND"
                + " Active=1");
    String movie = "EXEC public.usp_SaveMovie " + admin + ",NULL,'" + key + "',";
    reject("片长 0 分钟", 51003, movie + "0");
    reject("片长 601 分钟", 51003, movie + "601");
    exec(movie + "90");
    long m = number("SELECT Id FROM public.Movies WHERE Title='" + key + "'");
    String hall = "EXEC public.usp_SaveHall " + admin + ",NULL,'" + key + "',";
    reject("超过 20 排", 51007, hall + "21,4");
    exec(hall + "1,4");
    reject("重名影厅", 51008, hall + "1,4");
    long h = number("SELECT Id FROM public.Halls WHERE Name='" + key + "'");
    long[] seats = new long[4];
    for (int i = 0; i < 4; i++)
      seats[i] = number("SELECT Id FROM public.Seats WHERE HallId=" + h + " AND ColNo=" + (i + 1));
    exec("EXEC public.usp_SetSeatActive " + admin + "," + seats[3] + ",0");
    String date;
    try (var st = db.createStatement();
        var rs = st.executeQuery("SELECT CURRENT_TIMESTAMP")) {
      rs.next();
      date = rs.getTimestamp(1).toLocalDateTime().toLocalDate().plusDays(3).toString();
    }
    String add = "EXEC public.usp_SaveShow " + admin + ",NULL," + m + "," + h + ",'" + date + " ";
    reject("票价为零", 51015, add + "10:00:00',0,15");
    reject("清场时间 121 分钟", 51015, add + "10:00:00',40,121");
    exec(add + "10:00:00',40,15");
    long show = number("SELECT Id FROM public.Shows WHERE HallId=" + h);
    reject("清场结束前一分钟排片", 51021, add + "11:44:00',40,15");
    exec(add + "11:45:00',40,15");
    check("清场结束时允许排片", number("SELECT COUNT(*) FROM public.Shows WHERE HallId=" + h) == 2);
    String sell = "EXEC public.usp_SellTickets " + buyer + "," + show + ",'";
    reject(
        "管理员不能购票",
        51001,
        "EXEC public.usp_SellTickets " + admin + "," + show + ",'" + seats[0] + "'");
    reject("同单重复座位", 51023, sell + seats[0] + "," + seats[0] + "'");
    reject("购买停用座位", 51026, sell + seats[3] + "'");
    exec(sell + seats[0] + "," + seats[1] + "'");
    long order = number("SELECT Id FROM public.Orders WHERE ShowId=" + show);
    reject("空座和已售座混合提交", 51027, sell + seats[2] + "," + seats[0] + "'");
    String view = " FROM public.v_ShowSales WHERE ShowId=" + show;
    check(
        "失败后无多余订单和票项",
        number("SELECT COUNT(*) FROM public.Orders WHERE ShowId=" + show) == 1
            && number("SELECT COUNT(*) FROM public.Tickets WHERE ShowId=" + show) == 2
            && number("SELECT netRevenue" + view) == 80);
    exec(sell + seats[2] + "'");
    check(
        "三座售罄，停用座不计入容量",
        number("SELECT capacity" + view) == 3 && number("SELECT netTickets" + view) == 3);
    String refund = "EXEC public.usp_RefundOrder " + buyer + "," + order;
    exec(refund);
    reject("同一订单重复退款", 51029, refund);
    check(
        "退款触发器只写一次状态转换",
        number(
                "SELECT COUNT(*) FROM public.OrderLogs WHERE OrderId="
                    + order
                    + " AND OldStatus='PAID' AND NewStatus='REFUNDED' AND ActorId="
                    + buyer)
            == 1);
    exec(sell + seats[0] + "," + seats[1] + "'");
    check(
        "退票重售后累计 5 张，退款 2 张，净票房 120 元",
        number("SELECT soldCount" + view) == 5
            && number("SELECT refundCount" + view) == 2
            && number("SELECT netTickets" + view) == 3
            && number("SELECT netRevenue" + view) == 120);
    db.rollback();
    check(
        "回滚后临时影片、影厅和订单全部消失",
        number("SELECT COUNT(*) FROM public.Halls WHERE Id=" + h) == 0
            && number("SELECT COUNT(*) FROM public.Movies WHERE Id=" + m) == 0
            && number("SELECT COUNT(*) FROM public.Orders WHERE ShowId=" + show) == 0);
    System.out.println("RESULT: " + passed + " database checks passed.");
  }

  public static void main(String[] args) throws Exception {
    try (var c = Database.open()) {
      if (!Database.kingbase(c)
          || !c.getMetaData()
              .getURL()
              .split("\\?")[0]
              .equals("jdbc:kingbase8://127.0.0.1:54321/cinema_db"))
        throw new SQLException("仅在本机金仓课程库运行");
      c.setAutoCommit(false);
      try {
        new DatabaseChecks(c).run();
      } finally {
        c.rollback();
      }
    }
  }
}
