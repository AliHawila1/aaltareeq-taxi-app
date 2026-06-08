using Aaltareeq.Domain.Enums;

namespace Aaltareeq.Domain.Entities;

public sealed class Ride
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public Guid RiderId { get; set; }
    public Rider? Rider { get; set; }
    public Guid? DriverId { get; set; }
    public Driver? Driver { get; set; }
    public string PickupAddress { get; set; } = string.Empty;
    public decimal PickupLatitude { get; set; }
    public decimal PickupLongitude { get; set; }
    public string DestinationAddress { get; set; } = string.Empty;
    public decimal DestinationLatitude { get; set; }
    public decimal DestinationLongitude { get; set; }
    public decimal? RiderCurrentLatitude { get; set; }
    public decimal? RiderCurrentLongitude { get; set; }
    public decimal? DriverCurrentLatitude { get; set; }
    public decimal? DriverCurrentLongitude { get; set; }
    public decimal FareAmount { get; set; }
    public int? EtaSeconds { get; set; }
    public int? EtaDistanceMeters { get; set; }
    public DateTimeOffset? EtaUpdatedAt { get; set; }
    public RideStatus Status { get; set; } = RideStatus.Requested;
    public int? DriverRating { get; set; }
    public DateTimeOffset? DriverRatedAt { get; set; }
    public DateTimeOffset RequestedAt { get; set; } = DateTimeOffset.UtcNow;
    public DateTimeOffset? AcceptedAt { get; set; }
    public DateTimeOffset? StartedAt { get; set; }
    public DateTimeOffset? CompletedAt { get; set; }
    public DateTimeOffset? CancelledAt { get; set; }
    public Payment? Payment { get; set; }
}
