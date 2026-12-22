import java.io.Console;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

/** For an empty local cinema_db in SQL Server compatibility mode. Never store the DBA password. */
class InitKingbase {
  public static void main(String[] args) throws Exception {
    String url = "jdbc:kingbase8://127.0.0.1:54321/cinema_db";
    Path config = Path.of("config/application.properties");
    if (Files.exists(config)) throw new IllegalStateException("Local configuration exists.");
    Console console = System.console();
    if (console == null) throw new IllegalStateException("Use an interactive console.");
    char[] secret = console.readPassword("KingbaseES system password: ");
    String password = UUID.randomUUID().toString().replace("-", "") + "Q9k";
    try (Connection c = DriverManager.getConnection(url, "system", new String(secret));
        Statement st = c.createStatement()) {
      Arrays.fill(secret, '\0');
      try (ResultSet r = st.executeQuery(
          "SELECT current_database(),current_setting('database_mode'),"
          + "(SELECT count(*) FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE'),"
          + "(SELECT count(*) FROM sys_roles WHERE rolname='cinema_app')")) {
        if (!r.next() || !"cinema_db".equals(r.getString(1)) || !"sqlserver".equals(r.getString(2))
            || r.getInt(3)!=0 || r.getInt(4)!=0)
          throw new SQLException("Expected empty cinema_db, sqlserver mode and no cinema_app role.");
      }
      c.setAutoCommit(false);
      try {
        st.execute("CREATE ROLE cinema_app LOGIN PASSWORD '"+password+"' NOSUPERUSER NOCREATEDB NOCREATEROLE");
        for (String name : List.of("001_schema","002_order_log","003_procedures","004_seed",
            "005_permissions","006_views")) {
          String sql = Files.readString(Path.of("database/kingbase/"+name+".sql"));
          if (name.equals("001_schema"))
            sql = sql.replace("BEGIN TRANSACTION;", "").replace("COMMIT;", "");
          for (String batch : sql.split("(?im)^GO\\s*$")) if (!batch.isBlank()) st.execute(batch);
          System.out.println(name);
        }
        Files.writeString(config, "db.url="+url+"\ndb.user=cinema_app\ndb.password="+password+"\n",
            StandardOpenOption.CREATE_NEW);
        c.commit();
      } catch (Exception e) {
        c.rollback();
        throw e;
      }
    } finally {
      Arrays.fill(secret, '\0');
    }
  }
}
