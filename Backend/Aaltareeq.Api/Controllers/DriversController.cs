using System.Security.Claims;
using Aaltareeq.Application.Common;
using Aaltareeq.Domain.Enums;
using Aaltareeq.Infrastructure.Persistence;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace Aaltareeq.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
[Authorize(Roles = "Driver")]
public sealed class DriversController(AaltareeqDbContext db) : ControllerBase
{
    [HttpGet("me")]
    public async Task<ActionResult> Me(CancellationToken cancellationToken)
    {
        var userId = CurrentUserId();
        var driver = await db.Drivers
            .Include(x => x.User)
            .Include(x => x.Vehicles)
            .FirstOrDefaultAsync(x => x.UserId == userId, cancellationToken);

        if (driver is null)
        {
            return NotFound();
        }

        return Ok(new
        {
            driver.Id,
            driver.User,
            driver.Vehicles,
            driver.AvailabilityStatus,
            driver.TotalTrips,
            AverageRating = await db.Rides
                .Where(x => x.DriverId == driver.Id && x.DriverRating != null)
                .AverageAsync(x => (double?)x.DriverRating, cancellationToken),
            RatingCount = await db.Rides.CountAsync(x => x.DriverId == driver.Id && x.DriverRating != null, cancellationToken)
        });
    }

    [HttpPut("me/status")]
    public async Task<ActionResult> SetStatus(SetDriverStatusRequest request, CancellationToken cancellationToken)
    {
        var driver = await db.Drivers.FirstOrDefaultAsync(x => x.UserId == CurrentUserId(), cancellationToken);
        if (driver is null)
        {
            return NotFound();
        }

        driver.AvailabilityStatus = request.Status;
        driver.CurrentLatitude = request.Latitude;
        driver.CurrentLongitude = request.Longitude;
        await db.SaveChangesAsync(cancellationToken);

        return Ok(driver);
    }

    [HttpGet("me/requests")]
    public async Task<ActionResult> Requests(CancellationToken cancellationToken)
    {
        var driver = await db.Drivers.FirstOrDefaultAsync(x => x.UserId == CurrentUserId(), cancellationToken);
        if (driver is null)
        {
            return NotFound();
        }

        var rides = await db.Rides
            .Include(x => x.Rider)
                .ThenInclude(x => x!.User)
            .Where(x => x.Status == RideStatus.Requested
                && (x.DriverId == null || x.DriverId == driver.Id))
            .OrderByDescending(x => x.RequestedAt)
            .ToListAsync(cancellationToken);

        return Ok(rides);
    }

    [HttpGet("me/history")]
    public async Task<ActionResult> History(CancellationToken cancellationToken)
    {
        var driver = await db.Drivers.FirstOrDefaultAsync(x => x.UserId == CurrentUserId(), cancellationToken);
        if (driver is null)
        {
            return NotFound();
        }

        var rides = await db.Rides
            .Include(x => x.Rider)
                .ThenInclude(x => x!.User)
            .Include(x => x.Driver)
                .ThenInclude(x => x!.User)
            .Include(x => x.Payment)
            .Where(x => x.DriverId == driver.Id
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

    [HttpGet("me/earnings")]
    public async Task<ActionResult> Earnings(CancellationToken cancellationToken)
    {
        var driver = await db.Drivers.FirstOrDefaultAsync(x => x.UserId == CurrentUserId(), cancellationToken);
        if (driver is null)
        {
            return NotFound();
        }

        var today = UtcStartOfDay();
        var weekStart = today.AddDays(-(int)today.DayOfWeek);
        var completed = db.Rides.Where(x => x.DriverId == driver.Id && x.Status == RideStatus.Completed);

        return Ok(new
        {
            Daily = await completed.Where(x => x.CompletedAt >= today).SumAsync(x => x.FareAmount, cancellationToken),
            Weekly = await completed.Where(x => x.CompletedAt >= weekStart).SumAsync(x => x.FareAmount, cancellationToken),
            Total = await completed.SumAsync(x => x.FareAmount, cancellationToken),
            Trips = await completed.CountAsync(cancellationToken)
        });
    }

    private Guid CurrentUserId() => Guid.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier)!);

    private static DateTimeOffset UtcStartOfDay()
    {
        var now = DateTimeOffset.UtcNow;
        return new DateTimeOffset(now.Year, now.Month, now.Day, 0, 0, 0, TimeSpan.Zero);
    }
}
