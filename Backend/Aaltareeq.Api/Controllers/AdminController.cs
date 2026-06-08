using Aaltareeq.Domain.Enums;
using Aaltareeq.Infrastructure.Persistence;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace Aaltareeq.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
[Authorize(Roles = "Admin")]
public sealed class AdminController(AaltareeqDbContext db) : ControllerBase
{
    [HttpGet("dashboard")]
    public async Task<ActionResult> Dashboard(CancellationToken cancellationToken)
    {
        var today = UtcStartOfDay();
        return Ok(new
        {
            TotalRiders = await db.Riders.CountAsync(cancellationToken),
            TotalDrivers = await db.Drivers.CountAsync(cancellationToken),
            TotalEarningsToday = await db.Rides.Where(x => x.Status == RideStatus.Completed && x.CompletedAt >= today).SumAsync(x => x.FareAmount, cancellationToken),
            CompletedRides = await db.Rides.CountAsync(x => x.Status == RideStatus.Completed, cancellationToken),
            CancelledRides = await db.Rides.CountAsync(x => x.Status == RideStatus.Cancelled, cancellationToken)
        });
    }

    [HttpGet("drivers")]
    public async Task<ActionResult> Drivers(string? search, CancellationToken cancellationToken)
    {
        var query = db.Drivers.Include(x => x.User).Include(x => x.Vehicles).AsQueryable();
        if (!string.IsNullOrWhiteSpace(search))
        {
            query = query.Where(x => x.User!.FullName.Contains(search) || x.User.Email!.Contains(search) || x.User.PhoneNumber!.Contains(search));
        }

        return Ok(await query
            .OrderByDescending(x => x.CreatedAt)
            .Select(x => new
            {
                x.Id,
                x.User,
                x.Vehicles,
                x.AvailabilityStatus,
                x.TotalTrips,
                AverageRating = db.Rides
                    .Where(r => r.DriverId == x.Id && r.DriverRating != null)
                    .Average(r => (double?)r.DriverRating),
                RatingCount = db.Rides.Count(r => r.DriverId == x.Id && r.DriverRating != null)
            })
            .ToListAsync(cancellationToken));
    }

    [HttpPost("drivers/{id:guid}/disable")]
    public async Task<ActionResult> DisableDriver(Guid id, CancellationToken cancellationToken)
    {
        var driver = await db.Drivers.Include(x => x.User).FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (driver?.User is null)
        {
            return NotFound();
        }

        driver.User.IsActive = false;
        driver.AvailabilityStatus = DriverAvailabilityStatus.Offline;
        await db.SaveChangesAsync(cancellationToken);
        return Ok(driver);
    }


    [HttpPost("drivers/{id:guid}/enable")]
    public async Task<ActionResult> EnableDriver(Guid id, CancellationToken cancellationToken)
    {
        var driver = await db.Drivers.Include(x => x.User).FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (driver?.User is null)
        {
            return NotFound();
        }

        driver.User.IsActive = true;
        if (driver.AvailabilityStatus == DriverAvailabilityStatus.Busy)
        {
            driver.AvailabilityStatus = DriverAvailabilityStatus.Offline;
        }

        await db.SaveChangesAsync(cancellationToken);
        return Ok(driver);
    }

    [HttpDelete("drivers/{id:guid}")]
    public async Task<ActionResult> DeleteDriver(Guid id, CancellationToken cancellationToken)
    {
        var driver = await db.Drivers
            .Include(x => x.User)
            .Include(x => x.Vehicles)
            .FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (driver is null)
        {
            return NotFound();
        }

        var rides = await db.Rides
            .Include(x => x.Payment)
            .Where(x => x.DriverId == id)
            .ToListAsync(cancellationToken);
        db.Payments.RemoveRange(rides.Where(x => x.Payment is not null).Select(x => x.Payment!));
        db.Rides.RemoveRange(rides);
        db.Vehicles.RemoveRange(driver.Vehicles);

        if (driver.User is not null)
        {
            db.Notifications.RemoveRange(db.Notifications.Where(x => x.UserId == driver.UserId));
            db.Users.Remove(driver.User);
        }
        else
        {
            db.Drivers.Remove(driver);
        }

        await db.SaveChangesAsync(cancellationToken);
        return NoContent();
    }

    [HttpGet("riders")]
    public async Task<ActionResult> Riders(string? search, CancellationToken cancellationToken)
    {
        var query = db.Riders.Include(x => x.User).AsQueryable();
        if (!string.IsNullOrWhiteSpace(search))
        {
            query = query.Where(x => x.User!.FullName.Contains(search) || x.User.Email!.Contains(search) || x.User.PhoneNumber!.Contains(search));
        }

        return Ok(await query.OrderByDescending(x => x.CreatedAt).ToListAsync(cancellationToken));
    }

    [HttpDelete("riders/{id:guid}")]
    public async Task<ActionResult> DeleteRider(Guid id, CancellationToken cancellationToken)
    {
        var rider = await db.Riders.Include(x => x.User).FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (rider is null)
        {
            return NotFound();
        }

        var rides = await db.Rides
            .Include(x => x.Payment)
            .Where(x => x.RiderId == id)
            .ToListAsync(cancellationToken);
        db.Payments.RemoveRange(rides.Where(x => x.Payment is not null).Select(x => x.Payment!));
        db.Rides.RemoveRange(rides);

        if (rider.User is not null)
        {
            db.Notifications.RemoveRange(db.Notifications.Where(x => x.UserId == rider.UserId));
            db.Users.Remove(rider.User);
        }
        else
        {
            db.Riders.Remove(rider);
        }

        await db.SaveChangesAsync(cancellationToken);
        return NoContent();
    }

    [HttpGet("rides")]
    public async Task<ActionResult> Rides(RideStatus? status, CancellationToken cancellationToken)
    {
        var query = db.Rides
            .Include(x => x.Rider).ThenInclude(x => x!.User)
            .Include(x => x.Driver).ThenInclude(x => x!.User)
            .Include(x => x.Payment)
            .AsQueryable();

        if (status is not null)
        {
            query = query.Where(x => x.Status == status);
        }
        else
        {
            query = query.Where(x => x.Status == RideStatus.Completed || x.Status == RideStatus.Cancelled);
        }

        return Ok(await query.OrderByDescending(x => x.RequestedAt).ToListAsync(cancellationToken));
    }

    [HttpDelete("rides/{id:guid}")]
    public async Task<ActionResult> DeleteRide(Guid id, CancellationToken cancellationToken)
    {
        var ride = await db.Rides
            .Include(x => x.Payment)
            .Include(x => x.Driver)
            .FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        if (ride is null)
        {
            return NotFound();
        }

        if (ride.Driver is not null
            && (ride.Status == RideStatus.Accepted || ride.Status == RideStatus.InProgress))
        {
            ride.Driver.AvailabilityStatus = DriverAvailabilityStatus.Online;
        }

        if (ride.Payment is not null)
        {
            db.Payments.Remove(ride.Payment);
        }

        db.Rides.Remove(ride);
        await db.SaveChangesAsync(cancellationToken);
        return NoContent();
    }

    [HttpGet("earnings")]
    public async Task<ActionResult> Earnings(CancellationToken cancellationToken)
    {
        var today = UtcStartOfDay();
        var now = DateTimeOffset.UtcNow;
        var monthStart = new DateTimeOffset(now.Year, now.Month, 1, 0, 0, 0, TimeSpan.Zero);
        var weekStart = today.AddDays(-(int)today.DayOfWeek);
        var completed = db.Rides.Where(x => x.Status == RideStatus.Completed);

        var perDriver = await completed
            .GroupBy(x => x.DriverId)
            .Select(x => new
            {
                DriverId = x.Key,
                Earnings = x.Sum(r => r.FareAmount),
                Rides = x.Count()
            })
            .ToListAsync(cancellationToken);

        return Ok(new
        {
            TotalToday = await completed.Where(x => x.CompletedAt >= today).SumAsync(x => x.FareAmount, cancellationToken),
            Weekly = await completed.Where(x => x.CompletedAt >= weekStart).SumAsync(x => x.FareAmount, cancellationToken),
            Monthly = await completed.Where(x => x.CompletedAt >= monthStart).SumAsync(x => x.FareAmount, cancellationToken),
            PerDriver = perDriver
        });
    }



    private static DateTimeOffset UtcStartOfDay()
    {
        var now = DateTimeOffset.UtcNow;
        return new DateTimeOffset(now.Year, now.Month, now.Day, 0, 0, 0, TimeSpan.Zero);
    }
}
