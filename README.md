# Vyrel Movie Store for Android

The Android version of Vyrel Movie Store. It does the same as the iPhone app: it shows the movies of your PC Vyrel Movie Store
(posters, VJs, series with seasons, My List, resume), plays them over Wi-Fi, and can save ALL movies on the phone
so they play with no PC and no Wi-Fi. The sign-in is kept (the app never signs you out by itself).

It talks to the same phone link of the PC program as the iPhone app, so **nothing changes on the PC**.

## 1. Build the .apk on GitHub (once)

1. Create a new repository on github.com (private is fine) and upload ALL the files of this zip
   (keep the `.github` folder). Easiest: **Add file > Upload files** and drag the contents of the unzipped folder in.
2. Open the **Actions** tab. If asked, press "I understand my workflows, go ahead and enable them".
3. Choose **Build Android app** > **Run workflow**. Wait about 5 to 8 minutes for the green tick.
4. Open the finished run, scroll to **Artifacts** and download **CineVault-Android**. Unzip it: inside is `CineVault.apk`.

## 2. Install on the phone

1. Copy `CineVault.apk` to the phone (USB, WhatsApp to yourself, Google Drive ...) and tap it.
2. Android asks to allow "Install unknown apps" for the app you opened it from: allow it, then press Install.
   If Play Protect says "unrecognised app", press **Install anyway**.
3. A new build installs OVER the old one (same signing key) and keeps your sign-in and the saved movies.
4. If Android asks to find devices on the local network, press **Allow**.

## 3. On the PC

Open Vyrel Movie Store on the PC, sign in as admin and press the **iPhone** button (top right). It shows an address such
as `http://192.168.1.20:8750` (the button works for Android too). Type it into the phone app and sign in with your
Vyrel Movie Store account. If it cannot connect, press **Allow in firewall** in that window. PC and phone must be on the
same Wi-Fi, and Vyrel Movie Store must be open on the PC.

## 4. Put ALL the movies on the phone (once, at home)

1. PC: Vyrel Movie Store open. Phone: same Wi-Fi, plugged in to charge, enough free space.
2. Phone app: sign in, open **Account**, press **Download all movies to this phone**. Keep the app open until it
   finishes (the screen stays on). Posters and banners are saved automatically too.
3. If a download is interrupted (Wi-Fi drops, app closed) press the button again: it continues where it stopped.
4. After that the movies play with no PC and no Wi-Fi. If the PC is off, the app shows only the movies saved on the phone.
5. In the PC program, **Manage > To iPhone** also works for Android: the movies you send are saved by the app by itself.

## What plays

Android plays MP4, M4V, MOV, MKV and WEBM. AVI and WMV are listed but cannot play: convert them to MP4 (H.264).
A few MKV files with unusual sound (for example DTS) may play without sound: MP4 with AAC sound is the safest.

## Where the movies are kept

Inside the app's own storage (`Android/data/com.cinevault.app/files/CineVault`). Uninstalling the app deletes them.
**Account > Delete all downloads** also frees the space.

## For the developer

Kotlin + Jetpack Compose, Media3 (ExoPlayer) for the player, Coil for pictures. `minSdk 24` (Android 7+).
The build is signed with the key in `app/cinevault.keystore` (password `cinevault`) so updates install over each other.
The GitHub workflow is in `.github/workflows/build-android.yml`. To build locally: Android Studio > open this folder > Run.
