# Intentional App Locker

Mindful Android application designed to curb impulsive app usage by introducing intentional hurdles. Instead of simple passwords or arbitrary timers, the locker intercepts locked apps and prompts you to submit a structured justification (a reason and three potential benefits) before granting access.

## Features

*   **Mindful Decision Desk:** A gorgeous Material 3 overlay screen that forces intentionality before opening distracting apps.
*   **Active App Interception:** Uses Android's `UsageStatsManager` and Draw-Over-Apps overlay permissions to intercept launched apps instantly.
*   **Swipe-to-Relock Mechanism:** Approvals are persistent and do not rely on arbitrary timers; instead, an app is securely relocked the moment you swipe it away from your Recent Apps list.
*   **Auto-Restart on Boot:** A system BroadcastReceiver (`BootReceiver`) automatically resumes the monitoring service upon device reboot if it was left enabled.
*   **Local History & Configuration:** Powered by a Room SQLite database that stores your locked applications and logs all submitted justifications locally and securely.
*   **Modern Android Architecture:** Written entirely in Kotlin utilizing Jetpack Compose, state-driven ViewModels, and Coroutines.