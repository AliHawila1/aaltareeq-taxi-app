using System.IdentityModel.Tokens.Jwt;
using System.Security.Claims;
using System.Text;
using Aaltareeq.Domain.Entities;
using Microsoft.Extensions.Options;
using Microsoft.IdentityModel.Tokens;

namespace Aaltareeq.Api.Services;

public sealed class JwtOptions
{
    public string Issuer { get; set; } = "Aaltareeq";
    public string Audience { get; set; } = "Aaltareeq";
    public string Key { get; set; } = "change-this-development-key-before-production";
    public int ExpirationMinutes { get; set; } = 1440;
}

public sealed class JwtTokenService(IOptions<JwtOptions> options)
{
    public string CreateToken(User user)
    {
        var jwt = options.Value;
        var claims = new List<Claim>
        {
            new(JwtRegisteredClaimNames.Sub, user.Id.ToString()),
            new(ClaimTypes.NameIdentifier, user.Id.ToString()),
            new(ClaimTypes.Name, user.FullName),
            new(ClaimTypes.Role, user.Role.ToString())
        };

        var key = new SymmetricSecurityKey(Encoding.UTF8.GetBytes(jwt.Key));
        var credentials = new SigningCredentials(key, SecurityAlgorithms.HmacSha256);
        var token = new JwtSecurityToken(
            jwt.Issuer,
            jwt.Audience,
            claims,
            expires: DateTime.UtcNow.AddMinutes(jwt.ExpirationMinutes),
            signingCredentials: credentials);

        return new JwtSecurityTokenHandler().WriteToken(token);
    }
}
