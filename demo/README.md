# Demo extension

A complete, buildable example of a **Kotlin-based `.zs` extension** for
[ZeroStream](https://github.com/devfahim00/ZeroStream). It serves a small
static catalog of public HLS test streams — no scraping — so you can see the
whole protocol in ~200 lines and use it as the skeleton for a real provider.

```
demo/
├── manifest.json        package manifest (id, version, engine, entryClass, …)
├── icon.png             package icon
├── api/ZsKotlinPlugin.kt   the plugin interface (copy shipped by the app)
├── src/…/DemoPlugin.kt     the plugin implementation
├── keep.pro             R8 keep rules (entry class + API interface)
└── build.sh             compiles, dexes and packages everything
```

## Build

Requirements: a JDK, [Kotlin 1.9.x](https://github.com/JetBrains/kotlin/releases)
(`kotlinc` on `PATH` or via `KOTLINC=…`) and `python3`. The Android platform
jar and R8 are downloaded automatically on first run.

```bash
./build.sh
```

produces `demo-1.0.0.zs` (manifest + icon + a self-contained `classes.dex`).

## Install

ZeroStream → **Extensions → Install official extension → “+” → Install from
file** → pick the `.zs`.

## What to look at

* `manifestJson` must echo the package manifest (the app cross-checks
  `id` / `abiVersion`).
* `home(1)` returns the two catalog sections; `hasMore: false` stops
  pagination.
* `details("demo-series")` returns `"type": "tv"` with one season and three
  episodes — the app shows season chips and an episode list. The movie pages
  use `"type": "movie"` with an empty `seasons` array.
* `sources(...)` returns HLS streams; one movie carries two sources (the
  player shows a chooser) and one stream demonstrates per-source `headers`.
* Every method may `throw` to surface a clean error message in the app.

The full documentation — JSON schemas, scraping tips, repository hosting —
lives in the [repository README](../README.md).
