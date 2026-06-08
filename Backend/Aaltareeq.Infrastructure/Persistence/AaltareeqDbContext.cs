using System.Text;
using Aaltareeq.Domain.Entities;
using Aaltareeq.Domain.Enums;
using Microsoft.EntityFrameworkCore;

namespace Aaltareeq.Infrastructure.Persistence;

public sealed class AaltareeqDbContext(DbContextOptions<AaltareeqDbContext> options) : DbContext(options)
{
    public DbSet<User> Users => Set<User>();
    public DbSet<Rider> Riders => Set<Rider>();
    public DbSet<Driver> Drivers => Set<Driver>();
    public DbSet<Admin> Admins => Set<Admin>();
    public DbSet<Vehicle> Vehicles => Set<Vehicle>();
    public DbSet<Ride> Rides => Set<Ride>();
    public DbSet<Payment> Payments => Set<Payment>();
    public DbSet<Notification> Notifications => Set<Notification>();

    protected override void OnModelCreating(ModelBuilder modelBuilder)
    {
        modelBuilder.Entity<User>(entity =>
        {
            entity.HasIndex(x => x.Email).IsUnique();
            entity.HasIndex(x => x.PhoneNumber).IsUnique();
            entity.Property(x => x.Role).HasConversion<string>();
            entity.HasOne(x => x.Rider).WithOne(x => x.User).HasForeignKey<Rider>(x => x.UserId);
            entity.HasOne(x => x.Driver).WithOne(x => x.User).HasForeignKey<Driver>(x => x.UserId);
            entity.HasOne(x => x.Admin).WithOne(x => x.User).HasForeignKey<Admin>(x => x.UserId);
        });

        modelBuilder.Entity<Admin>(entity =>
        {
            entity.HasIndex(x => x.UserId).IsUnique();
        });

        modelBuilder.Entity<Rider>(entity =>
        {
            entity.HasIndex(x => x.UserId).IsUnique();
        });

        modelBuilder.Entity<Driver>(entity =>
        {
            entity.Property(x => x.AvailabilityStatus).HasConversion<string>();
            entity.HasIndex(x => x.UserId).IsUnique();
            entity.HasIndex(x => x.DriverLicense).IsUnique();
            entity.HasIndex(x => x.AvailabilityStatus);
        });

        modelBuilder.Entity<Vehicle>(entity =>
        {
            entity.HasIndex(x => x.VehicleNumber).IsUnique();
        });

        modelBuilder.Entity<Ride>(entity =>
        {
            entity.Property(x => x.Status).HasConversion<string>();
            entity.HasIndex(x => x.Status);
            entity.HasIndex(x => new { x.DriverId, x.Status });
            entity.HasIndex(x => x.CompletedAt);
            entity.HasIndex(x => x.DriverRating);
        });

        modelBuilder.Entity<Payment>(entity =>
        {
            entity.Property(x => x.Status).HasConversion<string>();
            entity.Property(x => x.Method).HasDefaultValue("Cash");
            entity.HasIndex(x => x.RideId).IsUnique();
        });

        UseSnakeCaseNames(modelBuilder);
    }

    private static void UseSnakeCaseNames(ModelBuilder modelBuilder)
    {
        foreach (var entity in modelBuilder.Model.GetEntityTypes())
        {
            entity.SetTableName(ToSnakeCase(entity.GetTableName() ?? entity.ClrType.Name));

            foreach (var property in entity.GetProperties())
            {
                property.SetColumnName(ToSnakeCase(property.Name));
            }

            foreach (var key in entity.GetKeys())
            {
                key.SetName(ToSnakeCase(key.GetName() ?? string.Empty));
            }

            foreach (var key in entity.GetForeignKeys())
            {
                key.SetConstraintName(ToSnakeCase(key.GetConstraintName() ?? string.Empty));
            }

            foreach (var index in entity.GetIndexes())
            {
                index.SetDatabaseName(ToSnakeCase(index.GetDatabaseName() ?? string.Empty));
            }
        }
    }

    private static string ToSnakeCase(string value)
    {
        if (string.IsNullOrWhiteSpace(value))
        {
            return value;
        }

        var builder = new StringBuilder(value.Length + 10);
        for (var i = 0; i < value.Length; i++)
        {
            var current = value[i];
            if (char.IsUpper(current) && i > 0)
            {
                builder.Append('_');
            }

            builder.Append(char.ToLowerInvariant(current));
        }

        return builder.ToString();
    }
}
