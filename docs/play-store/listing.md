# Store listing

Copy each block into Play Console > Grow users > Store presence > Main store listing. Default language: English (United States). Based on version 0.2.4 (11).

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
• Forgot one? Pick the date you filled up and the right month's price is used.
• After you save, see how this tank compares with your usual km/L.
• Partial and missed fill-ups are handled in your average.
• Log charging sessions in kWh for electric cars and plug-in hybrids.
• Scan a fuel receipt from a photo to fill in the amount. The text is read on your phone.

EVERY OTHER COST
• Salik, Darb, parking, Mulkiya, inspection, insurance, service, tyres, fines and car wash.
• Add everyday costs straight from the home screen.
• Prepare a parking SMS for Dubai, Abu Dhabi or Sharjah. Your messages app opens with the text ready, and you press send.
• Set a monthly budget and see what is left.

SEE WHERE THE MONEY GOES
• Total spend, distance, cost per km and consumption over 3, 6 or 12 months.
• Spending by category, best month and most expensive month.
• Save a PDF report or export everything as CSV.

PLAN
• Set up inspection, insurance and Mulkiya renewal dates in one step, and see how many days are left.
• Service, oil and tyre reminders by date or by odometer, with a notification if you allow it.
• Estimate the fuel cost of a trip in the UAE: tap the start and destination on the map, or type the distance.

YOUR DATA
• No account and no ads.
• Your records stay on your phone. You can save encrypted backups to a folder you choose.

ALSO
• Several cars, light and dark theme, English and Arabic.
• Home screen widget and a Quick Settings tile for quick logging.

ABOUT FUEL PRICES
Sayyara is an independent app. It is not affiliated with, and does not represent, any government entity. Monthly petrol and diesel prices are copied into the app from the UAE Fuel Price Committee announcements. New months arrive with app updates. Until then the app marks the price as provisional. Always check the price at the pump.
Source: Emirates News Agency (WAM), https://www.wam.ae/en

The trip map needs an internet connection. Map data © OpenStreetMap contributors.
```

## Release notes (max 500)

```text
<en-US>
First release of Sayyara.
• Log fill-ups with the UAE fuel price for that month already filled in
• See your real km/L and cost per km
• Track Salik, parking, service, insurance and other costs
• Get reminders for Mulkiya, insurance and service
• Works in English and Arabic, with no account and no ads
</en-US>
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
| Email (required, shown publicly) | [FILL IN] |
| Website (optional) | leave empty |
| Phone (optional) | leave empty |

## Privacy policy URL

https://nikhil914.github.io/sayyara/privacy/

## Graphics

| Field | File |
|---|---|
| App icon | `graphics/icon-512.png` |
| Feature graphic | `graphics/feature-graphic-1024x500.png` |
| Phone screenshots, in this order | `graphics/screenshots/01-*.png` to `08-*.png` |

The screenshots were captured from version 0.2.4 on an Android 15 emulator with made-up sample data.

## Left out on purpose

These are in the code but are not claimed:

| Feature | Why it is not in the listing |
|---|---|
| Automatic monthly price updates | The app reads new prices from a file in the repository, or from a table on fares.net. Neither is an official source with a guarantee. |
| Android Auto and refuel detection | Switched off in the phone app for the first release. Never tried in a car. |
| Salik and Darb in trip cost | Gate positions in `Tolls.kt` are approximate and gates are missed. A test trip from Downtown Dubai to Abu Dhabi showed 0 gates. The app now says so under the estimate. |
| Import | It reads files from one other fuel app only. Naming that brand in the listing is avoided. |
| OBD-II | The Bluetooth client is not connected to any screen. |
