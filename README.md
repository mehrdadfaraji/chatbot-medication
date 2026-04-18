# Chatbot — a Kotlin Multiplatform AI chatbot

A cross-platform AI chatbot built as a hands-on Kotlin Multiplatform (KMP)
course project. One shared Kotlin codebase and one shared Compose Multiplatform
UI drive both an Android app and an iOS app.

> Status: **v0.3.0-viewmodel** — domain models, `AiRepository` +
> `FakeAiRepository`, a cancellation-aware `ChatViewModel` with
> `ChatUiState`, and a Compose `ChatScreen` with typing indicator,
> live-streaming bubbles, auto-scroll, and busy-state send button.
> Unit tests for the ViewModel run green on both Android (JVM) and
> iOS (Kotlin/Native). The real LLM call is wired in Lesson 4.

## Tech stack

| Area            | Choice                                                         |
| --------------- | -------------------------------------------------------------- |
| Language        | Kotlin 2.3.20                                                  |
| UI              | Compose Multiplatform 1.10.3 (shared `commonMain` UI)          |
| Android         | AGP 8.11.2, compile/target SDK 36, min SDK 24                  |
| iOS             | Xcode 26 / iOS 18.2+, Kotlin/Native framework (`ComposeApp`)   |
| Build           | Gradle 8.14.3, version catalog (`gradle/libs.versions.toml`)   |
| Networking      | Ktor 3.4.2 (OkHttp on Android, Darwin on iOS)                  |
| Serialization   | kotlinx-serialization-json 1.10.0                              |
| Testing         | kotlin-test, kotlinx-coroutines-test 1.10.2, Turbine 1.2.1     |

## Project layout

```
chatbot/
├── composeApp/                              # shared KMP module + Android app
│   └── src/
│       ├── commonMain/kotlin/com/example/chatbot/
│       │   ├── data/                        # API clients, DTOs, repositories
│       │   ├── domain/                      # models, use-cases
│       │   └── ui/                          # Compose screens & view-models
│       ├── androidMain/                     # Android entry point (MainActivity)
│       └── iosMain/                         # iOS entry point (MainViewController)
├── iosApp/                                  # Xcode project that embeds ComposeApp.framework
├── gradle/libs.versions.toml                # single source of truth for versions
└── settings.gradle.kts
```

## Getting started

Prerequisites: JDK 17+, Android SDK 36 (`ANDROID_HOME` or `sdk.dir` in
`local.properties`), Xcode 26 with an iOS 18.2+ simulator.

### Android

```shell
./gradlew :composeApp:installDebug
adb shell am start -n com.example.chatbot/.MainActivity
```

### iOS

```shell
open iosApp/iosApp.xcodeproj
# then press ⌘R in Xcode — the "Compile Kotlin Framework" build phase
# calls ./gradlew :composeApp:embedAndSignAppleFrameworkForXcode automatically.
```

To sign for a real device, set `TEAM_ID` in `iosApp/Configuration/Config.xcconfig`.

## Lesson roadmap (coming soon)

| Lesson | Title                                                    | Status      |
| -----: | -------------------------------------------------------- | ----------- |
|      1 | Scaffold KMP project with Compose Multiplatform UI       | done — v0.1.0-setup |
|      2 | Design the domain model & the chat screen skeleton       | done — v0.2.0-ui-skeleton |
|      3 | Implement `ChatViewModel`, streaming UI & tests          | done — v0.3.0-viewmodel |
|      4 | Wire Ktor + kotlinx-serialization in `data/` (LLM calls) | coming soon |
|      5 | Streaming responses with Ktor SSE / Flow                 | coming soon |
|      6 | Persistence: history with SQLDelight/DataStore           | coming soon |
|      7 | Polish: Material 3 theming, dark mode, iOS parity pass   | coming soon |
|      8 | Release builds & signing (Android + iOS)                 | coming soon |

## License

TBD.
