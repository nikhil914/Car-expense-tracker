# Play Console checklist

Do the steps in order. Paste the grey blocks as they are. Images are in `graphics/`. Reasons and proof for each form answer: [app-content.md](app-content.md).

**Before the first upload: the package name `ae.redbrickdev.sayyara` can never change after it.** If you want another name, say so before step 13.

## Prepare

1. Save the upload keystore and its passwords somewhere safe outside GitHub.
2. Open the pull request, check it and merge it with **Create a merge commit** (not squash). This publishes the GitHub release v0.2.5 and, if the Google Cloud variables are set, uploads the bundle to internal testing.
3. If it was not uploaded for you, download `sayyara-phone-v0.2.5.aab` from the GitHub release. Never upload the automotive file.

## Set up the app

4. **Create app** (skip if it exists). Language: English (United States). Type: App. Price: Free. Accept the declarations. App name:

```text
SayyaraFuel: Car Fuel Tracker
```

5. **Store settings.** Category: Auto & Vehicles. Tags: Vehicle maintenance, Fuel tracking, Expense tracker, Car, or the closest ones in the list. Contact email: [FILL IN], it is shown publicly. Leave website and phone empty.

6. **Main store listing, short description:**

```text
Log fuel, Salik, parking and service costs. See your real km/L and cost per km.
```

7. **Main store listing, full description:**

```text
SayyaraFuel keeps every cost of your car in one place, made for drivers in the UAE.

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
SayyaraFuel is an independent app. It is not affiliated with, and does not represent, any government entity. Monthly petrol and diesel prices are copied into the app from the UAE Fuel Price Committee announcements. New months arrive with app updates. Until then the app marks the price as provisional. Always check the price at the pump.
Source: Emirates News Agency (WAM), https://www.wam.ae/en

The trip map needs an internet connection. Map data © OpenStreetMap contributors.
```

8. **Main store listing, graphics.** Icon: `icon-512.png`. Feature graphic: `feature-graphic-1024x500.png`. Phone screenshots: `01-home.png` to `08-home-arabic.png`, in that order.

## App content

9. **Privacy policy:**

```text
https://nikhil914.github.io/sayyarafuel/privacy/
```

10. **Data safety.**
    - Collects or shares required data types: Yes.
    - All data encrypted in transit: Yes.
    - Account creation: My app does not allow users to create an account.
    - Way to request data deletion: No.
    - Tick only these three types:

| Data type | Collected | Shared | Ephemeral | Required or optional | Purpose |
|---|---|---|---|---|---|
| Location > Precise location | Yes | No | No | Optional | App functionality |
| App info and performance > Diagnostics | Yes | No | No | Required | Analytics, App functionality |
| Device or other IDs | Yes | No | No | Required | Analytics |

11. **Content rating.** Category: All other app types. Answer No to every question about violence, sexual content, language, drugs, gambling, user interaction, sharing location with other users, purchases, and browser or search.

12. **The other forms.**

| Form | Answer |
|---|---|
| Ads | No, my app does not contain ads |
| App access / Sign-in details | All functionality is available without special access |
| Target audience | 18 and over only. Not appealing to children |
| Advertising ID | No |
| Government apps | No |
| Financial features | My app doesn't provide any financial features |
| Health | My app doesn't provide any health features |
| News | No |

If Play asks for a location permission declaration, an old bundle (0.2.2) is still in a draft. Remove it from the draft.

## Internal testing

13. **Testing > Internal testing > Create release.** Keep the default app signing (Google creates the app signing key). Upload the bundle, or open the release that was uploaded for you. Release notes:

```text
<en-US>
First release of SayyaraFuel.
• Log fill-ups with the UAE fuel price for that month already filled in
• See your real km/L and cost per km
• Track Salik, parking, service, insurance and other costs
• Get reminders for Mulkiya, insurance and service
• Works in English and Arabic, with no account and no ads
</en-US>
```

14. Add your own email as a tester, open the opt-in link and install on a real phone. Check that the app opens, the map loads, a receipt scan works and a reminder notifies you.

## Closed testing

Needed only for a personal account created after 13 November 2023. Internal testing does not count.

15. **Testing > Closed testing.** Country: United Arab Emirates, plus any country your testers' accounts belong to. Add an email list with 15 to 20 people. Promote the tested release and send it for review.
16. Make the feedback form in Google Forms with these questions:

Make it in Google Forms. Do not ask for names or plate numbers.

1. Which phone and Android version do you use? (short answer)
2. How many days did you open the app in the last two weeks? (1 / 2 to 4 / 5 to 9 / 10 or more)
3. What did you try? (tick all: fill-up, charging, other cost, reminder, stats, trip cost, receipt scan, backup, import, widget, Arabic)
4. How easy was it to add a fill-up? (1 hard to 5 easy)
5. Did the km/L and the fuel price look right to you? (yes / no / not sure, and why)
6. Did a reminder notify you on time? (yes / no / did not try)
7. Did the app crash, freeze or show something wrong? What were you doing? (long answer)
8. What is missing or confusing? (long answer)
9. Would you keep using it? (yes / maybe / no, and why)

17. When the review is approved, send this with both links filled in:

```text
Hi! I made an Android app called SayyaraFuel. It tracks fuel and car costs for drivers in the UAE. Can you help me test it before it goes on Google Play?

1. Send me the Gmail address you use on your phone.
2. When I confirm, open this link on your phone and tap "Become a tester": [OPT-IN LINK]
3. Install the app from the Play link on that page.
4. Please stay in the test for at least 14 days, and don't leave it or uninstall the app before then.

During the two weeks, please try:
- adding your car and your next two fill-ups
- adding a cost, such as parking or Salik
- setting a reminder and checking that it notifies you
- opening Stats
- Arabic, if you read it

It is free, has no ads and needs no account. Your records stay on your phone.
Tell me about anything odd or confusing with this short form: [FORM LINK]
Thank you!
```

18. Wait until at least 12 testers have been opted in for 14 days in a row. If someone leaves and comes back, their 14 days start again. Write down feedback and what you change.

## Production

19. **Dashboard > Apply for production.** The wording of the questions can differ a little in Play Console. Replace every [FILL IN] with what really happened. Do not guess numbers.

**How did you recruit users for your closed test?**

```text
I invited [FILL IN: number] people who drive in the UAE, through [FILL IN: friends, colleagues, groups]. [FILL IN: number] opted in and stayed opted in for at least 14 days.
```

**How easy was it to recruit testers?**

```text
[FILL IN: pick the option that is true]
```

**Describe the engagement you received from testers.**

```text
Testers used the app on their own phones for [FILL IN] days. [FILL IN: number] added fill-ups, [FILL IN] added other costs and [FILL IN] set reminders. Features that were used less: [FILL IN]. This is [FILL IN: similar to / different from] how I expect real users to use it, because [FILL IN].
```

**Summarise the feedback and how you collected it.**

```text
I collected feedback with a short Google Form and [FILL IN: messages, calls]. [FILL IN: number] people answered. The main points were: [FILL IN].
```

**Who is the app for?**

```text
Adults who drive in the United Arab Emirates and want to know what their car costs. It works for petrol, diesel, hybrid and electric cars, in English and Arabic.
```

**How does the app provide value to users?**

```text
It keeps fuel, charging, tolls, parking, service, insurance and other car costs in one place. The UAE fuel price for each month is already in the app, so a fill-up can be logged by typing only the amount paid. The app works out km/L and cost per km, also when a tank was filled partly or a fill-up was missed. It reminds drivers about Mulkiya, insurance and service dates. Records stay on the phone, with no account and no ads.
```

**How many installs do you expect in the first year?**

```text
[FILL IN: pick the option you believe in]
```

**What changes did you make based on the closed test?**

```text
[FILL IN: list the changes and the version each one shipped in]
```

**How did you decide that the app is ready for production?**

```text
Automated tests cover the consumption, price, import and reminder calculations, and run on every change. The main screens were checked on an Android 15 emulator, including small screens, large text, rotation, the back button and use without internet. In the closed test, [FILL IN: number] testers used it for [FILL IN] days. Open crash reports in Play Console: [FILL IN]. Known problems still open: [FILL IN].
```

20. When access is granted: **Production > Create release** with the tested bundle, country United Arab Emirates only, and send it for review. Play has no staged rollout for a first production release.
21. For every later update, start the rollout at 10 to 20%, watch crashes for two or three days, then raise it to 50% and 100% yourself.
