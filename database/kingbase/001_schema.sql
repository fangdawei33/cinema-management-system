-- KingbaseES V9 | cinema_db | 仅在首次初始化时整段执行
BEGIN TRANSACTION;
DO $check$
BEGIN
    IF current_database() <> 'cinema_db' THEN
        RAISE EXCEPTION '请先连接 cinema_db';
    END IF;
END;
$check$ LANGUAGE plpgsql;

CREATE TABLE public.AppUsers (
    Id int IDENTITY(1,1) PRIMARY KEY,
    Username varchar(50) NOT NULL UNIQUE,
    PasswordHash varchar(256) NOT NULL,
    DisplayName varchar(50) NOT NULL,
    Role varchar(10) NOT NULL CONSTRAINT CK_AppUsers_Role CHECK (Role IN ('ADMIN','CUSTOMER')),
    Active smallint NOT NULL DEFAULT 1 CHECK (Active IN (0, 1))
);

CREATE TABLE public.Movies (
    Id int IDENTITY(1,1) PRIMARY KEY,
    Title varchar(100) NOT NULL CHECK (char_length(LTRIM(RTRIM(Title))) > 0),
    DurationMinutes int NOT NULL CHECK (DurationMinutes BETWEEN 1 AND 600)
);

CREATE TABLE public.Halls (
    Id int IDENTITY(1,1) PRIMARY KEY,
    Name varchar(50) NOT NULL UNIQUE CHECK (char_length(LTRIM(RTRIM(Name))) > 0),
    RowCount int NOT NULL CHECK (RowCount BETWEEN 1 AND 20),
    ColCount int NOT NULL CHECK (ColCount BETWEEN 1 AND 30)
);

CREATE TABLE public.Seats (
    Id int IDENTITY(1,1) NOT NULL CONSTRAINT UQ_Seats_Id UNIQUE,
    HallId int NOT NULL REFERENCES public.Halls(Id),
    RowNo int NOT NULL CHECK (RowNo BETWEEN 1 AND 20),
    ColNo int NOT NULL CHECK (ColNo BETWEEN 1 AND 30),
    Active smallint NOT NULL DEFAULT 1 CHECK (Active IN (0, 1)),
    CONSTRAINT PK_Seats_Position PRIMARY KEY(HallId, RowNo, ColNo),
    CONSTRAINT UQ_Seats_Hall UNIQUE(Id, HallId)
);

CREATE TABLE public.Shows (
    Id int IDENTITY(1,1) PRIMARY KEY,
    MovieId int NOT NULL REFERENCES public.Movies(Id),
    HallId int NOT NULL REFERENCES public.Halls(Id),
    StartTime datetime2(0) NOT NULL,
    EndTime datetime2(0) NOT NULL,
    Price decimal(10,2) NOT NULL CHECK (Price > 0 AND Price <= 99999),
    CleanupMinutes int NOT NULL CHECK (CleanupMinutes BETWEEN 0 AND 120),
    CONSTRAINT CK_Shows_Time CHECK (EndTime > StartTime),
    CONSTRAINT UQ_Shows_Hall UNIQUE(Id, HallId)
);
CREATE INDEX IX_Shows_HallTime ON public.Shows(HallId, StartTime);
CREATE INDEX IX_Shows_MovieTime ON public.Shows(MovieId, StartTime);

CREATE TABLE public.Orders (
    Id bigint IDENTITY(1,1) PRIMARY KEY,
    ShowId int NOT NULL REFERENCES public.Shows(Id),
    UserId int NOT NULL REFERENCES public.AppUsers(Id),
    TotalAmount decimal(12,2) NOT NULL CHECK (TotalAmount > 0),
    Status varchar(10) NOT NULL CHECK (Status IN ('PAID','REFUNDED')),
    CreatedAt datetime2(0) NOT NULL CONSTRAINT DF_Orders_Created DEFAULT CURRENT_TIMESTAMP,
    RefundedAt datetime2(0) NULL,
    UpdatedBy int NOT NULL REFERENCES public.AppUsers(Id),
    CONSTRAINT CK_Orders_Refund CHECK ((Status = 'PAID' AND RefundedAt IS NULL) OR (Status = 'REFUNDED' AND RefundedAt IS NOT NULL)),
    CONSTRAINT UQ_Orders_Show UNIQUE(Id, ShowId)
);
CREATE INDEX IX_Orders_Show ON public.Orders(ShowId, Status);
CREATE INDEX IX_Orders_UserCreated ON public.Orders(UserId, CreatedAt);

CREATE TABLE public.Tickets (
    Id bigint IDENTITY(1,1) PRIMARY KEY,
    OrderId bigint NOT NULL,
    ShowId int NOT NULL,
    SeatId int NOT NULL,
    HallId int NOT NULL,
    Price decimal(10,2) NOT NULL CHECK (Price > 0),
    Active smallint NOT NULL DEFAULT 1 CHECK (Active IN (0, 1)),
    CONSTRAINT FK_Tickets_Order FOREIGN KEY(OrderId, ShowId) REFERENCES public.Orders(Id, ShowId),
    CONSTRAINT FK_Tickets_ShowHall FOREIGN KEY(ShowId, HallId) REFERENCES public.Shows(Id, HallId),
    CONSTRAINT FK_Tickets_SeatHall FOREIGN KEY(SeatId, HallId) REFERENCES public.Seats(Id, HallId),
    CONSTRAINT UQ_Tickets_OrderSeat UNIQUE(OrderId, SeatId)
);
CREATE UNIQUE INDEX UX_Tickets_ActiveSeat ON public.Tickets(ShowId, SeatId) WHERE Active = 1;
CREATE INDEX IX_Tickets_Order ON public.Tickets(OrderId);

CREATE TABLE public.OrderLogs (
    Id bigint IDENTITY(1,1) PRIMARY KEY,
    OrderId bigint NOT NULL REFERENCES public.Orders(Id),
    OldStatus varchar(10) NULL,
    NewStatus varchar(10) NOT NULL,
    ChangedAt datetime2(0) NOT NULL CONSTRAINT DF_OrderLogs_Time DEFAULT CURRENT_TIMESTAMP,
    ActorId int NOT NULL REFERENCES public.AppUsers(Id)
);

COMMIT;
