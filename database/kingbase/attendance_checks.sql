-- 金仓 cinema_db，只读。KStudio 中每次选中一段 SQL 执行。演示数据会随购退票和日期变化。
-- Q1 核实数据库与样本规模
SELECT current_database() AS "数据库",CURRENT_TIMESTAMP AS "检查时间",
 (SELECT COUNT(*) FROM public.Movies) AS "影片",
 (SELECT COUNT(*) FROM public.Halls) AS "影厅",
 (SELECT COUNT(*) FROM public.Seats) AS "物理座位",
 (SELECT COUNT(*) FROM public.Seats WHERE Active=0) AS "停用座位",
 (SELECT COUNT(*) FROM public.Shows) AS "场次",
 (SELECT COUNT(*) FROM public.Orders) AS "订单",
 (SELECT COUNT(*) FROM public.Tickets) AS "票项",
 (SELECT COUNT(*) FROM public.OrderLogs) AS "状态日志";

-- Q2 用所有场次独立判断影片分类，和首页逐部比对。未排片的影片不展示。
SELECT m.Title AS "影片",MIN(s.StartTime) AS "首场",MAX(s.EndTime) AS "末场结束",
 CASE WHEN MAX(s.EndTime)<=CURRENT_TIMESTAMP THEN '往期放映'
      WHEN CAST(MIN(s.StartTime) AS date)>CAST(CURRENT_TIMESTAMP AS date) THEN '即将上映'
      ELSE '正在热映' END AS "首页分类"
FROM public.Movies m JOIN public.Shows s ON s.MovieId=m.Id
GROUP BY m.Id,m.Title ORDER BY 4,2;

-- Q3 查找第四厅的退票重售、满座和仅余一座场次。容量来自有效座位。
SELECT s.Id AS "场次号",m.Title AS "影片",s.StartTime AS "开场",s.Price AS "单价",
 v.capacity AS "容量",v.soldCount AS "累计售票",v.refundCount AS "已退",
 v.netTickets AS "有效",v.capacity-v.netTickets AS "空座",v.netRevenue AS "净票房",
 CAST(100.0*v.netTickets/NULLIF(v.capacity,0) AS decimal(6,2)) AS "上座率百分比"
FROM public.v_ShowSales v JOIN public.Shows s ON s.Id=v.ShowId
JOIN public.Halls h ON h.Id=s.HallId JOIN public.Movies m ON m.Id=s.MovieId
WHERE h.Name='四号臻享厅' AND (v.refundCount>0 OR v.capacity-v.netTickets<=1)
ORDER BY s.StartTime DESC;

-- Q4 查退票后同座再售。每行是一张票，关联原订单和新订单。
SELECT t.ShowId AS "场次号",s.RowNo AS "排",s.ColNo AS "座",
 t.OrderId AS "订单号",u.Username AS "购票人",o.Status AS "订单状态",t.Active AS "有效标志",t.Price AS "成交价"
FROM public.Tickets t JOIN public.Orders o ON o.Id=t.OrderId
JOIN public.Seats s ON s.Id=t.SeatId JOIN public.AppUsers u ON u.Id=o.UserId
WHERE EXISTS (SELECT 1 FROM public.Tickets old WHERE old.ShowId=t.ShowId AND old.SeatId=t.SeatId AND old.Active=0)
ORDER BY t.ShowId DESC,s.RowNo,s.ColNo,t.Id;

-- Q5 触发器的记录。注意代退时操作人与购票人不同。
SELECT o.Id AS "订单号",o.ShowId AS "场次号",ownerUser.Username AS "购票人",
 l.OldStatus AS "原状态",l.NewStatus AS "新状态",actor.Username AS "实际操作人",l.ChangedAt AS "操作时间"
FROM public.Orders o JOIN public.OrderLogs l ON l.OrderId=o.Id
JOIN public.AppUsers actor ON actor.Id=l.ActorId JOIN public.AppUsers ownerUser ON ownerUser.Id=o.UserId
WHERE o.Status='REFUNDED' ORDER BY o.Id DESC,l.Id;

-- Q6 最近的购退票和明细。下单时间与开场时间可分属不同日期。
SELECT d.id AS "订单号",d.movieTitle AS "片名",d.hallName AS "影厅",d.seats AS "座位",
 d.createdAt AS "下单时间",d.startTime AS "开场时间",d.totalAmount AS "订单原价",d.status AS "状态"
FROM public.v_OrderDetails d ORDER BY d.id DESC LIMIT 12;

-- Q7 独立重算经营统计。默认与管理端今天至七天后相同，含首尾日期。
WITH per_show AS (
 SELECT s.Id,s.MovieId,
  (SELECT COUNT(*) FROM public.Seats a WHERE a.HallId=s.HallId AND a.Active=1) AS cap,
  COUNT(t.Id) AS sold,COALESCE(SUM(t.Active),0) AS valid_count,
  COALESCE(SUM(t.Price*t.Active),0) AS revenue
 FROM public.Shows s LEFT JOIN public.Tickets t ON s.Id=t.ShowId
 WHERE s.StartTime>=CAST(CURRENT_TIMESTAMP AS date) AND s.StartTime<DATEADD(day,8,CAST(CURRENT_TIMESTAMP AS date))
 GROUP BY s.Id,s.MovieId,s.HallId
)
SELECT m.Title AS "影片",COUNT(*) AS "场数",SUM(sold) AS "累计售票",SUM(sold-valid_count) AS "退票",
 SUM(valid_count) AS "有效票",SUM(revenue) AS "净票房",SUM(cap) AS "总容量",
 CAST(100.0*SUM(valid_count)/NULLIF(SUM(cap),0) AS decimal(6,2)) AS "上座率百分比"
FROM per_show p JOIN public.Movies m ON m.Id=p.MovieId GROUP BY m.Id,m.Title ORDER BY 6 DESC,1;

-- Q8 数据一致性巡检。全部异常数都应为 0。检查现有数据，约束实际拦截另见自动化测试。
SELECT '01 同场同座多张有效票' AS "检查项", COUNT(*) AS "异常数" FROM
 (SELECT ShowId,SeatId FROM public.Tickets WHERE Active=1 GROUP BY ShowId,SeatId HAVING COUNT(*)>1) q
UNION ALL SELECT '02 同厅时间冲突含清场',COUNT(*) FROM public.Shows a JOIN public.Shows b
 ON a.HallId=b.HallId AND a.Id<b.Id AND a.StartTime<DATEADD(minute,b.CleanupMinutes,b.EndTime)
 AND b.StartTime<DATEADD(minute,a.CleanupMinutes,a.EndTime)
UNION ALL SELECT '03 空订单或总额不等于票价之和',COUNT(*) FROM
 (SELECT o.Id FROM public.Orders o LEFT JOIN public.Tickets t ON t.OrderId=o.Id
 GROUP BY o.Id,o.TotalAmount HAVING COUNT(t.Id)=0 OR SUM(t.Price)<>o.TotalAmount) q
UNION ALL SELECT '04 票项与订单状态不一致',COUNT(*) FROM public.Tickets t JOIN public.Orders o ON o.Id=t.OrderId
 WHERE (o.Status='PAID' AND t.Active<>1) OR (o.Status='REFUNDED' AND t.Active<>0)
UNION ALL SELECT '05 停用座位售票或跨厅出票',COUNT(*) FROM public.Tickets t JOIN public.Seats a ON a.Id=t.SeatId
 JOIN public.Shows s ON s.Id=t.ShowId WHERE a.Active=0 OR a.HallId<>s.HallId OR t.HallId<>s.HallId
UNION ALL SELECT '06 有效票超过容量',COUNT(*) FROM public.v_ShowSales WHERE netTickets>capacity
UNION ALL SELECT '07 订单日志缺失或重复',COUNT(*) FROM
 (SELECT o.Id FROM public.Orders o LEFT JOIN public.OrderLogs l ON l.OrderId=o.Id
 GROUP BY o.Id,o.Status HAVING COUNT(l.Id)<>CASE WHEN o.Status='PAID' THEN 1 ELSE 2 END
 OR SUM(CASE WHEN l.OldStatus IS NULL AND l.NewStatus='PAID' THEN 1 ELSE 0 END)<>1
 OR SUM(CASE WHEN l.OldStatus='PAID' AND l.NewStatus='REFUNDED' THEN 1 ELSE 0 END)<>CASE WHEN o.Status='PAID' THEN 0 ELSE 1 END) q
UNION ALL SELECT '08 影厅座位布局异常',COUNT(*) FROM
 (SELECT h.Id FROM public.Halls h LEFT JOIN public.Seats a ON a.HallId=h.Id
 GROUP BY h.Id,h.[RowCount],h.ColCount HAVING COUNT(a.Id)<>h.[RowCount]*h.ColCount
 OR MAX(a.RowNo)>h.[RowCount] OR MAX(a.ColNo)>h.ColCount) q
UNION ALL SELECT '09 票项与订单场次不一致',COUNT(*) FROM public.Tickets t JOIN public.Orders o ON o.Id=t.OrderId WHERE t.ShowId<>o.ShowId
UNION ALL SELECT '10 已退订单未记录退款时间',COUNT(*) FROM public.Orders WHERE Status='REFUNDED' AND RefundedAt IS NULL
ORDER BY 1;
