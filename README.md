# Tiyake

World trivia for Android, with extra Ethiopia. "Tiyake" is Amharic for "question". Hard, tricky questions.

- **Play**: endless survival, three lives, harder questions as you go. Ten right in a row gives a life back.
- **Daily 10**: ten questions, the same for everyone on the same date. Share your result as a row of green and red squares.
- **Topics**: Gotchas (tricky), World, History, Science, Nature, Sports, Film & TV, Music, Books & Words, Food & Drink, Culture, Tech, Africa, Ethiopia, plus Numbers and Flags, which are made fresh every time.
- **Lifelines**: 50:50 twice and one Skip per run.
- Offline. No permissions. Your best score and streak stay on the phone.

## Get the APK

Every push to `main` builds the app. On your phone open the **Releases** page of this repo, tap `tiyake.apk` under "Tiyake (latest build)" and open it. Android will ask to allow installs from your browser.

## Questions

`app/src/main/assets/questions.txt` has the written questions, one per line:

```
ETH|2|Question text?|Right answer|Wrong 1|Wrong 2|Wrong 3|Optional note shown after answering
```

Categories: ETH AFR WLD HIS SCI NAT SPO CUL TEC. Difficulty is 1 to 3. The tests check every line (four different options, no duplicates) and the generators (capitals, currencies, flags, elements, sums) against their tables.

## Code

- `core/`: plain Kotlin with the questions, generators and game rules. It has unit tests.
- `app/`: the Compose screens (splash, home, play, result).

```
./gradlew :core:test :app:assembleDebug
```
