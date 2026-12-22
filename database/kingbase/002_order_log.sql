CREATE TRIGGER public.trg_OrderStatusLog ON public.Orders
AFTER INSERT, UPDATE AS
BEGIN
    INSERT INTO public.OrderLogs (OrderId, OldStatus, NewStatus, ActorId)
    SELECT i.Id, d.Status, i.Status, i.UpdatedBy
    FROM inserted i LEFT JOIN deleted d ON d.Id = i.Id
    WHERE d.Id IS NULL OR d.Status <> i.Status;
END;
