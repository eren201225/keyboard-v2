# My Keyboard (Native Android System IME)

A complete Kotlin `InputMethodService` Android keyboard app with **live in-app customization**, **single clean top bar**, **More All-Features Drawer**, **Emoji / Stickers / GIFs / Emoji Kitchen**, **Clipboard Manager**, **Edit D-Pad**, **Offline AI Writer**, **Glide Typing**, and **8 built-in languages** — all customizable right inside the installed APK without rebuilding!

## How to Build a Real APK via GitHub Actions
1. Unzip this folder and push it to your GitHub repository.
2. Open **Actions** on GitHub and run **Build My Keyboard Android APK**.
3. Wait for the green checkmark (~3–5 min), then download **`My-Keyboard-APK`**.
4. Unzip and install **`app-debug.apk`** on your Android phone.
5. Open **My Keyboard** → **Enable** → **Select** → customize themes, fonts, numbers, layout, and shortcuts live!

## Features Included Inside the APK
- **In-App Customization Studio (`MainActivity.kt`)**: 8 themes + accent colors, Top Number Keys (Row / Corner Hints / Hidden), Layout (Full / Left / Right / Split), 6 key shapes, sliders (height, radius, gaps, opacity, font size, haptic, long-press), 10 Unicode output font styles, bottom row & spacebar settings, smart typing switches, 8 languages, and custom word/shortcut dictionary (all persisted in `SharedPreferences`).
- **Clean Top Bar + More Drawer (`TypeCraftIME.kt`)**: Only **More (`⊞`)** + live **Word Suggestions** (expandable grid), opening Emoji (searchable + recents), Stickers, animated GIF reaction cards, Emoji Kitchen mixer, Clipboard Manager, Text Edit D-Pad, Offline AI Writer, Voice Typing, Quick Toggles, and Settings shortcut.
- **Native Canvas Keyboard (`KeyboardCanvasView.kt`)**: Corner number hints with long-press digits, key-press preview bubble, smooth glide trail, spacebar cursor scrub, swipe-left backspace word delete, click sound, and haptic feedback.
