using System.Security.Claims;
using Aaltareeq.Api.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.SignalR;

namespace Aaltareeq.Api.Hubs;

[Authorize]
public sealed class RideHub(RideTrackingService rideTracking) : Hub
{
    public async Task JoinRide(string rideId)
    {
        var rideGuid = ParseRideId(rideId);
        var ride = await rideTracking.LoadRideWithPeopleAsync(rideGuid, Context.ConnectionAborted);
        if (ride is null)
        {
            throw new HubException("Ride was not found.");
        }

        var canAccess = await rideTracking.CanUserAccessRideAsync(
            ride,
            CurrentUserId(),
            Context.User?.IsInRole("Rider") == true,
            Context.User?.IsInRole("Driver") == true,
            Context.User?.IsInRole("Admin") == true,
            Context.ConnectionAborted);
        if (!canAccess)
        {
            throw new HubException("You cannot join this ride.");
        }

        await Groups.AddToGroupAsync(Context.ConnectionId, RideTrackingService.GroupName(rideGuid), Context.ConnectionAborted);
        await Clients.Caller.SendAsync("RideUpdated", RideTrackingService.ToRealtimeUpdate(ride), Context.ConnectionAborted);
    }

    [Authorize(Roles = "Driver")]
    public async Task UpdateDriverLocation(string rideId, double latitude, double longitude)
    {
        var rideGuid = ParseRideId(rideId);
        await rideTracking.UpdateDriverLocationAsync(
            rideGuid,
            CurrentUserId(),
            (decimal)latitude,
            (decimal)longitude,
            Context.ConnectionAborted);
    }

    private static Guid ParseRideId(string rideId)
    {
        return Guid.TryParse(rideId, out var parsed)
            ? parsed
            : throw new HubException("Ride id is invalid.");
    }

    private Guid CurrentUserId()
    {
        var value = Context.User?.FindFirstValue(ClaimTypes.NameIdentifier);
        return Guid.TryParse(value, out var userId)
            ? userId
            : throw new HubException("User id is missing.");
    }
}
