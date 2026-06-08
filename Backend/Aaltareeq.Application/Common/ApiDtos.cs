using Aaltareeq.Domain.Enums;

namespace Aaltareeq.Application.Common;

public sealed record LoginRequest(string Identifier, string Password, UserRole Role);

public sealed record RegisterRequest(
    string FullName,
    string? Email,
    string? PhoneNumber,
    string Password,
    UserRole Role,
    string? DriverLicense,
    string? VehicleType,
    string? VehicleNumber);

public sealed record AuthResponse(string Token, Guid UserId, UserRole Role, string FullName, string? PhoneNumber);

public sealed record UpdateProfileRequest(string FullName, string? PhoneNumber);

public sealed record RideEstimateRequest(
    decimal PickupLatitude,
    decimal PickupLongitude,
    decimal DestinationLatitude,
    decimal DestinationLongitude);

public sealed record RideEstimateResponse(decimal FareAmount, double DistanceKm);

public sealed record RouteSummaryResponse(
    int DistanceMeters,
    double DistanceKm,
    string? Duration,
    string? EncodedPolyline,
    string DataSource);

public sealed record LocationUpdateRequest(decimal Latitude, decimal Longitude);

public sealed record RateDriverRequest(int Rating);

public sealed record CreateRideRequest(
    string PickupAddress,
    decimal PickupLatitude,
    decimal PickupLongitude,
    string DestinationAddress,
    decimal DestinationLatitude,
    decimal DestinationLongitude);

public sealed record SetDriverStatusRequest(DriverAvailabilityStatus Status, decimal? Latitude, decimal? Longitude);

public sealed record SetDeviceTokenRequest(string Token);
