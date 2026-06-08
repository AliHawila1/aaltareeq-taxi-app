using Aaltareeq.Domain.Enums;

namespace Aaltareeq.Domain.Entities;

public sealed class Driver
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public Guid UserId { get; set; }
    public User? User { get; set; }
    public string DriverLicense { get; set; } = string.Empty;
    public DriverAvailabilityStatus AvailabilityStatus { get; set; } = DriverAvailabilityStatus.Offline;
    public decimal? CurrentLatitude { get; set; }
    public decimal? CurrentLongitude { get; set; }
    public int TotalTrips { get; set; }
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
    public List<Vehicle> Vehicles { get; set; } = [];
    public List<Ride> Rides { get; set; } = [];
}
