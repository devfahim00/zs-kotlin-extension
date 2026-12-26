package com.devfahim00.zerostream.api

/**
 * Public API for **Kotlin-based `.zs` extensions** (package manifest
 * `"engine": "kotlin"`).
 *
 * A Kotlin extension is a ZIP package with a `manifest.json`, an optional
 * `icon.png` and a `classes.dex` containing the compiled plugin. ZeroStream
 * loads the dex with an in-memory `DexClassLoader` and instantiates the class
 * named by the manifest's `entryClass` field, which must implement this
 * interface. The extension author writes plain Kotlin — scraping, parsing
 * and stream resolution all happen in this class.
 *
 * Contract (all methods may be called from any thread, never concurrently):
 *  - [manifestJson] returns the extension manifest as JSON, same schema as
 *    the package `manifest.json` (id, name, version, capabilities, …).
 *  - [home] / [search] / [details] / [sources] return the response documents
 *    as JSON and may throw to signal a user-presentable error; returning
 *    `{"error":"…"}` also maps to an error.
 *  - [unload] is called when the extension is uninstalled or replaced.
 *
 * The plugin may bundle its own dependencies (Jsoup etc.) inside the dex; the
 * ZeroStream classes it references (this interface) are resolved from the app.
 */
interface ZsKotlinPlugin {

    /** JSON manifest document, e.g. `{"id":"demo","name":"Demo",…}`. */
    val manifestJson: String

    /** Home catalog page; `page` starts at 1. JSON `HomeResponse`. */
    fun home(page: Int): String

    /** Search query page; only called when the manifest enables `search`. */
    fun search(query: String, page: Int): String

    /** Media details. JSON `DetailsResponse`. */
    fun details(mediaId: String): String

    /** Playable streams for a media item or episode. JSON `SourcesResponse`. */
    fun sources(mediaId: String): String

    /** Optional teardown hook (no network calls expected here). */
    fun unload() {}
}
