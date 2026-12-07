# V Drive — Android starter project

V Drive is an offline-first Android app starter for a single administrator managing a small vehicle-rental fleet. It uses a local SQLite database on the phone. No account, cloud database, or internet connection is required for the app's current core functions.

## Included in this first build

- Add and view vehicles (registration, make, model, colour, default daily rate)
- Add and view customers (name, mobile, WhatsApp, address, driving-licence number)
- Create and view bookings
- Booking overlap validation for the same vehicle (overlapping confirmed bookings are rejected)
- Local dashboard counts

Booking date/time input must use `YYYY-MM-DD HH:MM` in 24-hour time, for example `2026-12-10 09:30`. Return time must be after pickup time. A booking is linked using the vehicle registration and the customer's mobile number.

## Important limitations of this first APK

This is an initial working foundation, not the complete feature list discussed for V Drive. It does **not yet** include vehicle/customer photo and document storage, document encryption, app PIN/biometric lock, pickup/return inspection, payment transactions, booking extension workflow, reminders/notifications, reports, maps, or backup/restore. Do not enter sensitive identity information or use this version as the sole record system until those protections and backup features are implemented. The current customer form stores the licence number as ordinary local database text.

## Build an APK with GitHub Actions (no Android Studio needed)

1. Sign in to GitHub in your browser and create a new **private** repository named `v-drive`.
2. On the repository page, choose **Add file → Upload files**.
3. Upload the *contents* of this project folder (including the `.github` folder), then commit to the `main` branch.
4. Open the repository's **Actions** tab. Select **Build V Drive APK** and choose **Run workflow** if it has not started automatically after the commit.
5. Wait for the workflow to finish with a green check mark. Open the completed workflow run and find **Artifacts** at the bottom.
6. Download `v-drive-debug-apk`. Extract the ZIP on your computer or phone to get `app-debug.apk`.
7. Transfer `app-debug.apk` to your Android phone and open it. If Android asks, allow installation from the app/file manager you used. Only install APKs you built from this repository.

The workflow builds a debug APK. It is suitable for personal testing, not Play Store distribution. GitHub Actions is the build service; the app itself does not send your vehicle/customer data to GitHub or any cloud service.

## Technical details

- Kotlin, Jetpack Compose, Android SDK 35
- Minimum Android version: Android 8.0 (API 26)
- Local SQLite database: `vdrive.db`
- Application ID: `com.trescope.vdrive`
- Workflow: `.github/workflows/android.yml`
