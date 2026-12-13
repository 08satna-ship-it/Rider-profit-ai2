# Ride Profit AI 2.0

Fresh Android Kotlin project for a ride-profit decision helper.

## Default calculation settings
- Mileage: 60 km/L
- Petrol: ₹103/L
- Maintenance: ₹0.50/km (editable in `MainActivity.kt`)
- Minimum net profit target: ₹10/km

## Build
Run `gradle assembleDebug` with JDK 17 and Android SDK installed, or push to GitHub and run the `Build Ride Profit AI 2 APK` workflow under Actions.

## Screen scanning
The app asks Android's MediaProjection permission and captures one screen frame for on-device ML Kit text recognition. It attempts to detect a fare and a distance, then places them in editable fields. Check the values before calculating: OCR may confuse amounts, pickup distance, drop distance, or unrelated numbers.

## Important limitations
- This MVP scans one screen frame after the user grants permission; it is not a continuous background monitor.
- It does not press Rapido's Accept/Reject controls or automate bookings.
- The app gives an estimate, not guaranteed earnings. Waiting time, dead kilometres, tolls, incentives, cancellations, and traffic are not included.
- For a correct total distance, include pickup-to-customer distance plus trip distance if both apply.
