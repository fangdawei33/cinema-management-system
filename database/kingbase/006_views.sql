CREATE OR REPLACE VIEW public.v_ShowSales AS
SELECT sh.Id AS ShowId, sh.MovieId, sh.StartTime,
       (SELECT COUNT(*) FROM public.Seats s WHERE s.HallId=sh.HallId AND s.Active=1) AS capacity,
       COUNT(t.Id) AS soldCount,
       SUM(CASE WHEN t.Active=0 THEN 1 ELSE 0 END) AS refundCount,
       SUM(CASE WHEN t.Active=1 THEN 1 ELSE 0 END) AS netTickets,
       SUM(CASE WHEN t.Active=1 THEN t.Price ELSE 0 END) AS netRevenue
FROM public.Shows sh LEFT JOIN public.Tickets t ON t.ShowId=sh.Id
GROUP BY sh.Id,sh.MovieId,sh.HallId,sh.StartTime;
GO
CREATE OR REPLACE VIEW public.v_OrderDetails AS
SELECT o.Id AS id,m.Title AS movieTitle,h.Name AS hallName,sh.StartTime AS startTime,
       (SELECT STRING_AGG(CONCAT(s.RowNo,'排',s.ColNo,'座'),'、' ORDER BY s.RowNo,s.ColNo)
        FROM public.Tickets t JOIN public.Seats s ON s.Id=t.SeatId WHERE t.OrderId=o.Id) AS seats,
       o.TotalAmount AS totalAmount,o.Status AS status,o.CreatedAt AS createdAt,
       u.DisplayName AS buyer, o.UserId
FROM public.Orders o JOIN public.Shows sh ON sh.Id=o.ShowId
JOIN public.Movies m ON m.Id=sh.MovieId JOIN public.Halls h ON h.Id=sh.HallId
JOIN public.AppUsers u ON u.Id=o.UserId;
GO
GRANT SELECT ON public.v_ShowSales, public.v_OrderDetails TO cinema_app;
GO
