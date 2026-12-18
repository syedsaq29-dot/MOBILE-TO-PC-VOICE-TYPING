namespace Phone2PC.Core.Security;

public sealed class DeduplicationCache
{
    private readonly int _maxEntries;
    private readonly HashSet<string> _seen = new();
    private readonly Queue<string> _order = new();
    private readonly object _lock = new();

    public DeduplicationCache(int maxEntries = 2000)
    {
        _maxEntries = maxEntries;
    }

    public bool TryAccept(string messageId)
    {
        if (string.IsNullOrWhiteSpace(messageId)) return false;
        lock (_lock)
        {
            if (_seen.Contains(messageId)) return false;
            _seen.Add(messageId);
            _order.Enqueue(messageId);
            while (_order.Count > _maxEntries)
            {
                var oldest = _order.Dequeue();
                _seen.Remove(oldest);
            }
            return true;
        }
    }
}
