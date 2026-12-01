# Έχει γιορτή σήμερα (Exei giorti simera)

Native Android app (Kotlin, Jetpack Compose, Room) για να μην ξεχνάς ποτέ τις ονομαστικές γιορτές των ανθρώπων σου.

## Features

- **Σήμερα (home):** who from your list celebrates today, with one-tap contact buttons; tomorrow; the next 30 days; and every name celebrated today (live from the eortologio.gr RSS feed, falling back to offline data).
- **Λίστα:** people with full name (required) plus optional phone, Messenger, Instagram and email. Filter all / favorites / others, search, star to favorite.
- **Import phone contacts:** the «+» button offers "Νέο άτομο" or "Εισαγωγή από τις επαφές του κινητού". The import adds every contact (name, best phone number, email), finds each nameday and skips people already in the list.
  - **Unclear names get flagged.** A name is flagged when it is only family, affection or service words ("Μαμά", "Μπαμπάς", "Γιαγιά", "Νονά", "Αγάπη μου", "Ταξί", "Mom"), contains no letters, or matches no nameday. The result dialog, a banner on the list and a warning on each row lead to **Έλεγχος ονομάτων**. There you can type the real name (the matching nameday shows as you type), keep the name as it is, or delete the contact, either one by one or all at once.
  - The family-word check comes before the nameday lookup on purpose: "Μαμά" would otherwise match St Mamas (Μάμας) and "Νονά" would match Νόννα.
- **Phone tap:** choose Κλήση, SMS, Viber or WhatsApp. SMS, WhatsApp and email are prefilled with your wish message (editable in Settings).
- **Ημερολόγιο:** month grid that marks the days people on your list celebrate (gold dots for favorites); tap a day to see them and every other name celebrated that day.
- **Nameday detection:** typing a name suggests its nameday(s), including Greeklish ("Giorgos") and surname-first entries. You can untick dates, search another name, pick a fixed date, use All Saints' Day, or set "no nameday".
- **Theme:** Settings → Εμφάνιση lets you pick Συστήματος (follow the phone), Φωτεινό (light) or Σκοτεινό (dark). The status bar icons follow the choice.
- **Notifications:** by default the day before (19:00) and on the day (09:00), and both times can be changed. Favorites can instead have custom reminders (e.g. 3 days before at 10:30). You can turn off reminders for people who are not favorites. Notifications include Call / SMS / WhatsApp actions.

## Nameday data

`app/src/main/assets/namedays.json` is built from www.eortologio.gr by `tools/build_namedays.py`
(986 entries, plus the names without a nameday). Movable feasts are stored as rules (Easter offset, St George/St Mark
moving after Easter, Chloe, Forefathers' Sunday) and computed per year, so the data works every year
offline. Re-run the script once a year if you want to pick up changes from the site:

```
python tools/build_namedays.py
```

## Build

Open the folder in Android Studio (Ladybug or newer) and run the `app` configuration. The Gradle wrapper jar isn't
included. Android Studio uses `gradle/wrapper/gradle-wrapper.properties` directly, or you can run `gradle wrapper` once to
generate it for command-line builds.

- minSdk 26, target/compile SDK 35
- Unit tests: `./gradlew test` (Easter and movable-feast rules, name matching, reminders, RSS parsing)
