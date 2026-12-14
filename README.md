# Custom DM Sounds

An Android app that plays **a different sound for each Instagram DM or group chat**, and can **save their messages**, all stored encrypted on the phone.

Works with **personal** Instagram accounts. There is no Instagram login: the app never asks for your password and doesn't use unofficial APIs. It reads the notifications Instagram already shows on your phone.

## How it works

```
Instagram notification ──► InstagramListener (NotificationListenerService)
                              │
                              ├─► NotificationParser   → identifiers (shortcut / locus / tag / person ID, name)
                              ├─► ConversationMatcher  → your rule for that DM/group, or none = normal behaviour
                              ├─► SoundPlayer          → plays the rule's sound (notification volume, ≤10 s)
                              ├─► MessageArchive       → saves the messages, if "Save messages" is on for that chat
                              └─► CustomNotificationManager → optional silent "Alex · Sound A" notification
```

- Instagram's own notification stays visible. In setup, you set Instagram's DM category to **Silent**, so you only hear your custom sound.
- Silent/vibrate mode and Do Not Disturb are respected (can be turned off).
- When Instagram re-posts the same notification, the sound doesn't play again, and bursts of messages play the sound only once.

## First launch

1. **Connect**: grant *Notification access*. This replaces an Instagram login.
2. **Silence Instagram's DM sound**: a button opens Instagram's notification settings.
3. **Pick a DM or group**: search conversations by name, with All / DMs / Groups filters, then choose a sound (any audio file or a phone sound) and optionally turn on **Save messages**.

> Android 13+ and sideloaded APK: the notification-access switch may be greyed out ("Restricted setting").
> Open **App info → ⋮ → Allow restricted settings**, then try again.

## Limitations

- The conversation list only shows chats that have sent you a notification since setup. Instagram gives personal accounts no way to list or search their inbox.
- Saved messages are only those that arrived as notifications while saving was on. Older history can't be fetched. A chat you're actively viewing in Instagram usually produces no notification, so those messages aren't saved.
- How reliably a conversation can be identified depends on what Instagram puts in its notifications. The **Notification inspector** screen shows exactly that, with message text hidden. A stable ID (shortcut / locus / tag / person) is ideal. Name-only matching breaks if the person renames.

## Privacy & security

- **Everything on disk is encrypted** (`storage/CryptoBox.kt`): AES-256-GCM with a key generated in the **Android Keystore**. The key is non-exportable and usually hardware-backed, so only this app on this phone can decrypt the files. GCM also detects tampering.
- **No internet permission**: the app can't send anything anywhere.
- No cloud backup and no device-to-device transfer (`data_extraction_rules.xml`). Uninstalling the app destroys the key and the data.

## Build

Requirements: JDK 17 and an Android SDK with platform 37.

```bash
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Stack: Kotlin, Jetpack Compose (Material 3), kotlinx.serialization, AGP 9.5, minSdk 26, targetSdk 36.

## Project layout

```
app/src/main/java/com/qx/dmsounds/
├── notifications/  InstagramListener, NotificationParser, Deduplicator, CustomNotificationManager
├── conversations/  Conversation, ParsedNotification, ConversationMatcher, ConversationRepository
├── audio/          SoundPlayer
├── storage/        CryptoBox (Keystore AES-GCM), SoundDatabase (encrypted JSON files)
└── ui/             Onboarding, Home, ConversationPicker, Conversation (editor), SoundPicker, Messages, Inspector
```
