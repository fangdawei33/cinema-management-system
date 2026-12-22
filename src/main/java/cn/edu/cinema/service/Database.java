package cn.edu.cinema.service;

import com.kingbase8.ds.KBPoolingDataSource;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.util.Properties;
import java.util.regex.*;

/** JDBC configuration is local to the installation; never commit real credentials. */
public final class Database {
  private Database() {}

  private static final java.util.Map<String, KBPoolingDataSource> pools = new java.util.HashMap<>();

  // Reuse authenticated sessions without sharing a connection between Swing workers.
  private static synchronized KBPoolingDataSource pool(String url, String user, String password)
      throws SQLException {
    String key = url + "\n" + user;
    KBPoolingDataSource ds = pools.get(key);
    if (ds == null) {
      ds = new KBPoolingDataSource();
      ds.setDataSourceName("cinema-" + pools.size());
      ds.setUrl(url);
      ds.setUser(user);
      ds.setPassword(password);
      ds.setLoginTimeout(30);
      ds.setSocketTimeout(30);
      ds.setMaxConnections(6);

      pools.put(key, ds);
    }
    return ds;
  }

  public static boolean kingbase(Connection c) throws SQLException {
    return c.getMetaData().getURL().startsWith("jdbc:kingbase8:");
  }

  public static PreparedStatement prepare(Connection c, String sql) throws SQLException {
    if (kingbase(c))
      sql = sql.replace("dbo.", "public.").replace("SYSDATETIME()", "CURRENT_TIMESTAMP");
    return c.prepareStatement(sql);
  }

  // Kingbase wraps T-SQL THROW numbers inside the server message.
  private static final Pattern BUSINESS_ERROR = Pattern.compile("Msg (51[0-9]{3}),");

  public static int errorCode(SQLException e) {
    Matcher match = BUSINESS_ERROR.matcher(String.valueOf(e.getMessage()));
    return match.find() ? Integer.parseInt(match.group(1)) : e.getErrorCode();
  }

  public static String message(SQLException e) {
    return switch (errorCode(e)) {
      case 51001 -> "账号不可用或没有操作权限。";
      case 51003 -> "请输入影片名称、1 至 600 分钟的片长。";
      case 51004 -> "影片不存在。";
      case 51006 -> "影片已有排片记录，不能删除。";
      case 51007 -> "请输入影厅名称，行数范围 1 至 20，列数范围 1 至 30。";
      case 51008 -> "影厅名称已经存在。";
      case 51009 -> "影厅不存在。";
      case 51010 -> "影厅已有场次，不能删除或修改座位布局。";
      case 51011 -> "请选择有效座位状态。";
      case 51012 -> "座位不存在。";
      case 51013 -> "影厅已有场次记录，不能变更座位可用性，以保证历史容量一致。";
      case 51014 -> "只能安排未来场次。";
      case 51015 -> "票价须大于 0 且不超过 99999，清场间隔须为 0 至 120 分钟。";
      case 51016 -> "场次不存在。";
      case 51017 -> "已开场场次无法修改或删除。";
      case 51018 -> "该场次已有订单，不能修改或删除。";
      case 51019 -> "影片不存在。";
      case 51020 -> "影厅没有可用座位。";
      case 51021 -> "排片与已有场次冲突，请同时预留清场间隔。";
      case 51022 -> "请选择有效座位。";
      case 51023 -> "同一订单不能重复选择同一座位。";
      case 51024 -> "每笔订单最多选择 50 个座位。";
      case 51025 -> "场次已开场，不能售票。";
      case 51026 -> "所选座位不存在、已停用或不属于本场次影厅。";
      case 51027 -> "所选座位已被售出，请刷新座位图。";
      case 51029 -> "订单已经退票，不能重复退票。";
      case 51030 -> "场次已开场，不能退票。";
      case 51031 -> "订单不存在或无权退票。";
      case 51101 -> "注册信息无效，请检查账号、姓名和密码。";
      case 51103 -> "只能启用或停用用户账号。";
      case 51102 -> "账号已存在，请换一个账号或直接登录。";
      default -> {
        if (e.getSQLState() != null && e.getSQLState().startsWith("08"))
          yield "数据库连接失败，请检查实例是否已启动及连接配置。";
        yield e.getMessage();
      }
    };
  }

  public static Connection open() throws Exception {
    return open(Path.of(System.getProperty("cinema.config", "config/application.properties")));
  }

  public static Connection open(Path path) throws Exception {
    Properties config = new Properties();

    if (!Files.isRegularFile(path))
      throw new IOException(
          "缺少数据库配置，请复制 config/application.example.properties 为 application.properties。");
    try (Reader in = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
      config.load(in);
    }
    String url = System.getenv().getOrDefault("CINEMA_DB_URL", config.getProperty("db.url", ""));

    Properties props = new Properties();
    String user = System.getenv().getOrDefault("CINEMA_DB_USER", config.getProperty("db.user", ""));
    String password =
        System.getenv().getOrDefault("CINEMA_DB_PASSWORD", config.getProperty("db.password", ""));
    if (url.startsWith("jdbc:kingbase8:")) {
      if (password.isBlank()) throw new IOException("金仓账号缺少本地密码配置。");
      return pool(url, user, password).getConnection();
    }
    if (!url.startsWith("jdbc:sqlserver:")) throw new IOException("请配置金仓或 SQL Server JDBC 地址。");
    if (!user.isBlank()) {
      props.setProperty("user", user);
      props.setProperty("password", password);
    }
    props.setProperty("loginTimeout", "8");
    props.setProperty("socketTimeout", "20000");
    return DriverManager.getConnection(url, props);
  }
}
