namespace Aaltareeq.Domain.Entities;

public sealed class Rider
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public Guid UserId { get; set; }
    public User? User { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
    public List<Ride> Rides { get; set; } = [];
}
