using System.Security.Claims;
using Aaltareeq.Api.Services;
using Aaltareeq.Application.Common;
using Aaltareeq.Domain.Entities;
using Aaltareeq.Domain.Enums;
using Aaltareeq.Infrastructure.Persistence;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using Npgsql;

namespace Aaltareeq.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
public sealed class AuthController(AaltareeqDbContext db, JwtTokenService tokens) : ControllerBase
{
    private const string AdminEmail = "aaltareeq@gmail.com";

    [HttpPost("register")]
    public async Task<ActionResult<AuthResponse>> Register(RegisterRequest request, CancellationToken cancellationToken)
    {
        if (request.Role == UserRole.Admin)
        {
            return BadRequest("Admin registration is not public.");
        }

        var email = NormalizeEmail(request.Email);
        var phoneNumber = NormalizeNullable(request.PhoneNumber);
        var driverLicense = NormalizeNullable(request.DriverLicense)?.ToUpperInvariant();
        var vehicleType = NormalizeNullable(request.VehicleType);
        var vehicleNumber = NormalizeNullable(request.VehicleNumber)?.ToUpperInvariant();

        if (request.Role == UserRole.Driver && (string.IsNullOrWhiteSpace(driverLicense)
            || string.IsNullOrWhiteSpace(vehicleType)
            || string.IsNullOrWhiteSpace(vehicleNumber)))
        {
            return BadRequest("Driver license, vehicle type, and vehicle number are required for drivers.");
        }

        var duplicate = await db.Users.AnyAsync(user =>
            (email != null && user.Email != null && user.Email.ToLower() == email) ||
            (phoneNumber != null && user.PhoneNumber == phoneNumber), cancellationToken);

        if (duplicate)
        {
            return Conflict("A user with this email or phone number already exists.");
        }

        if (request.Role == UserRole.Driver)
        {
            var duplicateDriverDetails = await db.Drivers.AnyAsync(driver => driver.DriverLicense.ToUpper() == driverLicense, cancellationToken)
                || await db.Vehicles.AnyAsync(vehicle => vehicle.VehicleNumber.ToUpper() == vehicleNumber, cancellationToken);

            if (duplicateDriverDetails)
            {
                return Conflict("A driver with this license or vehicle number already exists.");
            }
        }

        var user = new User
        {
            FullName = request.FullName.Trim(),
            Email = email,
            PhoneNumber = phoneNumber,
            PasswordHash = BCrypt.Net.BCrypt.HashPassword(request.Password),
            Role = request.Role
        };

        db.Users.Add(user);

        if (request.Role == UserRole.Rider)
        {
            db.Riders.Add(new Rider { User = user });
        }
        else if (request.Role == UserRole.Driver)
        {
            var driver = new Driver
            {
                User = user,
                DriverLicense = driverLicense!
            };
            db.Drivers.Add(driver);
            db.Vehicles.Add(new Vehicle
            {
                Driver = driver,
                VehicleType = vehicleType!,
                VehicleNumber = vehicleNumber!
            });
        }

        try
        {
            await db.SaveChangesAsync(cancellationToken);
        }
        catch (DbUpdateException exception) when (IsUniqueViolation(exception))
        {
            return Conflict("A user, driver license, or vehicle number with these details already exists.");
        }

        return Ok(new AuthResponse(tokens.CreateToken(user), user.Id, user.Role, user.FullName, user.PhoneNumber));
    }

    [HttpPost("login")]
    public async Task<ActionResult<AuthResponse>> Login(LoginRequest request, CancellationToken cancellationToken)
    {
        var identifier = NormalizeNullable(request.Identifier);
        var emailIdentifier = NormalizeEmail(request.Identifier);
        var query = db.Users.Include(x => x.Driver).Where(x => x.Role == request.Role && x.IsActive);
        var user = request.Role == UserRole.Admin
            ? await query.FirstOrDefaultAsync(x => emailIdentifier == AdminEmail && x.Email != null && x.Email.ToLower() == AdminEmail, cancellationToken)
            : await query.FirstOrDefaultAsync(x =>
                (emailIdentifier != null && x.Email != null && x.Email.ToLower() == emailIdentifier) ||
                (identifier != null && x.PhoneNumber == identifier), cancellationToken);

        if (user is null || !BCrypt.Net.BCrypt.Verify(request.Password, user.PasswordHash))
        {
            return Unauthorized("Invalid login details.");
        }

        return Ok(new AuthResponse(tokens.CreateToken(user), user.Id, user.Role, user.FullName, user.PhoneNumber));
    }

    [HttpPut("profile")]
    [Authorize]
    public async Task<ActionResult<AuthResponse>> UpdateProfile(UpdateProfileRequest request, CancellationToken cancellationToken)
    {
        var userId = Guid.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier)!);
        var user = await db.Users.Include(x => x.Driver).FirstOrDefaultAsync(x => x.Id == userId, cancellationToken);
        if (user is null)
        {
            return NotFound();
        }

        user.FullName = request.FullName.Trim();
        user.PhoneNumber = NormalizeNullable(request.PhoneNumber);
        user.UpdatedAt = DateTimeOffset.UtcNow;
        await db.SaveChangesAsync(cancellationToken);

        return Ok(new AuthResponse(tokens.CreateToken(user), user.Id, user.Role, user.FullName, user.PhoneNumber));
    }

    private static string? NormalizeEmail(string? email)
    {
        var normalized = NormalizeNullable(email);
        return normalized?.ToLowerInvariant();
    }

    private static string? NormalizeNullable(string? value)
    {
        var normalized = value?.Trim();
        return string.IsNullOrWhiteSpace(normalized) ? null : normalized;
    }

    private static bool IsUniqueViolation(DbUpdateException exception) =>
        exception.InnerException is PostgresException { SqlState: PostgresErrorCodes.UniqueViolation };
}
