-- 在 cinema_db 内运行。cinema_app 仅供 Java 客户端使用。
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO cinema_app;
GRANT SELECT ON public.AppUsers, public.Movies, public.Halls, public.Seats, public.Shows, public.Orders, public.Tickets, public.OrderLogs TO cinema_app;
GRANT UPDATE (PasswordHash) ON public.AppUsers TO cinema_app;
GO
ALTER PROCEDURE public.usp_RequireActor(int,int) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_RequireActor(int,int) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_RequireActor(int,int) SECURITY DEFINER;
GO
ALTER PROCEDURE public.usp_AcquireLock(varchar) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_AcquireLock(varchar) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_AcquireLock(varchar) SECURITY DEFINER;
GO
ALTER PROCEDURE public.usp_SaveMovie(int,int,varchar,int) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_SaveMovie(int,int,varchar,int) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_SaveMovie(int,int,varchar,int) SECURITY DEFINER;
GO
GRANT EXECUTE ON PROCEDURE public.usp_SaveMovie(int,int,varchar,int) TO cinema_app;
GO
ALTER PROCEDURE public.usp_DeleteMovie(int,int) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_DeleteMovie(int,int) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_DeleteMovie(int,int) SECURITY DEFINER;
GO
GRANT EXECUTE ON PROCEDURE public.usp_DeleteMovie(int,int) TO cinema_app;
GO
ALTER PROCEDURE public.usp_SaveHall(int,int,varchar,int,int) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_SaveHall(int,int,varchar,int,int) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_SaveHall(int,int,varchar,int,int) SECURITY DEFINER;
GO
GRANT EXECUTE ON PROCEDURE public.usp_SaveHall(int,int,varchar,int,int) TO cinema_app;
GO
ALTER PROCEDURE public.usp_DeleteHall(int,int) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_DeleteHall(int,int) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_DeleteHall(int,int) SECURITY DEFINER;
GO
GRANT EXECUTE ON PROCEDURE public.usp_DeleteHall(int,int) TO cinema_app;
GO
ALTER PROCEDURE public.usp_SetSeatActive(int,int,int) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_SetSeatActive(int,int,int) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_SetSeatActive(int,int,int) SECURITY DEFINER;
GO
GRANT EXECUTE ON PROCEDURE public.usp_SetSeatActive(int,int,int) TO cinema_app;
GO
ALTER PROCEDURE public.usp_SaveShow(int,int,int,int,datetime2,numeric,int) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_SaveShow(int,int,int,int,datetime2,numeric,int) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_SaveShow(int,int,int,int,datetime2,numeric,int) SECURITY DEFINER;
GO
GRANT EXECUTE ON PROCEDURE public.usp_SaveShow(int,int,int,int,datetime2,numeric,int) TO cinema_app;
GO
ALTER PROCEDURE public.usp_DeleteShow(int,int) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_DeleteShow(int,int) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_DeleteShow(int,int) SECURITY DEFINER;
GO
GRANT EXECUTE ON PROCEDURE public.usp_DeleteShow(int,int) TO cinema_app;
GO
ALTER PROCEDURE public.usp_SellTickets(int,int,varchar) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_SellTickets(int,int,varchar) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_SellTickets(int,int,varchar) SECURITY DEFINER;
GO
GRANT EXECUTE ON PROCEDURE public.usp_SellTickets(int,int,varchar) TO cinema_app;
GO
ALTER PROCEDURE public.usp_RefundOrder(int,bigint) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_RefundOrder(int,bigint) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_RefundOrder(int,bigint) SECURITY DEFINER;
GO
GRANT EXECUTE ON PROCEDURE public.usp_RefundOrder(int,bigint) TO cinema_app;
GO
ALTER PROCEDURE public.usp_RegisterCustomer(varchar,varchar,varchar) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_RegisterCustomer(varchar,varchar,varchar) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_RegisterCustomer(varchar,varchar,varchar) SECURITY DEFINER;
GO
GRANT EXECUTE ON PROCEDURE public.usp_RegisterCustomer(varchar,varchar,varchar) TO cinema_app;
GO
GRANT SELECT ON SEQUENCE public.Orders_Id_seq, public.AppUsers_Id_seq TO cinema_app;
GO

ALTER PROCEDURE public.usp_SetUserActive(int,int,int) SET search_path TO sys,sys_catalog,public,pg_temp;
GO
REVOKE EXECUTE ON PROCEDURE public.usp_SetUserActive(int,int,int) FROM PUBLIC;
GO
ALTER PROCEDURE public.usp_SetUserActive(int,int,int) SECURITY DEFINER;
GO
GRANT EXECUTE ON PROCEDURE public.usp_SetUserActive(int,int,int) TO cinema_app;
GO
