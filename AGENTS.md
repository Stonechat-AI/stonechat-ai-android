# Stonechat AI — agent guide

Stonechat AI is a model-agnostic, FOSS Android assistant built with Kotlin, Jetpack Compose Material 3, Hilt, Room, DataStore, coroutines/Flow, and Ktor (OkHttp engine). The package is currently `com.example.stonechat_ai`; preserve it unless deliberately migrating the application ID.

## Commands

- Build: `./gradlew assembleDebug`
- Unit tests: `./gradlew testDebugUnitTest`
- Lint: `./gradlew lintDebug`
- Instrumentation tests (device required): `./gradlew connectedDebugAndroidTest`

Run unit tests after changes. Do not commit API keys, `local.properties`, generated build files, or real conversation/credential databases.

## Architecture

- `domain/model`: serializable provider, model, conversation, message, attachment, and web-tool models.
- `data/catalog`: models.dev retrieval, protocol/capability mapping, on-disk catalog cache.
- `data/local`: Room persistence and DataStore. API keys are encrypted with AES/GCM using a non-exportable Android Keystore key. Never log decrypted keys or add them to backups. Add explicit Room migrations for schema changes; do not destructively recreate user conversations.
- `data/remote`: OpenAI-compatible, Anthropic Messages, and Gemini streaming adapters plus web-search/fetch clients.
- `data/repository`: provider, conversation, and web configuration coordination.
- `generation`: application-scoped streaming/tool-call loop. It must not depend on a ViewModel or Activity lifecycle.
- `service`: foreground notification for active generation. Stop it as soon as no work remains and handle Android 15+ `dataSync` timeouts.
- `ui`: state holders are Hilt ViewModels; Compose screens observe state with `collectAsStateWithLifecycle`. Navigation uses type-safe routes.
- `ui/components`: reusable message, Markdown, model-picker, and icon components.

Keep network DTOs tolerant of unknown fields. models.dev is an unversioned, changing dataset, so persist only the subset needed for configured providers and retain cached/offline behavior.

## Compose conventions

- Use Material 3 defaults unless the user requests a theme change.
- Do not add `androidx.compose.material:material-icons-*`; it is no longer recommended. Use local Material Symbols vector drawables through `painterResource`.
- Support compact and expanded windows: recent chats are a modal drawer on phones and a permanent drawer at expanded widths.
- Add previews for reusable screens/components without making network or database calls.
- Keep streaming work out of composition. Side effects belong in ViewModels/repositories; UI events should be explicit functions.

## Network conventions

Ktor is shared by catalog, LLM, and web APIs. Stream SSE with `prepareRequest(...).execute` and read the body channel inside `execute`; a normal `post` can buffer the entire response. Check non-2xx responses before parsing events. Never enable BODY-level HTTP logging in production because prompts and credentials are sensitive.

Chat Completions is the broad OpenAI-compatible transport. Anthropic and Gemini use their native endpoints. Some models.dev providers require OAuth, cloud credentials, request signing, or non-chat APIs; display them as unsupported instead of sending an API key to an incompatible endpoint.

Web tools are model function calls, not hidden prompt scraping. Exa supports search and contents, Firecrawl supports search and scrape, and TinyFish supports TinySearch and TinyFetch. Limit returned content before adding it to model context.

## Security and privacy

- Use HTTPS for built-in endpoints. Custom provider support should reject cleartext except explicitly supported local development endpoints.
- Copy selected attachments into app-private storage so background requests and chat history do not depend on temporary URI grants.
- Do not back up credentials or copied private attachments. Room chats are local and unencrypted in this version; say so in privacy documentation.
- Never expose raw tool/API error responses if they may echo authorization headers.

## Current scope

Text chat, streaming, collapsible reasoning, Markdown/code rendering, attachments, editing/regeneration, custom models, model search, encrypted provider credentials, and Exa/Firecrawl/TinyFish tools are in scope. Accounts, sync, Claude Projects, prompt libraries, voice mode, and provider-specific OAuth are intentionally out of scope.

Useful upstream references:
- https://models.dev/api.json
- https://developer.android.com/develop/ui/compose/layouts/adaptive
- https://developer.android.com/develop/background-work/services/fgs/timeout
- https://ktor.io/docs/client-requests.html
- https://docs.exa.ai/reference/search
- https://docs.firecrawl.dev/api-reference/endpoint/search
- https://docs.tinyfish.ai
