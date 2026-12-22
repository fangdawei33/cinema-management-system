CREATE OR ALTER PROCEDURE public.usp_RequireActor @ActorId int, @AdminOnly int = 0 AS
BEGIN
    IF NOT EXISTS (SELECT 1 FROM public.AppUsers WHERE Id=@ActorId AND Active=1 AND Role IN ('ADMIN','CUSTOMER')
       AND (@AdminOnly=0 OR Role='ADMIN'))
        THROW 51001, '账号不可用或没有操作权限。', 1;
END;
GO
CREATE OR ALTER PROCEDURE public.usp_AcquireLock @Resource varchar(255) AS
BEGIN
    DECLARE @r int;
    SELECT @r=1 FROM sys_advisory_xact_lock(31297,hashtext(@Resource));
END;
GO
CREATE OR ALTER PROCEDURE public.usp_SaveMovie
    @ActorId int, @Id int, @Title varchar(100), @DurationMinutes int
AS
BEGIN
    EXEC public.usp_RequireActor @ActorId, 1;
    IF char_length(LTRIM(RTRIM(COALESCE(@Title,''))))=0 OR @DurationMinutes IS NULL OR @DurationMinutes NOT BETWEEN 1 AND 600
        THROW 51003,'请输入影片名称、1 至 600 分钟的片长。',1;
    EXEC public.usp_AcquireLock 'cinema-config';
    IF @Id IS NULL
        INSERT INTO public.Movies(Title,DurationMinutes) VALUES(LTRIM(RTRIM(@Title)),@DurationMinutes);
    ELSE BEGIN
        IF NOT EXISTS(SELECT 1 FROM public.Movies WHERE Id=@Id) THROW 51004,'影片不存在。',1;
        -- 已排片场次的 EndTime 是排片时快照，不随片长修改而漂移。
        UPDATE public.Movies SET Title=LTRIM(RTRIM(@Title)),DurationMinutes=@DurationMinutes WHERE Id=@Id;
    END;
END;
GO
CREATE OR ALTER PROCEDURE public.usp_DeleteMovie @ActorId int,@Id int AS
BEGIN
    EXEC public.usp_RequireActor @ActorId,1;
    EXEC public.usp_AcquireLock 'cinema-config';
    IF EXISTS(SELECT 1 FROM public.Shows WHERE MovieId=@Id) THROW 51006,'影片已有排片记录，不能删除。',1;
    DELETE FROM public.Movies WHERE Id=@Id;
    IF @@ROWCOUNT=0 THROW 51004,'影片不存在。',1;
END;
GO
CREATE OR ALTER PROCEDURE public.usp_SaveHall
    @ActorId int,@Id int,@Name varchar(50),@RowCount int,@ColCount int
AS
BEGIN
    EXEC public.usp_RequireActor @ActorId,1;
    IF char_length(LTRIM(RTRIM(COALESCE(@Name,''))))=0 OR @RowCount IS NULL OR @ColCount IS NULL OR @RowCount NOT BETWEEN 1 AND 20 OR @ColCount NOT BETWEEN 1 AND 30
        THROW 51007,'请输入影厅名称，行数范围 1 至 20，列数范围 1 至 30。',1;
    EXEC public.usp_AcquireLock 'cinema-config';
    DECLARE @Generate int=0;
    IF EXISTS(SELECT 1 FROM public.Halls WHERE Name=LTRIM(RTRIM(@Name)) AND (@Id IS NULL OR Id<>@Id))
        THROW 51008,'影厅名称已经存在。',1;
    IF @Id IS NULL BEGIN
        INSERT INTO public.Halls(Name,[RowCount],ColCount) VALUES(LTRIM(RTRIM(@Name)),@RowCount,@ColCount);
        SET @Id=CONVERT(int,SCOPE_IDENTITY()); SET @Generate=1;
    END ELSE BEGIN
        IF NOT EXISTS(SELECT 1 FROM public.Halls WHERE Id=@Id) THROW 51009,'影厅不存在。',1;
        IF EXISTS(SELECT 1 FROM public.Halls WHERE Id=@Id AND ([RowCount]<>@RowCount OR ColCount<>@ColCount)) BEGIN
            IF EXISTS(SELECT 1 FROM public.Shows WHERE HallId=@Id) THROW 51010,'影厅已有场次记录，不能修改座位布局。',1;
            DELETE FROM public.Seats WHERE HallId=@Id; SET @Generate=1;
        END;
        UPDATE public.Halls SET Name=LTRIM(RTRIM(@Name)),[RowCount]=@RowCount,ColCount=@ColCount WHERE Id=@Id;
    END;
    IF @Generate=1 BEGIN
        INSERT INTO public.Seats(HallId,RowNo,ColNo,Active)
        SELECT @Id,r.n,c.n,1 FROM generate_series(1,@RowCount) AS r(n) CROSS JOIN generate_series(1,@ColCount) AS c(n);
    END;
END;
GO
CREATE OR ALTER PROCEDURE public.usp_DeleteHall @ActorId int,@Id int AS
BEGIN
    EXEC public.usp_RequireActor @ActorId,1;
    EXEC public.usp_AcquireLock 'cinema-config';
    IF EXISTS(SELECT 1 FROM public.Shows WHERE HallId=@Id) THROW 51010,'影厅已有场次记录，不能删除。',1;
    DELETE FROM public.Seats WHERE HallId=@Id;
    DELETE FROM public.Halls WHERE Id=@Id;
    IF @@ROWCOUNT=0 THROW 51009,'影厅不存在。',1;
END;
GO
CREATE OR ALTER PROCEDURE public.usp_SetSeatActive @ActorId int,@Id int,@Active int AS
BEGIN
    EXEC public.usp_RequireActor @ActorId,1;
    IF @Active IS NULL THROW 51011,'请选择有效座位状态。',1;
    EXEC public.usp_AcquireLock 'cinema-config';
    DECLARE @HallId int=(SELECT HallId FROM public.Seats WHERE Id=@Id);
    IF @HallId IS NULL THROW 51012,'座位不存在。',1;
    IF EXISTS(SELECT 1 FROM public.Shows WHERE HallId=@HallId)
        THROW 51013,'影厅已有场次记录，不能变更座位可用性，以保证历史容量一致。',1;
    UPDATE public.Seats SET Active=@Active WHERE Id=@Id;
END;
GO
CREATE OR ALTER PROCEDURE public.usp_SaveShow
    @ActorId int,@Id int,@MovieId int,@HallId int,@StartTime datetime2(0),@Price decimal(10,2),@CleanupMinutes int
AS
BEGIN
    EXEC public.usp_RequireActor @ActorId,1;
    IF @StartTime IS NULL OR @StartTime<=CURRENT_TIMESTAMP THROW 51014,'只能安排未来场次。',1;
    IF @Price IS NULL OR @Price<=0 OR @Price>99999 OR @CleanupMinutes IS NULL OR @CleanupMinutes NOT BETWEEN 0 AND 120
        THROW 51015,'票价须大于 0 且不超过 99999，清场间隔须为 0 至 120 分钟。',1;
    EXEC public.usp_AcquireLock 'cinema-config';
    DECLARE @resource varchar(255),@EndTime datetime2(0),@Duration int;
    IF @Id IS NOT NULL BEGIN
        SET @resource=CONCAT('show-',@Id);
        EXEC public.usp_AcquireLock @resource;
        IF NOT EXISTS(SELECT 1 FROM public.Shows WHERE Id=@Id) THROW 51016,'场次不存在。',1;
        IF EXISTS(SELECT 1 FROM public.Shows WHERE Id=@Id AND StartTime<=CURRENT_TIMESTAMP)
            THROW 51017,'已开场场次不能修改。',1;
        IF EXISTS(SELECT 1 FROM public.Orders WHERE ShowId=@Id) THROW 51018,'场次已有订单记录，不能修改。',1;
    END;
    SET @resource=CONCAT('hall-',@HallId);
    EXEC public.usp_AcquireLock @resource;
    SELECT @Duration=DurationMinutes FROM public.Movies WHERE Id=@MovieId;
    IF @Duration IS NULL THROW 51019,'影片不存在。',1;
    IF NOT EXISTS(SELECT 1 FROM public.Halls WHERE Id=@HallId) THROW 51009,'影厅不存在。',1;
    IF NOT EXISTS(SELECT 1 FROM public.Seats WHERE HallId=@HallId AND Active=1)
        THROW 51020,'影厅没有可用座位。',1;
    SET @EndTime=DATEADD(minute,@Duration,@StartTime);
    IF @StartTime<=CURRENT_TIMESTAMP THROW 51014,'只能安排未来场次。',1;
    IF EXISTS(SELECT 1 FROM public.Shows WHERE HallId=@HallId AND (@Id IS NULL OR Id<>@Id)
        AND StartTime<DATEADD(minute,@CleanupMinutes,@EndTime)
        AND DATEADD(minute,CleanupMinutes,EndTime)>@StartTime)
        THROW 51021,'排片与已有场次冲突，请同时预留清场间隔。',1;
    IF @Id IS NULL
        INSERT INTO public.Shows(MovieId,HallId,StartTime,EndTime,Price,CleanupMinutes)
        VALUES(@MovieId,@HallId,@StartTime,@EndTime,@Price,@CleanupMinutes);
    ELSE
        UPDATE public.Shows SET MovieId=@MovieId,HallId=@HallId,StartTime=@StartTime,EndTime=@EndTime,Price=@Price,CleanupMinutes=@CleanupMinutes WHERE Id=@Id;
END;
GO
CREATE OR ALTER PROCEDURE public.usp_DeleteShow @ActorId int,@Id int AS
BEGIN
    EXEC public.usp_RequireActor @ActorId,1;
    EXEC public.usp_AcquireLock 'cinema-config';
    DECLARE @resource varchar(255)=CONCAT('show-',@Id);
    EXEC public.usp_AcquireLock @resource;
    IF NOT EXISTS(SELECT 1 FROM public.Shows WHERE Id=@Id) THROW 51016,'场次不存在。',1;
    IF EXISTS(SELECT 1 FROM public.Shows WHERE Id=@Id AND StartTime<=CURRENT_TIMESTAMP)
        THROW 51017,'已开场场次不能删除。',1;
    IF EXISTS(SELECT 1 FROM public.Orders WHERE ShowId=@Id) THROW 51018,'场次已有订单记录，不能删除。',1;
    DELETE FROM public.Shows WHERE Id=@Id;
END;
GO
CREATE OR ALTER PROCEDURE public.usp_SellTickets
    @ActorId int,@ShowId int,@SeatIds varchar(1000)
AS
BEGIN
    IF NOT EXISTS (SELECT 1 FROM public.AppUsers WHERE Id=@ActorId AND Active=1 AND Role='CUSTOMER')
        THROW 51001,'仅已启用的用户可以购票。',1;
    IF @SeatIds IS NULL OR char_length(@SeatIds)=0 OR @SeatIds LIKE '%,,%' OR LEFT(@SeatIds,1)=',' OR RIGHT(@SeatIds,1)=','
        THROW 51022,'请选择有效座位。',1;
    IF EXISTS(SELECT 1 FROM unnest(string_to_array(@SeatIds,',')) AS ids(value) WHERE CAST(value AS int)<=0)
        THROW 51022,'座位编号无效。',1;
    IF EXISTS(SELECT CAST(value AS int) FROM unnest(string_to_array(@SeatIds,',')) AS ids(value) GROUP BY CAST(value AS int) HAVING COUNT(*)>1)
        THROW 51023,'同一订单不能重复选择同一座位。',1;
    IF (SELECT COUNT(*) FROM unnest(string_to_array(@SeatIds,',')) AS ids(value))>50 THROW 51024,'每笔订单最多选择 50 个座位。',1;
    DECLARE @resource varchar(255)=CONCAT('show-',@ShowId);
    EXEC public.usp_AcquireLock @resource;
    DECLARE @HallId int,@Price decimal(10,2),@StartTime datetime2(0),@OrderId bigint;
    SELECT @HallId=HallId,@Price=Price,@StartTime=StartTime FROM public.Shows WHERE Id=@ShowId;
    IF @HallId IS NULL THROW 51016,'场次不存在。',1;
    IF @StartTime<=CURRENT_TIMESTAMP THROW 51025,'场次已开场，不能售票。',1;
    IF EXISTS(SELECT 1 FROM (SELECT CAST(value AS int) AS SeatId FROM unnest(string_to_array(@SeatIds,',')) AS ids(value)) r LEFT JOIN public.Seats s ON s.Id=r.SeatId AND s.HallId=@HallId AND s.Active=1 WHERE s.Id IS NULL)
        THROW 51026,'所选座位不存在、已停用或不属于本场次影厅。',1;
    IF EXISTS(SELECT 1 FROM public.Tickets t JOIN (SELECT CAST(value AS int) AS SeatId FROM unnest(string_to_array(@SeatIds,',')) AS ids(value)) r ON r.SeatId=t.SeatId WHERE t.ShowId=@ShowId AND t.Active=1)
        THROW 51027,'所选座位已被售出，请刷新座位图。',1;
    INSERT INTO public.Orders(ShowId,UserId,TotalAmount,Status,UpdatedBy)
        SELECT @ShowId,@ActorId,@Price*COUNT(*),'PAID',@ActorId FROM unnest(string_to_array(@SeatIds,',')) AS ids(value);
    SET @OrderId=CONVERT(bigint,SCOPE_IDENTITY());
    INSERT INTO public.Tickets(OrderId,ShowId,SeatId,HallId,Price,Active)
        SELECT @OrderId,@ShowId,CAST(value AS int),@HallId,@Price,1 FROM unnest(string_to_array(@SeatIds,',')) AS ids(value);
    SELECT @OrderId AS OrderId;
END;
GO
CREATE OR ALTER PROCEDURE public.usp_RefundOrder @ActorId int,@OrderId bigint AS
BEGIN
    EXEC public.usp_RequireActor @ActorId,0;
    -- Administrators can assist with refunds. Customers can only refund their own orders.
    DECLARE @ShowId int=(SELECT o.ShowId FROM public.Orders o
        JOIN public.AppUsers u ON u.Id=@ActorId AND u.Active=1
        WHERE o.Id=@OrderId AND (u.Role='ADMIN' OR (u.Role='CUSTOMER' AND o.UserId=@ActorId)));
    IF @ShowId IS NULL THROW 51031,'订单不存在或无权退票。',1;
    DECLARE @resource varchar(255)=CONCAT('show-',@ShowId);
    EXEC public.usp_AcquireLock @resource;
    DECLARE @Status varchar(10),@StartTime datetime2(0);
    SELECT @Status=Status FROM public.Orders WHERE Id=@OrderId;
    IF @Status<>'PAID' THROW 51029,'订单已经退票，不能重复退票。',1;
    SELECT @StartTime=StartTime FROM public.Shows WHERE Id=@ShowId;
    IF @StartTime<=CURRENT_TIMESTAMP THROW 51030,'场次已开场，不能退票。',1;
    UPDATE public.Tickets SET Active=0 WHERE OrderId=@OrderId AND Active=1;
    UPDATE public.Orders SET Status='REFUNDED',RefundedAt=CURRENT_TIMESTAMP,UpdatedBy=@ActorId WHERE Id=@OrderId;
END;
GO
CREATE OR ALTER PROCEDURE public.usp_RegisterCustomer
    @Username varchar(4000), @DisplayName varchar(4000), @PasswordHash varchar(4000)
AS
BEGIN
    SET @Username=LTRIM(RTRIM(@Username));
    SET @DisplayName=LTRIM(RTRIM(@DisplayName));
    IF @Username IS NULL OR char_length(@Username) NOT BETWEEN 3 AND 30
       OR @Username ~ '[^A-Za-z0-9_]'
       OR @DisplayName IS NULL OR char_length(@DisplayName) NOT BETWEEN 1 AND 50
       OR @PasswordHash IS NULL OR char_length(@PasswordHash) NOT BETWEEN 70 AND 256
       OR @PasswordHash NOT LIKE 'pbkdf2:210000:%'
        THROW 51101,'注册信息无效，请检查账号、姓名和密码。',1;
    DECLARE @resource varchar(255)=CONCAT('register-',UPPER(@Username)),@UserId int;
    EXEC public.usp_AcquireLock @resource;
    IF EXISTS(SELECT 1 FROM public.AppUsers WHERE Username=@Username)
        THROW 51102,'账号已存在，请换一个账号或直接登录。',1;
    -- No role input is accepted: self-service registration cannot create staff accounts.
    INSERT INTO public.AppUsers(Username,PasswordHash,DisplayName,Role,Active)
        VALUES(@Username,@PasswordHash,@DisplayName,'CUSTOMER',1);
    SET @UserId=CONVERT(int,SCOPE_IDENTITY());
    SELECT @UserId AS UserId;
END;
GO

CREATE OR ALTER PROCEDURE public.usp_SetUserActive
    @ActorId int, @UserId int, @Active int
AS
BEGIN
    EXEC public.usp_RequireActor @ActorId,1;
    IF @Active IS NULL OR @Active NOT IN (0,1)
        OR NOT EXISTS (SELECT 1 FROM public.AppUsers WHERE Id=@UserId AND Role='CUSTOMER')
        THROW 51103,'只能启用或停用用户账号。',1;
    UPDATE public.AppUsers SET Active=@Active WHERE Id=@UserId AND Role='CUSTOMER';
END;
GO
