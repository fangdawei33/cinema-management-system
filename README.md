# 电影院排片与售票管理系统

光影影院是一款面向单家影院的 Windows 桌面应用，使用 Java Swing、JDBC 和金仓 KingbaseES V9（SQL Server 兼容模式）。用户在线选座，管理员维护排片和处理订单。支付采用模拟确认。

| 身份 | 主要功能 |
| --- | --- |
| 用户 | 注册登录、按片名搜索、查询场次、选座购票、查看电子票、开场前整单退票 |
| 管理员 | 管理影片、影厅、座位、排片和用户，查询全部订单、代办退票、查看票房统计和订单日志 |

管理员没有购票入口。用户只能查看和退还自己的订单。

## 首次运行

在 Windows 上安装 JDK 17 或更高版本，确保能运行 `javac`，或设置 `JAVA_HOME`。以下命令都在项目根目录的 PowerShell 中执行。

1. 启动金仓 KingbaseES V9 实例，确认使用 **SQL Server 兼容模式**、UTF-8 和端口 `54321`。在 KStudio 中创建空数据库 `cinema_db`。
2. 确认实例中尚无 `cinema_app` 角色，项目中尚无 `config/application.properties`。将下面的安装路径换成实际的金仓安装目录，按提示在本机输入金仓 `system` 密码。

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Setup-Kingbase.ps1 -HomeDir 'D:\Kingbase\ES\V9'
```

3. 初始化成功后，双击 **启动系统.cmd**。以后启动只需保证数据库实例正在运行。

[初始化脚本](scripts/Setup-Kingbase.ps1) 会从金仓安装目录的 `Interface/jdbc/` 复制 `kingbase8-9.0.0.jar`，构建应用，执行 [金仓 SQL 脚本](database/kingbase/)，并自动生成本地连接配置。首次构建会下载 FlatLaf 3.6.1。离线构建可预先将 `flatlaf-3.6.1.jar` 放入 `lib/`。

**已有数据库时跳过初始化。** 保留原有配置。换电脑连接已有库时，将金仓驱动放入 `lib/`，将 [配置示例](config/application.example.properties) 复制为 `config/application.properties`，填写实际地址和应用账号的密码。请勿将本地配置提交到仓库。

## 试一次购票和退票

新库包含 3 部影片、2 个影厅和 6 场排片。首批场次安排在初始化次日，当天可从「即将上映」进入。两个演示账号的初始密码均为 `Cinema@2026`，仅用于本地演示。

1. 用 `viewer` 登录，打开影片，选择场次和两个座位，确认模拟付款。在「我的订单」查看电子票。
2. 再次打开同一场次，刚才的两个座位应显示为已售。回到「我的订单」办理整单退票，再次查看时两个座位应恢复可选。
3. 用 `admin` 登录，在「订单管理」按**下单日期**查询这笔订单，在「订单日志」查看状态变化。在「票房统计」按**放映日期**查询，已退票不计入净票房。

可选的扩展片单包含 12 部影片和 4 个影厅。仅在本地演示库运行以下命令。扩展场次全部结束后可将 `install` 换成 `extend` 续排，也可以由管理员手动排片。

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/DemoCatalog.ps1 -Mode install
```

## 数据库规则与检查

- 同一影厅的排片须预留清场时间。已有订单的场次不能修改或删除。
- 选座时不锁座。提交订单时，数据库检查场次、座位和票价，通过事务及唯一索引防止同场同座重复售出。
- 开场前可以整单退票。退票后保留订单和操作记录，座位可再次出售。
- 票房统计按放映日期汇总。净票房仅计有效票，上座率为有效票数除以所选场次的可售座位总数。

双击 **数据库验收.cmd** 可在本机演示库执行 18 项数据库检查，测试数据会回滚。也可以在 KStudio 分段执行 [8 组只读查询](database/kingbase/attendance_checks.sql)。部分查询依赖扩展片单或实际购退票记录。

修改源码后运行以下命令重新构建并启动。

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Build.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Run.ps1
```

完整集成测试见 [Test.ps1](scripts/Test.ps1)。运行前需为独立测试库准备 `.tools/test.properties`，使用具备清理测试数据和调整测试场次时间权限的测试账号。应用配置和测试配置应指向同一测试库。

## 代码目录

| 路径 | 内容 |
| --- | --- |
| [界面](src/main/java/cn/edu/cinema/ui/) | 影片浏览、选座、订单、后台管理和票房图表 |
| [业务服务](src/main/java/cn/edu/cinema/service/) | 登录、权限检查、数据库连接和业务查询 |
| [金仓数据库](database/kingbase/) | 表、索引、触发器、存储过程、演示数据、权限和视图 |
| [测试](src/test/java/cn/edu/cinema/) | 数据库检查、集成测试和界面测试 |

旧版 SQL Server 脚本保留在 `database/` 根目录，`scripts/Setup.ps1` 仅供旧版使用。金仓部署使用 `scripts/Setup-Kingbase.ps1`。旧版金仓库升级前请先备份，再用 `java -cp "lib/*" scripts/UpgradeKingbase.java --check` 试运行，确认无误后去掉 `--check` 执行迁移。
