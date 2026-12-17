# Stonechat AI

A local-first, model-agnostic FOSS AI chat client for Android, built with Jetpack Compose and Material 3.

## Features

- **Provider catalog from models.dev:** search providers, connect with an API key, inspect available models, and add an exact custom model ID when a catalog is incomplete.
- **Three streaming protocols:** OpenAI-compatible Chat Completions, Anthropic Messages, and Gemini native APIs. Unsupported models.dev providers (for example, providers requiring OAuth or cloud signing) are identified rather than silently misconfigured.
- **Responsive conversations:** recent chats in a modal phone drawer or an always-visible tablet/desktop drawer.
- **Model picker:** grouped providers, global model search, reasoning modes, capability labels, and custom models.
- **Chat UX:** streamed tokens, collapsible reasoning, Markdown and syntax-colored code blocks, copy/edit prompts, copy/regenerate responses, and image/video attachments for models that advertise support.
- **Web tools:** optional model function calling with Exa, Firecrawl, or TinyFish (TinySearch + TinyFetch). Search and URL-fetch providers can be selected independently.
- **Background responses:** application-scoped generation with a foreground-service notification and Stop action.
- **Private local setup:** Android Keystore-backed AES/GCM credential encryption, DataStore ciphertext, private attachment copies, and backup exclusions.

## Build

Use the included Gradle wrapper and Android SDK platform 37.2 (`compileSdk` 37.2, `targetSdk` 37):

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug
```

Open **Settings → Model providers** to connect a provider. Open **Settings → Web search & fetching** to enable web tools. No keys are included in the project.

## Implementation notes

Ktor's OkHttp engine is used for ordinary JSON requests and non-buffered SSE streaming. Room stores conversations and provider capability snapshots. Hilt supplies application-scoped dependencies, ViewModels own UI state, and type-safe Navigation Compose routes connect screens.

See [AGENTS.md](AGENTS.md) for architecture and contribution guidance and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for icon attribution.
