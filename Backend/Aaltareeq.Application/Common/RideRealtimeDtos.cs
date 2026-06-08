using Aaltareeq.Domain.Enums;

namespace Aaltareeq.Application.Common;

public sealed record RideRealtimeUpdate(
    Guid Id,
    RiderRealtimeResponse? Rider,
    DriverRealtimeResponse? Driver,
    string PickupAddress,
    decimal PickupLatitude,
    decimal PickupLongitude,
    string DestinationAddress,
    decimal DestinationLatitude,
    decimal DestinationLongitude,
    decimal? RiderCurrentLatitude,
    decimal? RiderCurrentLongitude,
    decimal? DriverCurrentLatitude,
    decimal? DriverCurrentLongitude,
    decimal FareAmount,
    int? EtaSeconds,
    int? EtaDistanceMeters,
    DateTimeOffset? EtaUpdatedAt,
    RideStatus Status,
    int? DriverRating,
    DateTimeOffset RequestedAt,
    DateTimeOffset? CompletedAt,
    DateTimeOffset? CancelledAt);

public sealed record RiderRealtimeResponse(UserRealtimeResponse? User);

public sealed record DriverRealtimeResponse(
    Guid? Id,
    UserRealtimeResponse? User,
    IReadOnlyList<VehicleRealtimeResponse>? Vehicles,
    DriverAvailabilityStatus? AvailabilityStatus,
    int? TotalTrips,
    double? AverageRating,
    int? RatingCount);

public sealed record UserRealtimeResponse(string? FullName, string? PhoneNumber);

public sealed record VehicleRealtimeResponse(string? VehicleType, string? VehicleNumber);
