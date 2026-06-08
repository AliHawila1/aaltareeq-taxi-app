using Aaltareeq.Api.Hubs;
using Aaltareeq.Application.Common;
using Aaltareeq.Domain.Entities;
using Aaltareeq.Domain.Enums;
using Aaltareeq.Infrastructure.Persistence;
using Microsoft.AspNetCore.SignalR;
using Microsoft.EntityFrameworkCore;

namespace Aaltareeq.Api.Services;

public sealed class RideTrackingService(
    AaltareeqDbContext db,
    GoogleMapsService googleMaps,
    IHubContext<RideHub> hubContext)
{
    public const int DriverLocationIntervalSeconds = 10;
    public const int EtaRefreshIntervalSeconds = 30;
    private const double FallbackDrivingSpeedKmh = 30;

    public static string GroupName(Guid rideId) => $"ride:{rideId}";

    public async Task<Ride?> LoadRideWithPeopleAsync(Guid rideId, CancellationToken cancellationToken)
    {
        return await db.Rides
            .Include(x => x.Rider).ThenInclude(x => x!.User)
            .Include(x => x.Driver).ThenInclude(x => x!.User)
            .Include(x => x.Driver).ThenInclude(x => x!.Vehicles)
            .Include(x => x.Payment)
            .FirstOrDefaultAsync(x => x.Id == rideId, cancellationToken);
    }

    public async Task<bool> CanUserAccessRideAsync(
        Ride ride,
        Guid userId,
        bool isRider,
        bool isDriver,
        bool isAdmin,
        CancellationToken cancellationToken)
    {
        if (isAdmin)
        {
            return true;
        }

        if (isRider)
        {
            return await db.Riders.AnyAsync(x => x.Id == ride.RiderId && x.UserId == userId, cancellationToken);
        }

        if (isDriver)
        {
            return ride.DriverId is not null
                && await db.Drivers.AnyAsync(x => x.Id == ride.DriverId && x.UserId == userId, cancellationToken);
        }

        return false;
    }

    public async Task<Ride> UpdateDriverLocationAsync(
        Guid rideId,
        Guid driverUserId,
        decimal latitude,
        decimal longitude,
        CancellationToken cancellationToken)
    {
        var ride = await db.Rides
            .Include(x => x.Driver)
            .FirstOrDefaultAsync(x => x.Id == rideId, cancellationToken);
        if (ride?.Driver is null)
        {
            throw new InvalidOperationException("Ride was not found.");
        }

        if (ride.Driver.UserId != driverUserId)
        {
            throw new UnauthorizedAccessException("This driver cannot update the ride.");
        }

        if (ride.Status is RideStatus.Completed or RideStatus.Cancelled)
        {
            throw new InvalidOperationException("Completed or cancelled rides cannot update location.");
        }

        ride.DriverCurrentLatitude = latitude;
        ride.DriverCurrentLongitude = longitude;
        ride.Driver.CurrentLatitude = latitude;
        ride.Driver.CurrentLongitude = longitude;
        await UpdateEtaIfNeededAsync(ride, force: false, cancellationToken);
        await db.SaveChangesAsync(cancellationToken);

        var updatedRide = await LoadRideWithPeopleAsync(ride.Id, cancellationToken) ?? ride;
        await BroadcastRideAsync(updatedRide, cancellationToken);
        return updatedRide;
    }

    public async Task UpdateEtaIfNeededAsync(Ride ride, bool force, CancellationToken cancellationToken)
    {
        if (ride.Status is not (RideStatus.Accepted or RideStatus.InProgress))
        {
            ClearEta(ride);
            return;
        }

        var originLatitude = ride.DriverCurrentLatitude ?? ride.Driver?.CurrentLatitude;
        var originLongitude = ride.DriverCurrentLongitude ?? ride.Driver?.CurrentLongitude;
        if (originLatitude is null || originLongitude is null)
        {
            return;
        }

        var now = DateTimeOffset.UtcNow;
        if (!force
            && ride.EtaUpdatedAt is not null
            && now - ride.EtaUpdatedAt.Value < TimeSpan.FromSeconds(EtaRefreshIntervalSeconds))
        {
            return;
        }

        var destinationLatitude = ride.Status == RideStatus.Accepted
            ? ride.PickupLatitude
            : ride.DestinationLatitude;
        var destinationLongitude = ride.Status == RideStatus.Accepted
            ? ride.PickupLongitude
            : ride.DestinationLongitude;

        var route = await googleMaps.TryGetDrivingRouteAsync(
            originLatitude.Value,
            originLongitude.Value,
            destinationLatitude,
            destinationLongitude,
            cancellationToken) ?? googleMaps.CreateStraightLineFallback(
                originLatitude.Value,
                originLongitude.Value,
                destinationLatitude,
                destinationLongitude);

        ride.EtaDistanceMeters = route.DistanceMeters;
        ride.EtaSeconds = ParseGoogleDurationSeconds(route.Duration)
            ?? EstimateDrivingDurationSeconds(route.DistanceKm);
        ride.EtaUpdatedAt = now;
    }

    public void ClearEta(Ride ride)
    {
        ride.EtaSeconds = null;
        ride.EtaDistanceMeters = null;
        ride.EtaUpdatedAt = null;
    }

    public async Task BroadcastRideAsync(Ride ride, CancellationToken cancellationToken)
    {
        await hubContext.Clients
            .Group(GroupName(ride.Id))
            .SendAsync("RideUpdated", ToRealtimeUpdate(ride), cancellationToken);
    }

    public static RideRealtimeUpdate ToRealtimeUpdate(Ride ride)
    {
        return new RideRealtimeUpdate(
            ride.Id,
            ride.Rider is null ? null : new RiderRealtimeResponse(ToUserResponse(ride.Rider.User)),
            ride.Driver is null
                ? null
                : new DriverRealtimeResponse(
                    ride.Driver.Id,
                    ToUserResponse(ride.Driver.User),
                    ride.Driver.Vehicles
                        .Select(x => new VehicleRealtimeResponse(x.VehicleType, x.VehicleNumber))
                        .ToList(),
                    ride.Driver.AvailabilityStatus,
                    ride.Driver.TotalTrips,
                    null,
                    null),
            ride.PickupAddress,
            ride.PickupLatitude,
            ride.PickupLongitude,
            ride.DestinationAddress,
            ride.DestinationLatitude,
            ride.DestinationLongitude,
            ride.RiderCurrentLatitude,
            ride.RiderCurrentLongitude,
            ride.DriverCurrentLatitude,
            ride.DriverCurrentLongitude,
            ride.FareAmount,
            ride.EtaSeconds,
            ride.EtaDistanceMeters,
            ride.EtaUpdatedAt,
            ride.Status,
            ride.DriverRating,
            ride.RequestedAt,
            ride.CompletedAt,
            ride.CancelledAt);
    }

    private static UserRealtimeResponse? ToUserResponse(User? user)
    {
        return user is null ? null : new UserRealtimeResponse(user.FullName, user.PhoneNumber);
    }

    private static int? ParseGoogleDurationSeconds(string? duration)
    {
        if (string.IsNullOrWhiteSpace(duration) || !duration.EndsWith('s'))
        {
            return null;
        }

        return double.TryParse(
            duration[..^1],
            System.Globalization.NumberStyles.Float,
            System.Globalization.CultureInfo.InvariantCulture,
            out var seconds)
            ? Math.Max(0, (int)Math.Round(seconds))
            : null;
    }

    private static int EstimateDrivingDurationSeconds(double distanceKm)
    {
        if (distanceKm <= 0)
        {
            return 0;
        }

        return Math.Max(60, (int)Math.Round(distanceKm / FallbackDrivingSpeedKmh * 3600));
    }
}
