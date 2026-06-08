using System.Net.Http.Json;
using System.Text.Json.Serialization;
using Aaltareeq.Application.Common;
using Microsoft.Extensions.Options;

namespace Aaltareeq.Api.Services;

public sealed class GoogleMapsService(HttpClient httpClient, IOptions<GoogleMapsOptions> options)
{
    private const string RoutesUrl = "https://routes.googleapis.com/directions/v2:computeRoutes";
    private readonly GoogleMapsOptions options = options.Value;

    public async Task<RouteSummaryResponse?> TryGetDrivingRouteAsync(
        decimal originLatitude,
        decimal originLongitude,
        decimal destinationLatitude,
        decimal destinationLongitude,
        CancellationToken cancellationToken)
    {
        if (string.IsNullOrWhiteSpace(options.RoutesApiKey))
        {
            return null;
        }

        using var request = new HttpRequestMessage(HttpMethod.Post, RoutesUrl)
        {
            Content = JsonContent.Create(new RoutesRequest(
                Waypoint.FromCoordinates(originLatitude, originLongitude),
                Waypoint.FromCoordinates(destinationLatitude, destinationLongitude),
                "DRIVE",
                "TRAFFIC_AWARE",
                "HIGH_QUALITY"))
        };

        request.Headers.Add("X-Goog-Api-Key", options.RoutesApiKey);
        request.Headers.Add("X-Goog-FieldMask", "routes.distanceMeters,routes.duration,routes.polyline.encodedPolyline");

        using var response = await httpClient.SendAsync(request, cancellationToken);
        if (!response.IsSuccessStatusCode)
        {
            return null;
        }

        var body = await response.Content.ReadFromJsonAsync<RoutesResponse>(cancellationToken);
        var route = body?.Routes?.FirstOrDefault();
        if (route?.DistanceMeters is null)
        {
            return null;
        }

        return new RouteSummaryResponse(
            route.DistanceMeters.Value,
            Math.Round(route.DistanceMeters.Value / 1000d, 2),
            route.Duration,
            route.Polyline?.EncodedPolyline,
            "GoogleRoutes");
    }

    public RouteSummaryResponse CreateStraightLineFallback(
        decimal originLatitude,
        decimal originLongitude,
        decimal destinationLatitude,
        decimal destinationLongitude)
    {
        var distanceKm = DistanceKm(originLatitude, originLongitude, destinationLatitude, destinationLongitude);
        return new RouteSummaryResponse(
            (int)Math.Round(distanceKm * 1000),
            Math.Round(distanceKm, 2),
            null,
            null,
            "StraightLineFallback");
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

    private sealed record RoutesRequest(
        [property: JsonPropertyName("origin")]
        Waypoint Origin,
        [property: JsonPropertyName("destination")]
        Waypoint Destination,
        [property: JsonPropertyName("travelMode")]
        string TravelMode,
        [property: JsonPropertyName("routingPreference")]
        string RoutingPreference,
        [property: JsonPropertyName("polylineQuality")]
        string PolylineQuality);

    private sealed record Waypoint([property: JsonPropertyName("location")] WaypointLocation Location)
    {
        public static Waypoint FromCoordinates(decimal latitude, decimal longitude) =>
            new(new WaypointLocation(new LatLng((double)latitude, (double)longitude)));
    }

    private sealed record WaypointLocation([property: JsonPropertyName("latLng")] LatLng LatLng);

    private sealed record LatLng(
        [property: JsonPropertyName("latitude")] double Latitude,
        [property: JsonPropertyName("longitude")] double Longitude);

    private sealed record RoutesResponse([property: JsonPropertyName("routes")] RoutesRoute[]? Routes);

    private sealed record RoutesRoute(
        [property: JsonPropertyName("distanceMeters")] int? DistanceMeters,
        [property: JsonPropertyName("duration")] string? Duration,
        [property: JsonPropertyName("polyline")] RoutesPolyline? Polyline);

    private sealed record RoutesPolyline([property: JsonPropertyName("encodedPolyline")] string? EncodedPolyline);
}
