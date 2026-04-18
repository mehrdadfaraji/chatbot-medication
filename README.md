# Chatbot — a Kotlin Multiplatform AI chatbot

A cross-platform AI chatbot built as a hands-on Kotlin Multiplatform (KMP)
course project. One shared Kotlin codebase and one shared Compose Multiplatform
UI drive both an Android app and an iOS app.

> Status: **v0.4.0-groq-api** — real token streaming from Groq Cloud
> (OpenAI-compatible chat-completions) wired up through
> `GroqRepository`, with `ClaudeRepository` kept alongside for
> reference. The API key is sourced from `local.properties` (gitignored)
> and exposed per platform: `BuildConfig.GROQ_API_KEY` on Android via
> `buildConfigField`, and a generated `Secrets.kt` on iOS written by a
> Gradle task into the `iosMain` source set. `provideAiRepository()`
> is expect/actual — each platform hands the common factory its raw
> key, and the common code falls back to `FakeAiRepository` when the
> key is blank so a fresh clone still builds and runs offline. `App.kt`
> is the single production wire-up: `ChatScreen(viewModel { ChatViewModel(provideAiRepository()) })`.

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
`local.properties`), Xcode 26 with an iOS 18.2+ simulator, and a
[Groq Cloud](https://console.groq.com/) API key.

### API key setup

Append your Groq key to `local.properties` (which is gitignored):

```properties
groq.api.key=gsk_your_key_here
```

That one line is all the configuration needed. At build time:

- Android gets `com.example.chatbot.BuildConfig.GROQ_API_KEY` populated
  via `buildConfigField` in `composeApp/build.gradle.kts`.
- iOS gets a generated `com.example.chatbot.Secrets.GROQ_API_KEY`
  written into `composeApp/build/generated/iosSecrets/` by the
  `:composeApp:generateIosSecrets` task, which is wired into the
  `iosMain` source set.

If the key is missing or blank, `provideAiRepository()` falls back to
`FakeAiRepository` automatically — handy for PR reviewers or CI where
you don't want to plumb secrets.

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
|      5 | Streaming LLM responses via Ktor + SSE (Claude + Groq)   | done — v0.4.0-groq-api |
|      6 | Persistence: history with SQLDelight/DataStore           | coming soon |
|      7 | Polish: Material 3 theming, dark mode, iOS parity pass   | coming soon |
|      8 | Release builds & signing (Android + iOS)                 | coming soon |

## License

TBD.
