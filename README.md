# Project to reproduce KMP BSD socket crash on iOS

This project was made to reproduce a difficult to reproduce crash using BSD sockets through Kotlin Multiplatform on iOS.

## Reproduction Steps

1. Run app on iOS, without a debugger attached. (Debugger prevents app from suspending)
2. Wait a few seconds after app launch (ensures that UDP packets are being sent)
3. Background the app.
4. Lock the phone.
5. Wait 5 seconds.
6. Unlock the phone.
7. Foreground the app.

At this point, most of the time the app closes as soon as it's opened.

There appears to be no crash logs in iOS, seeing this in a production app with crash reporting, no crashes are logged.

This issue can be reproduced with a simple BSD socket implementation or using the Ktor UDP socket.

You can swap between the two socket implementations in `App.kt`
