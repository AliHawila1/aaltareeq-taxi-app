# Aaltareeq Taxi App

Aaltareeq is a student taxi-booking project with three main parts:

- Android app for riders and drivers
- ASP.NET Core backend API
- React admin dashboard

The repository also contains the PostgreSQL database scripts used by the backend.

## Project Structure

- `Android/` - Kotlin Android application
- `Backend/` - ASP.NET Core API and application layers
- `AdminDashboard/` - React admin dashboard
- `database/` - PostgreSQL schema and migration scripts

## Local Configuration

Private keys and local machine settings are not included.

1. Copy `Android/local.properties.example` to `Android/local.properties`.
2. Add the Android SDK path and Google API keys.
3. Copy `Backend/Aaltareeq.Api/appsettings.Local.example.json` to `appsettings.Local.json`.
4. Add the local database password, JWT key, Google Routes key, and Firebase service account path.

## Run

Backend:

```powershell
dotnet run --project Backend/Aaltareeq.Api
```

Admin dashboard:

```powershell
cd AdminDashboard
npm install
npm start
```

Android:

Open the `Android` folder in Android Studio and run the app on an emulator or device.
