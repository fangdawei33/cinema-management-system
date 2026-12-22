import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

/** In-place upgrade for the original KingbaseES database. Never runs seed or reset scripts. */
class UpgradeKingbase {
  private static int count(Statement st, String sql) throws SQLException {
    try (ResultSet rs = st.executeQuery(sql)) {
      rs.next();
      return rs.getInt(1);
    }
  }

  private static List<Integer> totals(Statement st) throws SQLException {
    List<Integer> result = new ArrayList<>();
    for (String table :
        List.of("AppUsers", "Movies", "Halls", "Seats", "Shows", "Orders", "Tickets", "OrderLogs"))
      result.add(count(st, "SELECT COUNT(*) FROM public." + table));
    return result;
  }

  public static void main(String[] args) throws Exception {
    Console console = System.console();
    char[] secret =
        console == null
            ? new BufferedReader(new InputStreamReader(System.in)).readLine().toCharArray()
            : console.readPassword("KingbaseES system password: ");
    try (Connection c =
            DriverManager.getConnection(
                "jdbc:kingbase8://127.0.0.1:54321/cinema_db", "system", new String(secret));
        Statement st = c.createStatement()) {
      Arrays.fill(secret, '\0');
      c.setAutoCommit(false);
      try {
        st.setQueryTimeout(25);
        if (count(
                st,
                "SELECT COUNT(*) WHERE current_database()='cinema_db' AND"
                    + " current_setting('database_mode')='sqlserver'")
            != 1) throw new SQLException("Unexpected database or compatibility mode.");
        List<Integer> before = totals(st);
        st.execute("ALTER TABLE public.AppUsers DROP CONSTRAINT CK_AppUsers_Role");
        st.execute(
            """
            UPDATE public.AppUsers SET Username='viewer', DisplayName='演示用户', Role='CUSTOMER'
            WHERE Role='CASHIER' AND Username='cashier'
            AND NOT EXISTS(SELECT 1 FROM public.AppUsers WHERE Username='viewer')
            """);
        st.execute("UPDATE public.AppUsers SET Role='CUSTOMER',Active=0 WHERE Role='CASHIER'");
        st.execute(
            "ALTER TABLE public.AppUsers ADD CONSTRAINT CK_AppUsers_Role CHECK (Role IN"
                + " ('ADMIN','CUSTOMER'))");
        if (count(
                st,
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema='public' AND"
                    + " lower(table_name)='v_orderdetails' AND column_name='cashier'")
            > 0) st.execute("ALTER TABLE public.v_OrderDetails RENAME COLUMN cashier TO buyer");
        if (count(
                st,
                "SELECT count(*) FROM information_schema.columns WHERE table_schema='public' AND"
                    + " lower(table_name)='movies' AND lower(column_name)='active'")
            > 0) {
          st.execute("LOCK TABLE public.Movies IN ACCESS EXCLUSIVE MODE");
          if (count(st, "SELECT count(*) FROM public.Movies WHERE Active<>1") != 0)
            throw new SQLException(
                "Review disabled movies before upgrading. No changes committed.");
          st.execute("DROP PROCEDURE public.usp_SaveMovie(int,int,varchar,int,int)");
          st.execute("ALTER TABLE public.Movies DROP COLUMN Active");
        }
        if (count(
                st,
                "SELECT count(*) FROM sys_constraint WHERE conrelid='public.Seats'::regclass AND"
                    + " conname='UQ_Seats_Position'")
            > 0) {
          st.execute("ALTER TABLE public.Seats DROP CONSTRAINT Seats_pkey");
          st.execute("ALTER TABLE public.Seats DROP CONSTRAINT UQ_Seats_Position");
          st.execute(
              "ALTER TABLE public.Seats ADD CONSTRAINT PK_Seats_Position PRIMARY"
                  + " KEY(HallId,RowNo,ColNo)");
          st.execute("ALTER TABLE public.Seats ADD CONSTRAINT UQ_Seats_Id UNIQUE(Id)");
        }
        if (count(
                st,
                "SELECT count(*) FROM sys_constraint WHERE conrelid='public.Seats'::regclass AND"
                    + " contype='p' AND conname='PK_Seats_Position'")
            != 1) throw new SQLException("Unexpected seat key. No changes committed.");
        boolean test = count(st, "SELECT count(*) FROM sys_roles WHERE rolname='cinema_test'") > 0;
        for (String file : List.of("003_procedures", "005_permissions")) {
          for (String batch :
              Files.readString(Path.of("database/kingbase/" + file + ".sql"))
                  .split("(?im)^GO\\s*$")) {
            if (!batch.matches(
                "(?s).*public\\.usp_(RequireActor|SetUserActive|SellTickets|RefundOrder|SaveMovie|SaveShow|RegisterCustomer)\\b.*"))
              continue;
            if (file.startsWith("003")
                && !batch
                    .strip()
                    .matches(
                        "(?s)^CREATE OR ALTER PROCEDURE"
                            + " public\\.usp_(RequireActor|SetUserActive|SellTickets|RefundOrder|SaveMovie|SaveShow|RegisterCustomer)\\b.*"))
              continue;
            st.execute(batch);
          }
        }
        if (test)
          st.execute(
              "GRANT EXECUTE ON PROCEDURE public.usp_SetUserActive(int,int,int) TO cinema_test");
        if (test)
          st.execute(
              "GRANT EXECUTE ON PROCEDURE public.usp_SaveMovie(int,int,varchar,int) TO"
                  + " cinema_test");
        st.execute("SELECT buyer FROM public.v_OrderDetails WHERE 1=0");
        if (!before.equals(totals(st)))
          throw new SQLException("Row counts changed during migration.");
        if (Arrays.asList(args).contains("--check")) c.rollback();
        else c.commit();
        System.out.println(
            "Verified users, movies, halls, seats, shows, orders, tickets, logs: "
                + before
                + (Arrays.asList(args).contains("--check") ? " (dry run)" : " (committed)"));
      } catch (Exception e) {
        c.rollback();
        throw e;
      }
    } finally {
      Arrays.fill(secret, '\0');
    }
  }
}
