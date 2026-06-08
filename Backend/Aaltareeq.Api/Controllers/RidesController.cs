using System.Security.Claims;
using Aaltareeq.Application.Common;
using Aaltareeq.Api.Services;
using Aaltareeq.Domain.Entities;
using Aaltareeq.Domain.Enums;
using Aaltareeq.Infrastructure.Persistence;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace Aaltareeq.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
[Authorize]
public sealed class RidesController(
    AaltareeqDbContext db,
    GoogleMapsService googleMaps,
    RideTrackingService rideTracking,
    PushNotificationService pushNotifications) : ControllerBase
{
    private const decimal FarePerKmLbp = 50_000m;

    [HttpPost("estimate")]
    [Authorize(Roles = "Rider")]
    public async Task<ActionResult<RideEstimateResponse>> Estimate(RideEstimateRequest request, CancellationToken cancellationToken)
    {
        var route = await googleMaps.TryGetDrivingRouteAsync(
            request.PickupLatitude,
            request.PickupLongitude,
            request.DestinationLatitude,
            request.DestinationLongitude,
            cancellationToken) ?? googleMaps.CreateStraightLineFallback(
                request.PickupLatitude,
                request.PickupLongitude,
                request.DestinationLatitude,
                request.DestinationLongitude);

        var distanceKm = route.DistanceKm;
        var fare = CalculateFare(distanceKm);
        return Ok(new RideEstimateResponse(fare, Math.Round(distanceKm, 2)));
    }

    [HttpPost]
    [Authorize(Roles = "Rider")]
    public async Task<ActionResult> Create(CreateRideRequest request, CancellationToken cancellationToken)
    {
        var rider = await db.Riders.FirstOrDefaultAsync(x => x.UserId == CurrentUserId(), cancellationToken);
        if (rider is null)
        {
            return NotFound("Rider profile was not found.");
        }

        var existingOpenRide = await db.Rides
            .Where(x => x.RiderId == rider.Id
                && (x.Status == RideStatus.Requested
                    || x.Status == RideStatus.Accepted
                    || x.Status == RideStatus.InProgress))
            .OrderByDescending(x => x.RequestedAt)
            .FirstOrDefaultAsync(cancellationToken);
        if (existingOpenRide is not null)
        {
            return Conflict("You already have an active ride. Complete or cancel it before requesting another one.");
        }

        var notificationDriver = await FindNearestDriver(request.PickupLatitude, request.PickupLongitude, cancellationToken);
        var route = await googleMaps.TryGetDrivingRouteAsync(
            request.PickupLatitude,
            request.PickupLongitude,
            request.DestinationLatitude,
            request.DestinationLongitude,
            cancellationToken) ?? googleMaps.CreateStraightLineFallback(
                request.PickupLatitude,
                request.PickupLongitude,
                request.DestinationLatitude,
                request.DestinationLongitude);
        var distanceKm = route.DistanceKm;
        var fare = CalculateFare(distanceKm);

        var ride = new Ride
        {
            RiderId = rider.Id,
            PickupAddress = request.PickupAddress,
            PickupLatitude = request.PickupLatitude,
            PickupLongitude = request.PickupLongitude,
            DestinationAddress = request.DestinationAddress,
            DestinationLatitude = request.DestinationLatitude,
            DestinationLongitude = request.DestinationLongitude,
            RiderCurrentLatitude = request.PickupLatitude,
            RiderCurrentLongitude = request.PickupLongitude,
            FareAmount = fare,
            Status = RideStatus.Requested
        };

        db.Rides.Add(ride);
        db.Payments.Add(new Payment { Ride = ride, Amount = fare });
        if (notificationDriver?.UserId is not null)
        {
            db.Notifications.Add(new Notification
            {
                UserId = notificationDriver.UserId,
                Title = "New nearby ride",
                Body = $"Pickup: {request.PickupAddress}. Destination: {request.DestinationAddress}."
            });
        }

        await db.SaveChangesAsync(cancellationToken);

        if (notificationDriver?.UserId is not null)
        {
            var driverUser = await db.Users.FirstOrDefaultAsync(x => x.Id == notificationDriver.UserId, cancellationToken);
            await pushNotifications.SendAsync(
                driverUser,
                "New nearby ride",
                $"Pickup: {request.PickupAddress}. Fare: {fare:N0} LBP",
                new Dictionary<string, string>
                {
                    ["type"] = "new_ride",
                    ["rideId"] = ride.Id.ToString(),
                    ["pickupAddress"] = request.PickupAddress,
                    ["destinationAddress"] = request.DestinationAddress
                });
        }

        return CreatedAtAction(nameof(Get), new { id = ride.Id }, ride);
    }

    [HttpGet("active")]
    public async Task<ActionResult> Active(CancellationToken cancellationToken)
    {
        var query = db.Rides
            .Include(x => x.Rider).ThenInclude(x => x!.User)
            .Include(x => x.Driver).ThenInclude(x => x!.User)
            .Include(x => x.Payment)
            .Where(x => x.Status == RideStatus.Requested
                || x.Status == RideStatus.Accepted
                || x.Status == RideStatus.InProgress);

        var userId = CurrentUserId();
        Ride? ride = null;
        if (User.IsInRole("Rider"))
        {
            var rider = await db.Riders.FirstOrDefaultAsync(x => x.UserId == userId, cancellationToken);
            if (rider is null)
            {
                return NoContent();
            }

            var latestClosedAt = await db.Rides
                .Where(x => x.RiderId == rider.Id
                    && (x.Status == RideStatus.Completed || x.Status == RideStatus.Cancelled))
                .MaxAsync(x => (DateTimeOffset?)((x.CompletedAt ?? x.CancelledAt) ?? x.RequestedAt), cancellationToken);

            ride = await query
                .Where(x => x.RiderId == rider.Id
                    && (latestClosedAt == null || x.RequestedAt > latestClosedAt))
                .OrderByDescending(x => x.RequestedAt)
                .FirstOrDefaultAsync(cancellationToken);
        }
        else if (User.IsInRole("Driver"))
        {
            ride = await query
                .Where(x => x.Driver != null && x.Driver.UserId == userId)
                .OrderByDescending(x => x.RequestedAt)
                .FirstOrDefaultAsync(cancellationToken);
        }

        return ride is null ? NoContent() : Ok(ride);
    }

    [HttpGet("pending-rating")]
    [Authorize(Roles = "Rider")]
    public async Task<ActionResult> PendingRating(CancellationToken cancellationToken)
    {
        var userId = CurrentUserId();
        var ride = await db.Rides
            .Include(x => x.Rider).ThenInclude(x => x!.User)
            .Include(x => x.Driver).ThenInclude(x => x!.User)
            .Include(x => x.Payment)
            .Where(x => x.Status == RideStatus.Completed
                && x.DriverId != null
                && x.DriverRating == null
                && x.Rider != null
                && x.Rider.UserId == userId)
            .OrderByDescending(x => x.CompletedAt)
            .FirstOrDefaultAsync(cancellationToken);

        return ride is null ? NoContent() : Ok(ride);
    }

    [HttpGet("history")]
    [Authorize(Roles = "Rider")]
    public async Task<ActionResult> History(CancellationToken cancellationToken)
    {
        var userId = CurrentUserId();
        var rider = await db.Riders.FirstOrDefaultAsync(x => x.UserId == userId, cancellationToken);
        if (rider is null)
        {
            return NotFound("Rider profile was not found.");
        }

        var rides = await db.Rides
            .Include(x => x.Rider).ThenInclude(x => x!.User)
            .Include(x => x.Driver).ThenInclude(x => x!.User)
            .Include(x => x.Payment)
            .Where(x => x.RiderId == rider.Id
                && (x.Status == RideStatus.Completed
                    || x.Status == RideStatus.Cancelled
                    || (x.Payment != null && x.Payment.Status == PaymentStatus.Paid)))
            .OrderByDescending(x => x.CompletedAt
                ?? (x.Payment != null ? x.Payment.PaidAt : null)
                ?? x.CancelledAt
                ?? x.RequestedAt)
            .ToListAsync(cancellationToken);

        return Ok(rides);
    }

    [HttpGet("{id:guid}")]
    public async Task<ActionResult> Get(Guid id, CancellationToken cancellationToken)
    {
        var ride = await db.Rides
            .Include(x => x.Rider).ThenInclude(x => x!.User)
            .Include(x => x.Driver).ThenInclude(x => x!.User)
            .Include(x => x.Payment)
            .FirstOrDefaultAsync(x => x.Id == id, cancellationToken);

        if (ride is null)
        {
            return NotFound();
        }

        return await CanAccessRideAsync(ride, cancellationToken) ? Ok(ride) : Forbid();
    }

    [HttpPost("{id:guid}/accept")]
    [Authorize(Roles = "Driver")]
    public async Task<ActionResult> Accept(Guid id, CancellationToken cancellationToken)
    {
        var driver = await db.Drivers.FirstOrDefaultAsync(x => x.UserId == CurrentUserId(), cancellationToken);
        var ride = await db.Rides.FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (driver is null || ride is null)
        {
            return NotFound();
        }

        if (ride.Status != RideStatus.Requested)
        {
            return BadRequest("Only requested rides can be accepted.");
        }

        if (await db.Rides.AnyAsync(x => x.DriverId == driver.Id
            && x.Id != ride.Id
            && (x.Status == RideStatus.Accepted || x.Status == RideStatus.InProgress), cancellationToken))
        {
            return Conflict("Complete your active trip before accepting another ride.");
        }

        if (ride.DriverId is not null && ride.DriverId != driver.Id)
        {
            return Forbid();
        }

        ride.DriverId = driver.Id;
        if (driver.CurrentLatitude is not null && driver.CurrentLongitude is not null)
        {
            ride.DriverCurrentLatitude = driver.CurrentLatitude;
            ride.DriverCurrentLongitude = driver.CurrentLongitude;
        }
        ride.Status = RideStatus.Accepted;
        ride.AcceptedAt = DateTimeOffset.UtcNow;
        driver.AvailabilityStatus = DriverAvailabilityStatus.Busy;
        await rideTracking.UpdateEtaIfNeededAsync(ride, force: true, cancellationToken);
        var rider = await db.Riders.Include(x => x.User).FirstOrDefaultAsync(x => x.Id == ride.RiderId, cancellationToken);
        if (rider?.UserId is not null)
        {
            db.Notifications.Add(new Notification
            {
                UserId = rider.UserId,
                Title = "Driver accepted",
                Body = "Your driver accepted the ride and is on the way."
            });
        }

        await db.SaveChangesAsync(cancellationToken);
        var acceptedRide = await rideTracking.LoadRideWithPeopleAsync(ride.Id, cancellationToken) ?? ride;
        await rideTracking.BroadcastRideAsync(acceptedRide, cancellationToken);

        await pushNotifications.SendAsync(
            rider?.User,
            "Driver accepted",
            "Your driver accepted the ride and is on the way.",
            new Dictionary<string, string>
            {
                ["type"] = "ride_accepted",
                ["rideId"] = ride.Id.ToString()
            });

        return Ok(acceptedRide);
    }

    [HttpPost("{id:guid}/reject")]
    [Authorize(Roles = "Driver")]
    public async Task<ActionResult> Reject(Guid id, CancellationToken cancellationToken)
    {
        var driver = await db.Drivers.FirstOrDefaultAsync(x => x.UserId == CurrentUserId(), cancellationToken);
        if (driver is null)
        {
            return NotFound();
        }

        var ride = await db.Rides.FirstOrDefaultAsync(x => x.Id == id && x.DriverId == driver.Id, cancellationToken);
        if (ride is null)
        {
            return NotFound();
        }

        if (ride.Status != RideStatus.Requested)
        {
            return BadRequest("Only requested rides can be rejected.");
        }

        ride.DriverId = null;
        await db.SaveChangesAsync(cancellationToken);
        return Ok(ride);
    }

    [HttpPost("{id:guid}/start")]
    [Authorize(Roles = "Driver")]
    public async Task<ActionResult> Start(Guid id, CancellationToken cancellationToken)
    {
        var driver = await db.Drivers.FirstOrDefaultAsync(x => x.UserId == CurrentUserId(), cancellationToken);
        var ride = await db.Rides.FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (driver is null || ride is null)
        {
            return NotFound();
        }

        if (ride.DriverId != driver.Id)
        {
            return Forbid();
        }

        if (ride.Status != RideStatus.Accepted)
        {
            return BadRequest("Only accepted rides can be started.");
        }

        ride.Status = RideStatus.InProgress;
        ride.StartedAt = DateTimeOffset.UtcNow;
        await rideTracking.UpdateEtaIfNeededAsync(ride, force: true, cancellationToken);
        await db.SaveChangesAsync(cancellationToken);
        var startedRide = await rideTracking.LoadRideWithPeopleAsync(ride.Id, cancellationToken) ?? ride;
        await rideTracking.BroadcastRideAsync(startedRide, cancellationToken);
        return Ok(startedRide);
    }

    [HttpPost("{id:guid}/complete")]
    [Authorize(Roles = "Driver")]
    public async Task<ActionResult> Complete(Guid id, CancellationToken cancellationToken)
    {
        var driver = await db.Drivers.FirstOrDefaultAsync(x => x.UserId == CurrentUserId(), cancellationToken);
        var ride = await db.Rides.Include(x => x.Payment).FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (driver is null || ride is null)
        {
            return NotFound();
        }

        if (ride.DriverId != driver.Id)
        {
            return Forbid();
        }

        if (ride.Status != RideStatus.Accepted && ride.Status != RideStatus.InProgress)
        {
            return BadRequest("Only accepted or in-progress rides can be completed.");
        }

        ride.Status = RideStatus.Completed;
        ride.StartedAt ??= DateTimeOffset.UtcNow;
        ride.CompletedAt = DateTimeOffset.UtcNow;
        rideTracking.ClearEta(ride);
        if (ride.Payment is not null)
        {
            ride.Payment.Status = PaymentStatus.Paid;
            ride.Payment.PaidAt = DateTimeOffset.UtcNow;
        }

        driver.TotalTrips += 1;
        driver.AvailabilityStatus = DriverAvailabilityStatus.Online;

        await db.SaveChangesAsync(cancellationToken);
        var completedRide = await rideTracking.LoadRideWithPeopleAsync(ride.Id, cancellationToken) ?? ride;
        await rideTracking.BroadcastRideAsync(completedRide, cancellationToken);
        return Ok(completedRide);
    }

    [HttpPut("{id:guid}/rider-location")]
    [Authorize(Roles = "Rider")]
    public async Task<ActionResult> UpdateRiderLocation(Guid id, LocationUpdateRequest request, CancellationToken cancellationToken)
    {
        var ride = await db.Rides.Include(x => x.Rider).FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (ride?.Rider is null)
        {
            return NotFound();
        }

        if (ride.Rider.UserId != CurrentUserId())
        {
            return Forbid();
        }

        if (ride.Status is RideStatus.Completed or RideStatus.Cancelled)
        {
            return BadRequest("Completed or cancelled rides cannot update location.");
        }

        ride.RiderCurrentLatitude = request.Latitude;
        ride.RiderCurrentLongitude = request.Longitude;
        await db.SaveChangesAsync(cancellationToken);
        var updatedRide = await rideTracking.LoadRideWithPeopleAsync(ride.Id, cancellationToken) ?? ride;
        await rideTracking.BroadcastRideAsync(updatedRide, cancellationToken);
        return Ok(updatedRide);
    }

    [HttpPut("{id:guid}/driver-location")]
    [Authorize(Roles = "Driver")]
    public async Task<ActionResult> UpdateDriverLocation(Guid id, LocationUpdateRequest request, CancellationToken cancellationToken)
    {
        var ride = await db.Rides.Include(x => x.Driver).FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (ride?.Driver is null)
        {
            return NotFound();
        }

        if (ride.Driver.UserId != CurrentUserId())
        {
            return Forbid();
        }

        if (ride.Status is RideStatus.Completed or RideStatus.Cancelled)
        {
            return BadRequest("Completed or cancelled rides cannot update location.");
        }

        ride.DriverCurrentLatitude = request.Latitude;
        ride.DriverCurrentLongitude = request.Longitude;
        ride.Driver.CurrentLatitude = request.Latitude;
        ride.Driver.CurrentLongitude = request.Longitude;
        await rideTracking.UpdateEtaIfNeededAsync(ride, force: false, cancellationToken);

        await db.SaveChangesAsync(cancellationToken);
        var updatedRide = await rideTracking.LoadRideWithPeopleAsync(ride.Id, cancellationToken) ?? ride;
        await rideTracking.BroadcastRideAsync(updatedRide, cancellationToken);
        return Ok(updatedRide);
    }

    [HttpPost("{id:guid}/rating")]
    [Authorize(Roles = "Rider")]
    public async Task<ActionResult> RateDriver(Guid id, RateDriverRequest request, CancellationToken cancellationToken)
    {
        if (request.Rating is < 1 or > 5)
        {
            return BadRequest("Rating must be between 1 and 5.");
        }

        var ride = await db.Rides.Include(x => x.Rider).FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (ride?.Rider is null)
        {
            return NotFound();
        }

        if (ride.Rider.UserId != CurrentUserId())
        {
            return Forbid();
        }

        if (ride.Status != RideStatus.Completed || ride.DriverId is null)
        {
            return BadRequest("Only completed rides with a driver can be rated.");
        }

        ride.DriverRating = request.Rating;
        ride.DriverRatedAt = DateTimeOffset.UtcNow;
        await db.SaveChangesAsync(cancellationToken);
        return Ok(ride);
    }

    [HttpPost("{id:guid}/cancel")]
    public async Task<ActionResult> Cancel(Guid id, CancellationToken cancellationToken)
    {
        var ride = await db.Rides
            .Include(x => x.Driver)
            .FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (ride is null)
        {
            return NotFound();
        }

        if (!await CanAccessRideAsync(ride, cancellationToken))
        {
            return Forbid();
        }

        if (ride.Status == RideStatus.Completed || ride.Status == RideStatus.Cancelled)
        {
            return BadRequest("Completed or cancelled rides cannot be cancelled.");
        }

        ride.Status = RideStatus.Cancelled;
        ride.CancelledAt = DateTimeOffset.UtcNow;
        rideTracking.ClearEta(ride);
        if (ride.Driver is not null)
        {
            ride.Driver.AvailabilityStatus = DriverAvailabilityStatus.Online;
        }

        await db.SaveChangesAsync(cancellationToken);
        var cancelledRide = await rideTracking.LoadRideWithPeopleAsync(ride.Id, cancellationToken) ?? ride;
        await rideTracking.BroadcastRideAsync(cancelledRide, cancellationToken);
        return Ok(cancelledRide);
    }

    private async Task<Domain.Entities.Driver?> FindNearestDriver(decimal latitude, decimal longitude, CancellationToken cancellationToken)
    {
        var drivers = await db.Drivers
            .Include(x => x.User)
            .Where(x => x.AvailabilityStatus == DriverAvailabilityStatus.Online
                && x.CurrentLatitude != null
                && x.CurrentLongitude != null
                && !db.Rides.Any(r => r.DriverId == x.Id
                    && (r.Status == RideStatus.Requested
                        || r.Status == RideStatus.Accepted
                        || r.Status == RideStatus.InProgress)))
            .ToListAsync(cancellationToken);

        return drivers
            .OrderBy(x => DistanceKm(latitude, longitude, x.CurrentLatitude!.Value, x.CurrentLongitude!.Value))
            .FirstOrDefault();
    }

    private static double DistanceKm(decimal lat1, decimal lon1, decimal lat2, decimal lon2)
    {
        const double radiusKm = 6371;
        var dLat = ToRadians((double)(lat2 - lat1));
        var dLon = ToRadians((double)(lon2 - lon1));
        var a = Math.Sin(dLat / 2) * Math.Sin(dLat / 2)
            + Math.Cos(ToRadians((double)lat1)) * Math.Cos(ToRadians((double)lat2))
            * Math.Sin(dLon / 2) * Math.Sin(dLon / 2);

        return radiusKm * 2 * Math.Atan2(Math.Sqrt(a), Math.Sqrt(1 - a));
    }

    private static double ToRadians(double value) => value * Math.PI / 180;
    private static decimal CalculateFare(double distanceKm) => Math.Round((decimal)distanceKm * FarePerKmLbp, 0);
    private Guid CurrentUserId() => Guid.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier)!);

    private async Task<bool> CanAccessRideAsync(Ride ride, CancellationToken cancellationToken)
    {
        if (User.IsInRole("Admin"))
        {
            return true;
        }

        var userId = CurrentUserId();
        if (User.IsInRole("Rider"))
        {
            return await db.Riders.AnyAsync(x => x.Id == ride.RiderId && x.UserId == userId, cancellationToken);
        }

        if (User.IsInRole("Driver"))
        {
            return ride.DriverId is not null
                && await db.Drivers.AnyAsync(x => x.Id == ride.DriverId && x.UserId == userId, cancellationToken);
        }

        return false;
    }
}
