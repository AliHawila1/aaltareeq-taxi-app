using Aaltareeq.Domain.Enums;

namespace Aaltareeq.Domain.Entities;

public sealed class User
{
    public Guid Id { get; set; } = Guid.NewGuid();
    public string FullName { get; set; } = string.Empty;
    public string? Email { get; set; }
    public string? PhoneNumber { get; set; }
    public string PasswordHash { get; set; } = string.Empty;
    public string? FirebaseDeviceToken { get; set; }
    public UserRole Role { get; set; }
    public bool IsActive { get; set; } = true;
    public DateTimeOffset CreatedAt { get; set; } = DateTimeOffset.UtcNow;
    public DateTimeOffset? UpdatedAt { get; set; }
    public Rider? Rider { get; set; }
    public Driver? Driver { get; set; }
    public Admin? Admin { get; set; }
    public List<Notification> Notifications { get; set; } = [];
}
