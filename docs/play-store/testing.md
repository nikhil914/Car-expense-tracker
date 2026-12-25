# Testing and production access

Rules checked on 24 December 2026: [testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465), [staged rollouts](https://support.google.com/googleplay/android-developer/answer/6346149).

- Personal accounts created after 13 November 2023 need a closed test with at least 12 testers opted in for 14 days in a row before they can apply for production.
- Internal testing does not count towards this.
- Invite more than 12 people. If someone leaves, their 14 days start again.
- Google also looks at whether testers used the app, so ask them to open it several times.

## Tester invite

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

## Feedback form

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

## Production access answers

The wording of the questions can differ a little in Play Console. Replace every [FILL IN] with what really happened. Do not guess numbers.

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

## Rollout

Play does not offer a staged rollout for the first production release: it goes to everyone in the countries you choose. To keep the start small, choose only the United Arab Emirates first.

For each later update choose 10 to 20%, watch crashes and reviews in Android vitals for two or three days, then go to 50% and 100%. The percentage never rises by itself. Halt the rollout if crashes rise.
