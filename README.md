# Chatbot — a Kotlin Multiplatform AI chatbot

A cross-platform AI chatbot built as a hands-on Kotlin Multiplatform (KMP)
course project. One shared Kotlin codebase and one shared Compose Multiplatform
UI drive both an Android app and an iOS app.

> Status: **post-v0.3.0-viewmodel** — everything above, plus a real
> `ClaudeRepository` that posts to the Anthropic Messages API over
> Ktor and streams tokens back via SSE parsed directly off the
> response `ByteReadChannel`. The `HttpClient` factory is
> expect/actual — OkHttp on Android, Darwin on iOS. The `ChatViewModel`
> still defaults to `FakeAiRepository` so the app runs with zero
> configuration; swap in `ClaudeRepository.create(apiKey = ...)` to
> talk to the real model.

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
|      4 | Wire Ktor + kotlinx-serialization in `data/` (LLM calls) | done (merged into Lesson 5) |
|      5 | Streaming Anthropic responses via Ktor + SSE             | done (HEAD) |
|      6 | Persistence: history with SQLDelight/DataStore           | coming soon |
|      7 | Polish: Material 3 theming, dark mode, iOS parity pass   | coming soon |
|      8 | Release builds & signing (Android + iOS)                 | coming soon |

## License

TBD.
