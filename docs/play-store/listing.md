# Store listing

Copy each block into Play Console > Grow users > Store presence > Main store listing. Default language: English (United States).

## App name (max 30)

```text
Sayyara: UAE Car & Fuel Costs
```

## Short description (max 80)

```text
Log fuel, Salik, parking and service costs. See your real km/L and cost per km.
```

## Full description (max 4000)

```text
Sayyara keeps every cost of your car in one place, made for drivers in the UAE.

FUEL
• Log a fill-up by AED or by litres. The UAE price for that month is filled in for you.
• See km/L from full tank to full tank. Partial and missed fill-ups are handled, so your average stays right.
• Log charging sessions in kWh for electric cars and plug-in hybrids.
• Scan a fuel receipt from a photo to fill in the amount. The text is read on your phone.

EVERY OTHER COST
• Salik, Darb, parking, Mulkiya, inspection, insurance, service, tyres, fines and car wash.
• Prepare a parking SMS for Dubai, Abu Dhabi or Sharjah. Your messages app opens with the text ready, and you press send.
• Set a monthly budget and see what is left.

SEE WHERE THE MONEY GOES
• Total spend, distance, cost per km and consumption over 3, 6 or 12 months.
• Spending by category, best month and most expensive month.
• Save a PDF report or export everything as CSV.

PLAN
• Set up inspection, insurance and Mulkiya renewal dates in one step, and see how many days are left.
• Service, oil and tyre reminders by date or by odometer.
• Estimate the fuel cost of a trip in the UAE: tap the start and destination on the map, or type the distance.

YOUR DATA
• No account and no ads.
• Your records stay on your phone. You can save encrypted backups to a folder you choose.
• Import your history from a Fuelio CSV or zip file.

ALSO
• Several cars, light and dark theme, English and Arabic.
• Home screen widget and a Quick Settings tile for quick logging.

ABOUT FUEL PRICES
Sayyara is an independent app. It is not affiliated with, and does not represent, any government entity. Monthly petrol and diesel prices are copied into the app from the UAE Fuel Price Committee announcements. New months arrive with app updates. Always check the price at the pump.
Sources:
Emirates News Agency (WAM): https://www.wam.ae/en
Gulf News price history: https://gulfnews.com/gold-forex/historical-fuel-rates

The trip map needs an internet connection. Map data © OpenStreetMap contributors.
```

## Category and tags

| Field | Value |
|---|---|
| App or game | App |
| Category | Auto & Vehicles |
| Price | Free |
| Tags (up to 5, pick from the list Play Console offers) | Vehicle maintenance, Fuel tracking, Expense tracker, Car |

Tag names are a suggestion. Play Console shows a fixed list, so pick the closest matches.

## Contact details

| Field | Value |
|---|---|
| Email (required, shown publicly) | redbrickdev914@gmail.com |
| Website (optional) | leave empty |
| Phone (optional) | leave empty |

The email is the one already shown on the Tide Wars privacy page. Confirm it is the address you want for this app.

## Privacy policy URL

https://nikhil914.github.io/sayyara/privacy/

## Graphics

| Field | File |
|---|---|
| App icon | `graphics/icon-512.png` |
| Feature graphic | `graphics/feature-graphic-1024x500.png` |
| Phone screenshots, in this order | `graphics/screenshots/01-*.png` to `08-*.png` |

The screenshots were captured from the app on an Android 15 emulator with made-up sample data.

## Left out on purpose

These are in the code but are not claimed, because they do not work for a new user yet or have not been tried:

| Feature | Why it is not in the listing |
|---|---|
| Automatic monthly price updates | `PRICE_FEED_URL` is a placeholder. Prices are bundled up to December 2026. |
| Notifications for reminders and prices | The app never asks for the notification permission, so on Android 13 and later they stay off until the user turns them on in Android settings. The listing only says the due dates are shown. |
| Android Auto and refuel detection | The phone app never asks for the location or car data permissions, station positions are approximate, and it has not been tried in a car. |
| Salik and Darb in trip cost | Gate positions in `Tolls.kt` are approximate and gates are missed. A test trip from Downtown Dubai to Abu Dhabi along the coast showed 0 gates. The trip screen is also left out of the screenshots for this reason. |
| OBD-II | The Bluetooth client is not connected to any screen. |
