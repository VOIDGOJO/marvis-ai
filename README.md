# MARVIS - Fabric 1.21.11 (client-side AI assistant)

## Build with GitHub (no local setup)
1. Create a repo and upload ALL files (keep `.github/workflows/build.yml`).
2. Actions tab -> "Build MARVIS" -> download artifact `marvis-jar` -> use `marvis-*.jar` (not `-sources`).
3. Put it in `.minecraft/mods/` with Fabric API 1.21.11.

If the build fails: update `loader_version`, `fabric_api_version` in `gradle.properties`, the Loom version in
`build.gradle` and `gradle-version` in the workflow from https://fabricmc.net/develop, then paste the error log to Claude.

## Keys (all rebindable: Controls > MARVIS)
J HUD | V push-to-talk (hold) | K voice conversation | M silent | U settings | H status | B text chat
I inventory analysis | G scan | Y / N answer MARVIS prompts (e.g. "Use healing item?")

## Setup
Press U -> API: paste an API key. Defaults use OpenAI-compatible endpoints (works with OpenAI, Groq, OpenRouter...).
Choose provider "ANTHROPIC" for Claude keys. Voice input uses the same key via /audio/transcriptions (Whisper-style);
set a separate speech key/URL in Voice/API if your chat provider has no speech endpoint (e.g. Groq or OpenAI).
Voice output uses your OS voice (Windows SAPI via PowerShell, macOS `say`, Linux `espeak`).

## ESP
Boxes for players, mobs and scanned resources (ores, ancient debris, portals, spawners...).
Single-player: through walls (toggle). Servers: OFF by default; if enabled it needs line of sight, and the scanner only records
exposed blocks. Many servers ban ESP - you are responsible for server rules.

## Honest limits
- Not compiled/tested by the author in a live game; first Actions run may need small fixes.
- No server companion mod / custom networking (nothing is sent to servers).
- No hands-free "voice activation" mode (push-to-talk + toggle only).
- HUD is procedural (no anime portrait image); radar shows entities, not terrain.
- ESP uses a projection that assumes first person and normal FOV; sprint/speed FOV effects may shift boxes slightly.
- Attacker names in combat panel are estimates (nearest threat when your health drops).
