CREATE OR ALTER PROCEDURE public.usp_SeedDemo AS
BEGIN
    IF EXISTS (SELECT 1 FROM public.AppUsers) THROW 51100,N'已初始化，拒绝重复写入。',1;
    INSERT INTO public.AppUsers(Username,PasswordHash,DisplayName,Role,Active) VALUES
    (N'admin',N'pbkdf2:210000:Y2luZW1hLWNvdXJzZS1kZW1vLXYx:mFABWtIaWjerrXQasXoK9/GpfLJIeIqzEEg6BWjjTC4=',N'影院管理员','ADMIN',1),
    (N'viewer',N'pbkdf2:210000:Y2luZW1hLWNvdXJzZS1kZW1vLXYx:mFABWtIaWjerrXQasXoK9/GpfLJIeIqzEEg6BWjjTC4=',N'演示用户','CUSTOMER',1);
    DECLARE @admin int=(SELECT Id FROM public.AppUsers WHERE Username=N'admin');
    EXEC public.usp_SaveMovie @admin,NULL,N'星海远航',120;
    EXEC public.usp_SaveMovie @admin,NULL,N'山城来信',105;
    EXEC public.usp_SaveMovie @admin,NULL,N'夏日回声',95;
    EXEC public.usp_SaveHall @admin,NULL,N'一号激光厅',8,10;
    EXEC public.usp_SaveHall @admin,NULL,N'二号舒享厅',6,8;
    DECLARE @hall1 int=(SELECT Id FROM public.Halls WHERE Name=N'一号激光厅'),
            @hall2 int=(SELECT Id FROM public.Halls WHERE Name=N'二号舒享厅'),
            @movie1 int=(SELECT Id FROM public.Movies WHERE Title=N'星海远航'),
            @movie2 int=(SELECT Id FROM public.Movies WHERE Title=N'山城来信'),
            @movie3 int=(SELECT Id FROM public.Movies WHERE Title=N'夏日回声'),
            @tomorrow datetime2(0)=DATEADD(day,1,CONVERT(datetime2(0),CONVERT(date,CURRENT_TIMESTAMP))),
            @time datetime2(0);
    SET @time=DATEADD(hour,10,@tomorrow);
    EXEC public.usp_SaveShow @admin,NULL,@movie1,@hall1,@time,45,15;
    EXEC public.usp_SaveShow @admin,NULL,@movie2,@hall2,@time,38,15;
    SET @time=DATEADD(hour,14,@tomorrow);
    EXEC public.usp_SaveShow @admin,NULL,@movie2,@hall1,@time,40,15;
    EXEC public.usp_SaveShow @admin,NULL,@movie3,@hall2,@time,35,15;
    SET @time=DATEADD(hour,18,@tomorrow);
    EXEC public.usp_SaveShow @admin,NULL,@movie3,@hall1,@time,42,15;
    EXEC public.usp_SaveShow @admin,NULL,@movie1,@hall2,@time,48,15;
END;
GO
EXEC public.usp_SeedDemo;
GO
DROP PROCEDURE public.usp_SeedDemo();
GO
