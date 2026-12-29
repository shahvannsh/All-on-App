# Google Weather: one-time setup (owner steps)

The app calls Google's Weather API (hourly forecast) for the smart alarm. Until you add a key the app falls back to Open-Meteo/OpenWeather, which is fine for development but NOT for the released, ad-supported app (Open-Meteo's free plan is non-commercial).

Sources checked 11 Nov 2026 (re-check before launch, prices and terms change): the Weather API overview and the forecast.hours reference on developers.google.com/maps/documentation/weather, and the usage and billing page linked from it. A third-party write-up at the time listed a free cap of 10,000 calls per month, then about $0.15 per 1,000 calls. Verify on Google's own price sheet.

## Steps
1. In the same Google Cloud project you use for sign-in (console.cloud.google.com), open Billing and link a billing account. Maps Platform APIs require one even within the free usage.
2. APIs & Services > Library: enable **Weather API**.
3. Credentials > Create credentials > **API key**. Then restrict it (do this before shipping):
   - API restrictions: Restrict key > select only **Weather API**.
   - Application restrictions: **Android apps** > add package `com.allonapp.planner` with the SHA-1 of your debug key and of your release/Play App Signing key (see GOOGLE_SIGNIN_SETUP.md for how to get them).
   - Note: Google Maps Platform checks the Android restriction only if the app sends its package and certificate headers. A plain HTTPS call like ours does not send them, so the Android restriction can make the key fail. If the weather stops working after you add the Android restriction, remove it and keep only the **API restriction + a daily quota cap** (next step). The key is inside the app and can be extracted, so the quota cap is your real protection.
4. Quotas: APIs & Services > Weather API > Quotas: set a daily request cap (for example 2,000/day). Billing > Budgets & alerts: create a budget alert (for example at 1 USD).
5. Put the key in `local.properties` (never in git): `GOOGLE_WEATHER_KEY=AIza...` and rebuild. Settings should show the provider "Google" and the alarm screen shows "Weather data by Google".
6. Test: set an alarm with a city and wake time and tap the weather check. Expect a temperature and a rain chance.

## What the app sends
Coordinates of the city the user set (after the phone's own geocoder resolved the city name). No name, no account, no device id. Calls: one forecast request per alarm check (about one a day per alarm).

## Attribution
The app shows "Weather data by Google" and a link in the Alarm screen and in About and licenses. Check the Google Maps Platform terms for any extra attribution wording they require before launch.

## Known limits
- If Google cannot be reached the alarm still rings; it simply skips the weather early-wake logic.
- Under the Google key the app never falls back to Open-Meteo (licence), so a Google outage means no weather.
