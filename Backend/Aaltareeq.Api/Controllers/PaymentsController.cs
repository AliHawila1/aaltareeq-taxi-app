using Aaltareeq.Domain.Enums;
using Aaltareeq.Infrastructure.Persistence;
using System.Security.Claims;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace Aaltareeq.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
[Authorize]
public sealed class PaymentsController(AaltareeqDbContext db) : ControllerBase
{
    [HttpPost("cash")]
    [Authorize(Roles = "Driver")]
    public async Task<ActionResult> MarkCashPaid(Guid rideId, CancellationToken cancellationToken)
    {
        var payment = await db.Payments
            .Include(x => x.Ride)
            .FirstOrDefaultAsync(x => x.RideId == rideId, cancellationToken);
        if (payment?.Ride is null)
        {
            return NotFound();
        }

        var driver = await db.Drivers.FirstOrDefaultAsync(x => x.UserId == CurrentUserId(), cancellationToken);
        if (driver is null)
        {
            return NotFound();
        }

        if (payment.Ride.DriverId != driver.Id)
        {
            return Forbid();
        }

        if (payment.Ride.Status != RideStatus.Accepted
            && payment.Ride.Status != RideStatus.InProgress
            && payment.Ride.Status != RideStatus.Completed)
        {
            return BadRequest("Only accepted, in-progress, or completed rides can be marked paid.");
        }

        if (payment.Ride.Status != RideStatus.Completed)
        {
            payment.Ride.Status = RideStatus.Completed;
            payment.Ride.StartedAt ??= DateTimeOffset.UtcNow;
            payment.Ride.CompletedAt = DateTimeOffset.UtcNow;
            driver.TotalTrips += 1;
            driver.AvailabilityStatus = DriverAvailabilityStatus.Online;
        }

        payment.Status = PaymentStatus.Paid;
        payment.PaidAt ??= DateTimeOffset.UtcNow;
        await db.SaveChangesAsync(cancellationToken);
        return Ok(payment);
    }

    [HttpGet("{id:guid}")]
    public async Task<ActionResult> Get(Guid id, CancellationToken cancellationToken)
    {
        var payment = await db.Payments.Include(x => x.Ride).FirstOrDefaultAsync(x => x.Id == id, cancellationToken);
        return payment is null ? NotFound() : Ok(payment);
    }

    private Guid CurrentUserId() => Guid.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier)!);
}
