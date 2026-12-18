# Dust City

A top-down open-world crime game for Android. Everything in it is original: the city, the cars, the jobs.

- Walk, steal cars and drive around an 81x81 tile city with traffic and pedestrians.
- Take jobs from the blue marker: courier runs and car thefts, against a timer, for cash.
- Hurt people and the police come: 1 to 5 stars. They chase you along the roads, ram you and shoot. Get away, or get busted and lose part of your cash.
- Your cash is saved on the phone. The game is offline and asks for no permissions.

## Controls

- Left thumb anywhere on the left half: move on foot, or gas / brake / steer in a car.
- **IN / OUT**: get in the nearest car, or get out.
- **FIRE**: shoot on foot. **BRAKE**: handbrake in a car.

## Get the APK

Every push to `main` runs the **Test and build** workflow. Open the latest run on the Actions tab, download the artifact `dust-city-debug-apk` and install the `.apk` on your phone (allow installs from your browser or file manager when Android asks).

## Code

- `core/`: plain Kotlin with all the rules (city, driving, police, jobs). It has unit tests and no Android in it.
- `app/`: the Android screen, touch controls and drawing.

```
./gradlew :core:test :app:assembleDebug
```
