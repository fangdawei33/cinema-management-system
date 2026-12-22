package cn.edu.cinema;

import cn.edu.cinema.service.CinemaService;
import cn.edu.cinema.service.Database;
import cn.edu.cinema.service.Passwords;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * Customer registration, ownership and role regression against the real application SQL account.
 * Fixture inspection and cleanup use a separate owner connection, never a global config switch
 * during concurrent work. Only uniquely named fixtures created by this run are removed.
 */
public final class CustomerIntegrationTest {
  private static final String suffix = UUID.randomUUID().toString().substring(0, 8);
  private static final String tag = "IT-CUSTOMER-" + suffix;
  private static final String usernameA = "ct_" + suffix + "_a";
  private static final String usernameB = "ct_" + suffix + "_b";
  private static final String usernameRace = "ct_" + suffix + "_race";
  private static final String password = "Customer@2026";
  private static final String newPassword = "CustomerChanged@2026";
  private static final Set<String> fixtureUsernames = new HashSet<>();
  private static final List<Integer> fixtureMovieIds = new ArrayList<>();
  private static int hallId;
  private static int passed;

  @FunctionalInterface
  private interface Work {
    void run() throws Exception;
  }

  private static void check(boolean condition, String name) {
    if (!condition) throw new AssertionError(name);
    passed++;
    System.out.println("PASS " + name);
  }

  private static void rejects(String name, Predicate<Exception> expected, Work work)
      throws Exception {
    try {
      work.run();
    } catch (Exception exception) {
      if (!expected.test(exception)) {
        throw new AssertionError("Unexpected failure for " + name, exception);
      }
      check(true, name);
      return;
    }
    throw new AssertionError("Expected rejection: " + name);
  }

  private static boolean duplicateUsername(Exception exception) {
    return exception instanceof SQLException sql && Database.errorCode(sql) == 51102;
  }

  private static boolean deniedOrder(Exception exception) {
    return exception instanceof SQLException sql && Database.errorCode(sql) == 51031;
  }

  private static Connection ownerConnection() throws Exception {
    return Database.open(Path.of(".tools/test.properties"));
  }

  private static Object scalar(String sql, Object... values) throws Exception {
    try (Connection connection = ownerConnection();
        PreparedStatement statement = Database.prepare(connection, sql)) {
      bind(statement, values);
      try (ResultSet result = statement.executeQuery()) {
        if (!result.next()) throw new AssertionError("Expected a scalar result");
        return result.getObject(1);
      }
    }
  }

  private static void executeOwner(String sql, Object... values) throws Exception {
    try (Connection connection = ownerConnection();
        PreparedStatement statement = Database.prepare(connection, sql)) {
      bind(statement, values);
      statement.executeUpdate();
    }
  }

  private static void executeApp(String sql, Object... values) throws Exception {
    try (Connection connection = Database.open();
        PreparedStatement statement = Database.prepare(connection, sql)) {
      bind(statement, values);
      statement.execute();
    }
  }

  private static void bind(PreparedStatement statement, Object... values) throws SQLException {
    statement.setQueryTimeout(20);
    for (int i = 0; i < values.length; i++) statement.setObject(i + 1, values[i]);
  }

  private static int number(Object value) {
    return ((Number) value).intValue();
  }

  private static Set<Long> orderIds(CinemaService service, LocalDate today) throws Exception {
    Set<Long> ids = new HashSet<>();
    for (Map<String, Object> row : service.table("orders", today.minusDays(1), today.plusDays(1))) {
      ids.add(((Number) row.get("id")).longValue());
    }
    return ids;
  }

  public static void main(String[] args) throws Exception {
    String originalConfig = System.getProperty("cinema.config");
    // Always exercise registration and purchases with the restricted runtime SQL credentials.
    System.setProperty("cinema.config", "config/application.properties");
    fixtureUsernames.add(usernameA);
    fixtureUsernames.add(usernameB);
    fixtureUsernames.add(usernameRace);
    try {
      CinemaService admin = CinemaService.login("admin", "Cinema@2026".toCharArray());
      CinemaService viewer = CinemaService.login("viewer", "Cinema@2026".toCharArray());
      rejects(
          "reject invalid registration username",
          e -> e instanceof IllegalArgumentException,
          () -> CinemaService.register("x!", "测试用户", password.toCharArray()));
      rejects(
          "reject short registration password",
          e -> e instanceof IllegalArgumentException,
          () -> CinemaService.register(usernameA, "测试用户", "short".toCharArray()));
      rejects(
          "reject overlong registration password",
          e -> e instanceof IllegalArgumentException,
          () -> CinemaService.register(usernameA, "测试用户", "x".repeat(129).toCharArray()));
      rejects(
          "reject blank registration display name",
          e -> e instanceof IllegalArgumentException,
          () -> CinemaService.register(usernameA, "  ", password.toCharArray()));
      rejects(
          "reject overlong registration display name",
          e -> e instanceof IllegalArgumentException,
          () -> CinemaService.register(usernameA, "人".repeat(51), password.toCharArray()));

      CinemaService customerA = CinemaService.register(usernameA, "测试观众甲", password.toCharArray());
      CinemaService customerB = CinemaService.register(usernameB, "测试观众乙", password.toCharArray());
      check(
          customerA.user().isCustomer() && !customerA.user().isAdmin(),
          "registration only creates CUSTOMER role");
      check(
          customerB.user().id() != customerA.user().id(),
          "registration creates distinct identities");
      check(
          "CUSTOMER"
              .equals(scalar("SELECT Role FROM dbo.AppUsers WHERE Id=?", customerA.user().id())),
          "registered customer role persists in database");
      rejects(
          "duplicate username rejected case insensitively",
          CustomerIntegrationTest::duplicateUsername,
          () ->
              CinemaService.register(
                  usernameA.toUpperCase(Locale.ROOT), "重复用户", password.toCharArray()));
      String hashA =
          scalar("SELECT PasswordHash FROM dbo.AppUsers WHERE Id=?", customerA.user().id())
              .toString();
      String hashB =
          scalar("SELECT PasswordHash FROM dbo.AppUsers WHERE Id=?", customerB.user().id())
              .toString();
      check(
          !hashA.equals(password)
              && hashA.startsWith("pbkdf2:")
              && Passwords.verify(password.toCharArray(), hashA),
          "registration stores PBKDF2 hash rather than plaintext");
      check(!hashA.equals(hashB), "same registration password gets different salts");
      check(
          CinemaService.login(usernameA, password.toCharArray()).user().id()
              == customerA.user().id(),
          "new customer can log in");
      customerA.changePassword(password.toCharArray(), newPassword.toCharArray());
      rejects(
          "old customer password rejected after change",
          e -> e instanceof IllegalArgumentException,
          () -> CinemaService.login(usernameA, password.toCharArray()));
      check(
          CinemaService.login(usernameA, newPassword.toCharArray()).user().isCustomer(),
          "changed customer password permits login");

      admin.saveMovie(null, tag, 90);
      int movieId = number(scalar("SELECT Id FROM dbo.Movies WHERE Title=?", tag));
      fixtureMovieIds.add(movieId);
      admin.saveMovie(null, tag + "-unscheduled", 90);
      int unscheduledMovie =
          number(scalar("SELECT Id FROM dbo.Movies WHERE Title=?", tag + "-unscheduled"));
      fixtureMovieIds.add(unscheduledMovie);
      admin.saveHall(null, tag, 2, 3);
      hallId = number(scalar("SELECT Id FROM dbo.Halls WHERE Name=?", tag));
      LocalDateTime future =
          ((Timestamp)
                  scalar("SELECT DATEADD(day,3,CAST(CAST(SYSDATETIME() AS date) AS datetime2))"))
              .toLocalDateTime()
              .withHour(10);
      LocalDate today =
          ((Timestamp) scalar("SELECT SYSDATETIME()")).toLocalDateTime().toLocalDate();
      check(
          customerA.table("catalog").stream().noneMatch(r -> number(r.get("movieId")) == movieId),
          "unscheduled film is absent from public catalog");
      admin.saveShow(null, movieId, hallId, future, new BigDecimal("30.00"), 15);
      int showId =
          number(
              scalar(
                  "SELECT Id FROM dbo.Shows WHERE HallId=? AND StartTime=?",
                  hallId,
                  Timestamp.valueOf(future)));
      check(
          customerA.table("catalog").stream()
              .anyMatch(r -> number(r.get("id")) == showId && "SOON".equals(r.get("phase"))),
          "future premiere is listed for presale");
      admin.saveShow(null, movieId, hallId, future.plusHours(4), new BigDecimal("30.00"), 15);
      int pastShow =
          number(
              scalar(
                  "SELECT Id FROM dbo.Shows WHERE HallId=? AND StartTime=?",
                  hallId,
                  Timestamp.valueOf(future.plusHours(4))));
      executeOwner(
          "UPDATE dbo.Shows SET"
              + " StartTime=DATEADD(hour,-2,SYSDATETIME()),EndTime=DATEADD(minute,-30,SYSDATETIME())"
              + " WHERE Id=?",
          pastShow);
      List<Map<String, Object>> seats = admin.table("seats", hallId);
      int seat1 = number(seats.get(0).get("id"));
      int seat2 = number(seats.get(1).get("id"));
      int seat3 = number(seats.get(2).get("id"));
      int seat4 = number(seats.get(3).get("id"));

      check(
          customerA.table("movies").stream().anyMatch(row -> number(row.get("id")) == movieId)
              && customerA.table("catalog").stream()
                  .noneMatch(row -> number(row.get("movieId")) == unscheduledMovie),
          "catalog omits films with no schedule");
      check(
          customerA.table("shows").stream().anyMatch(row -> number(row.get("id")) == showId)
              && customerA.table("shows").stream()
                  .noneMatch(row -> number(row.get("id")) == pastShow),
          "customer show browsing omits past shows");
      var current =
          customerA.table("catalog").stream()
              .filter(r -> number(r.get("movieId")) == movieId)
              .toList();
      check(
          current.size() == 1
              && "NOW".equals(current.get(0).get("phase"))
              && number(current.get(0).get("id")) == showId,
          "film with past and future shows is showing, with future sessions only");
      check(customerA.table("showSeats", pastShow).isEmpty(), "past seat map cannot be loaded");
      check(customerA.table("showSeats", showId).size() == 6, "customer can load seat map");
      rejects(
          "customer cannot view business statistics",
          e -> e instanceof SecurityException,
          () -> customerA.table("stats", today, today.plusDays(7)));
      rejects(
          "customer cannot view audit logs",
          e -> e instanceof SecurityException,
          () -> customerA.table("logs"));
      rejects(
          "customer cannot view hall administration",
          e -> e instanceof SecurityException,
          () -> customerA.table("halls"));
      rejects(
          "customer cannot view seat administration",
          e -> e instanceof SecurityException,
          () -> customerA.table("seats", hallId));
      rejects(
          "customer cannot create movies",
          e -> e instanceof SecurityException,
          () -> customerA.saveMovie(null, tag + "-forbidden", 90));
      rejects(
          "customer cannot create shows",
          e -> e instanceof SecurityException,
          () ->
              customerA.saveShow(
                  null, movieId, hallId, future.plusDays(1), new BigDecimal("30"), 15));

      rejects(
          "customer cannot view daily revenue",
          e -> e instanceof SecurityException,
          () -> customerA.table("daily", today, today.plusDays(7)));
      var day = future.toLocalDate();
      var matches = admin.table("users", usernameA);
      check(
          matches.size() == 1
              && number(matches.get(0).get("id")) == customerA.user().id()
              && !matches.get(0).containsKey("PasswordHash"),
          "admin searches customer accounts");
      check(
          admin.table("users").stream().noneMatch(r -> number(r.get("id")) == admin.user().id()),
          "account management excludes administrators");
      rejects(
          "customer cannot browse user list",
          e -> e instanceof SecurityException,
          () -> customerA.table("users"));
      rejects(
          "customer cannot disable accounts",
          e -> e instanceof SecurityException,
          () -> customerA.setUserActive(customerB.user().id(), false));
      rejects(
          "procedure blocks customer account management",
          e -> e instanceof SQLException sql && Database.errorCode(sql) == 51001,
          () ->
              executeApp(
                  "EXEC dbo.usp_SetUserActive ?,?,?",
                  customerA.user().id(),
                  customerB.user().id(),
                  0));
      rejects(
          "administrator account cannot be disabled here",
          e -> e instanceof SQLException sql && Database.errorCode(sql) == 51103,
          () -> admin.setUserActive(admin.user().id(), false));
      rejects(
          "admin cannot buy tickets",
          e -> e instanceof SecurityException,
          () -> admin.sell(showId, List.of(seat1)));
      rejects(
          "procedure independently prevents admin purchases",
          e -> e instanceof SQLException sql && Database.errorCode(sql) == 51001,
          () ->
              executeApp(
                  "EXEC dbo.usp_SellTickets ?,?,?",
                  admin.user().id(),
                  showId,
                  String.valueOf(seat1)));
      admin.setUserActive(customerB.user().id(), false);
      rejects(
          "disabled user cannot sign in",
          e -> e instanceof IllegalArgumentException,
          () -> CinemaService.login(usernameB, password.toCharArray()));
      rejects(
          "existing session blocked after account is disabled",
          e -> e instanceof SecurityException,
          () -> customerB.sell(showId, List.of(seat1)));
      admin.setUserActive(customerB.user().id(), true);
      check(
          CinemaService.login(usernameB, password.toCharArray()).user().isCustomer(),
          "reactivated user can sign in");
      BigDecimal initial = dailyRevenue(admin, day);
      long orderA = customerA.sell(showId, List.of(seat1, seat2));
      check(
          dailyRevenue(admin, day).subtract(initial).compareTo(new BigDecimal("60")) == 0,
          "show-date revenue includes both tickets");
      long orderB = customerB.sell(showId, List.of(seat3));
      long viewerOrder = viewer.sell(showId, List.of(seat4));
      check(
          number(scalar("SELECT UserId FROM dbo.Orders WHERE Id=?", orderA))
              == customerA.user().id(),
          "customer purchase is owned by authenticated customer");
      check(
          new BigDecimal(scalar("SELECT TotalAmount FROM dbo.Orders WHERE Id=?", orderA).toString())
                  .compareTo(new BigDecimal("60"))
              == 0,
          "customer multi-seat payment total is accurate");
      check(orderIds(customerA, today).equals(Set.of(orderA)), "customer A sees only own order");
      check(
          orderIds(customerB, today).equals(Set.of(orderB)),
          "customer B cannot see other users’ orders");
      check(
          orderIds(admin, today).containsAll(Set.of(orderA, orderB, viewerOrder)),
          "administrator sees all orders");
      rejects(
          "customer cannot refund another customer's order",
          CustomerIntegrationTest::deniedOrder,
          () -> customerB.refund(orderA));
      rejects(
          "database procedure independently blocks cross-customer refund",
          CustomerIntegrationTest::deniedOrder,
          () -> executeApp("EXEC dbo.usp_RefundOrder ?,?", customerB.user().id(), orderA));
      rejects(
          "customer cannot refund another user’s order",
          CustomerIntegrationTest::deniedOrder,
          () -> customerA.refund(viewerOrder));
      check(
          "PAID".equals(scalar("SELECT Status FROM dbo.Orders WHERE Id=?", orderA))
              && number(scalar("SELECT COUNT(*) FROM dbo.OrderLogs WHERE OrderId=?", orderA)) == 1,
          "failed ownership checks leave order and logs unchanged");

      customerA.refund(orderA);
      check(
          dailyRevenue(admin, day).subtract(initial).compareTo(new BigDecimal("60")) == 0,
          "daily revenue excludes refunded tickets");
      check(
          "REFUNDED".equals(scalar("SELECT Status FROM dbo.Orders WHERE Id=?", orderA))
              && number(
                      scalar(
                          "SELECT COUNT(*) FROM dbo.Tickets WHERE OrderId=? AND Active=1", orderA))
                  == 0,
          "customer can refund own order and release every seat");
      rejects(
          "customer cannot refund own order twice",
          e -> e instanceof SQLException sql && Database.errorCode(sql) == 51029,
          () -> customerA.refund(orderA));
      long resale = customerB.sell(showId, List.of(seat1));
      check(
          orderIds(customerB, today).equals(Set.of(orderB, resale)),
          "released seat can be repurchased with new customer ownership");
      admin.refund(orderB);
      check(
          "REFUNDED".equals(scalar("SELECT Status FROM dbo.Orders WHERE Id=?", orderB)),
          "admin can process a customer's refund");
      check(
          number(
                  scalar(
                      "SELECT ActorId FROM dbo.OrderLogs WHERE OrderId=? AND NewStatus='REFUNDED'",
                      orderB))
              == admin.user().id(),
          "admin-assisted customer refund records actual actor");

      executeOwner(
          "UPDATE dbo.Shows SET"
              + " StartTime=DATEADD(day,-2,SYSDATETIME()),EndTime=DATEADD(day,-1,SYSDATETIME())"
              + " WHERE Id=?",
          showId);
      rejects(
          "admin cannot refund after start",
          e -> e instanceof SQLException sql && Database.errorCode(sql) == 51030,
          () -> admin.refund(viewerOrder));
      var past =
          customerA.table("catalog").stream()
              .filter(r -> number(r.get("movieId")) == movieId)
              .toList();
      check(
          past.size() == 1
              && "PAST".equals(past.get(0).get("phase"))
              && number(past.get(0).get("id")) == pastShow
              && number(past.get(0).get("availableSeats")) == 0,
          "past films show last screening only, zero seats");
      check(
          admin.table("halls").stream()
              .anyMatch(r -> number(r.get("id")) == hallId && number(r.get("totalSeats")) == 6),
          "hall capacity counts physical seats");
      CountDownLatch gate = new CountDownLatch(1);
      ExecutorService workers = Executors.newFixedThreadPool(2);
      try {
        List<Future<Boolean>> attempts = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
          attempts.add(
              workers.submit(() -> {
                gate.await();
                try {
                  CinemaService.register(usernameRace, "并发注册测试", password.toCharArray());
                  return true;
                } catch (Exception exception) {
                  if (!duplicateUsername(exception)) throw exception;
                  return false;
                }
              }));
        }
        gate.countDown();
        boolean a = attempts.get(0).get(30, TimeUnit.SECONDS);
        boolean b = attempts.get(1).get(30, TimeUnit.SECONDS);
        check(a ^ b, "concurrent duplicate registration has exactly one winner");
      } finally {
        workers.shutdownNow();
      }
      check(
          number(
                  scalar(
                      "SELECT COUNT(*) FROM dbo.AppUsers WHERE Username=? AND Role='CUSTOMER'",
                      usernameRace))
              == 1,
          "concurrent registration leaves one customer identity");
      System.out.println("RESULT: " + passed + " customer checks passed.");
    } finally {
      try {
        cleanup();
      } finally {
        if (originalConfig == null) System.clearProperty("cinema.config");
        else System.setProperty("cinema.config", originalConfig);
      }
    }
  }

  private static BigDecimal dailyRevenue(CinemaService user, java.time.LocalDate day)
      throws Exception {
    var rows = user.table("daily", day, day);
    if (rows.size() != 1 || !rows.get(0).get("dayKey").toString().startsWith(day.toString()))
      throw new AssertionError("Unexpected daily revenue dates");
    return new BigDecimal(rows.get(0).get("netRevenue").toString());
  }

  private static void cleanup() throws Exception {
    try (Connection connection = ownerConnection()) {
      connection.setAutoCommit(false);
      try {
        if (hallId != 0) {
          String[] commands = {
            "DELETE FROM dbo.OrderLogs WHERE OrderId IN (SELECT o.Id FROM dbo.Orders o JOIN"
                + " dbo.Shows s ON s.Id=o.ShowId WHERE s.HallId=?)",
            "DELETE FROM dbo.Tickets WHERE HallId=?",
            "DELETE FROM dbo.Orders WHERE ShowId IN (SELECT Id FROM dbo.Shows WHERE HallId=?)",
            "DELETE FROM dbo.Shows WHERE HallId=?",
            "DELETE FROM dbo.Seats WHERE HallId=?",
            "DELETE FROM dbo.Halls WHERE Id=?"
          };
          for (String sql : commands) {
            try (PreparedStatement statement = Database.prepare(connection, sql)) {
              statement.setInt(1, hallId);
              statement.executeUpdate();
            }
          }
        }
        for (int id : fixtureMovieIds) {
          try (PreparedStatement statement =
              Database.prepare(
                  connection, "DELETE FROM dbo.Movies WHERE Id=? AND Title IN (?,?)")) {
            bind(statement, id, tag, tag + "-unscheduled");
            statement.executeUpdate();
          }
        }
        for (String username : fixtureUsernames) {
          try (PreparedStatement statement =
              Database.prepare(
                  connection, "DELETE FROM dbo.AppUsers WHERE Username=? AND Role='CUSTOMER'")) {
            statement.setString(1, username);
            statement.executeUpdate();
          }
        }
        connection.commit();
      } catch (Exception exception) {
        connection.rollback();
        throw exception;
      }
    }
    System.out.println("Customer fixture removed: " + tag);
  }
}
