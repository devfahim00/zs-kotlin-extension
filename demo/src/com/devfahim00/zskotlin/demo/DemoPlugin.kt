package com.devfahim00.zskotlin.demo

import com.devfahim00.zerostream.api.ZsKotlinPlugin
import org.json.JSONArray
import org.json.JSONObject

/**
 * ZeroStream demo extension — a complete, dependency-free example of the
 * Kotlin `.zs` plugin API. It serves a small static catalog of public HLS
 * test streams (no scraping involved), so every part of the protocol is
 * visible without any network flakiness:
 *
 *  - [home]: two sections — demo movies and one demo series
 *  - [search]: case-insensitive filtering of the same catalog
 *  - [details]: a movie page, and a TV page with one season / 3 episodes
 *  - [sources]: HLS streams; one movie carries two sources (the player
 *    shows a chooser) and one entry demonstrates per-source HTTP headers
 *
 * Replace the static data with Jsoup scraping (see the repository README)
 * to turn this skeleton into a real provider.
 */
class DemoPlugin : ZsKotlinPlugin {

    override val manifestJson: String = JSONObject()
        .put("id", ID)
        .put("name", NAME)
        .put("version", VERSION)
        .put("abiVersion", 1)
        .put("author", "devfahim00")
        .put("language", "en")
        .put("description", "Demo extension with sample content")
        .put("adult", false)
        .put("engine", "kotlin")
        .put("entryClass", ENTRY_CLASS)
        .put(
            "capabilities",
            JSONObject()
                .put("home", true)
                .put("search", true)
                .put("details", true)
                .put("sources", true)
                .put("tv", true)
        )
        .toString()

    // ---------------------------------------------------------------- helpers

    /** org.json on Android has no putAll(Collection); tiny helper. */
    private fun JSONArray.putAll(items: List<Any>): JSONArray {
        items.forEach { put(it) }
        return this
    }

    private class Movie(
        val id: String,
        val name: String,
        val year: Int,
        val overview: String,
        val sources: List<Source>,
    ) {
        val json: JSONObject
            get() = JSONObject()
                .put("id", id)
                .put("name", name)
                .put("type", "movie")
                .put("year", year)
    }

    private class Source(val label: String, val url: String, val quality: String, val headers: JSONObject? = null)

    private class Episode(val id: String, val number: Int, val title: String, val source: Source)

    // ------------------------------------------------------------ static catalog

    private val bunny = Source("HLS adaptive", "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8", "1080p")
    private val tos = Source(
        "HLS adaptive", "https://test-streams.mux.dev/tos_ismc/main.m3u8", "720p",
        // Per-source headers example — sent with every video/segment request.
        JSONObject().put("User-Agent", "ZeroStream demo").put("Accept", "*/*")
    )
    private val pts = Source("HLS adaptive", "https://test-streams.mux.dev/pts_shift/master.m3u8", "720p")

    private val movies = listOf(
        Movie(
            "demo-big-buck-bunny", "Big Buck Bunny", 2008,
            "A big rabbit takes revenge on three rodents. Blender Foundation open movie.",
            listOf(bunny, Source("HLS backup", bunny.url, "480p"))
        ),
        Movie(
            "demo-tears-of-steel", "Tears of Steel", 2012,
            "Sci-fi short film about a group of warriors in a future Amsterdam. Blender Foundation open movie.",
            listOf(tos)
        ),
        Movie(
            "demo-pts-shift", "PTS Shift Stream", 2024,
            "A public HLS test stream with a presentation timestamp shift - useful for player testing.",
            listOf(pts)
        ),
    )

    private val episodes = listOf(
        Episode("demo-series-s1e1", 1, "Big Buck Bunny", bunny),
        Episode("demo-series-s1e2", 2, "Tears of Steel", tos),
        Episode("demo-series-s1e3", 3, "PTS Shift", pts),
    )

    private val series = JSONObject()
        .put("id", "demo-series")
        .put("name", "ZeroStream Sample Series")
        .put("type", "tv")

    // -------------------------------------------------------------- endpoints

    override fun home(page: Int): String {
        if (page > 1) {
            return JSONObject()
                .put("sections", JSONArray())
                .put("hasMore", false)
                .toString()
        }
        val sections = JSONArray()
            .put(
                JSONObject()
                    .put("title", "Demo Movies")
                    .put("items", JSONArray().putAll(movies.map { it.json }))
            )
            .put(
                JSONObject()
                    .put("title", "Demo Series")
                    .put("items", JSONArray().put(series))
            )
        return JSONObject().put("sections", sections).put("hasMore", false).toString()
    }

    override fun search(query: String, page: Int): String {
        val q = query.trim().lowercase()
        val matches = if (q.isEmpty()) {
            emptyList()
        } else {
            movies.filter { it.name.lowercase().contains(q) } +
                listOf(series).filter { it.getString("name").lowercase().contains(q) }
        }
        return JSONObject()
            .put("items", JSONArray().putAll(matches.map { it as Any }))
            .put("hasMore", false)
            .toString()
    }

    override fun details(mediaId: String): String {
        movies.firstOrNull { it.id == mediaId }?.let { m ->
            return JSONObject()
                .put("id", m.id)
                .put("name", m.name)
                .put("overview", m.overview)
                .put("type", "movie")
                .put("year", m.year)
                .put("genres", JSONArray().put("Demo").put("Animation"))
                .put("seasons", JSONArray())
                .toString()
        }

        if (mediaId == "demo-series") {
            val eps = JSONArray()
            episodes.forEach { e ->
                eps.put(
                    JSONObject()
                        .put("id", e.id)
                        .put("number", e.number)
                        .put("title", e.title)
                        .put("duration", "10m")
                )
            }
            return JSONObject()
                .put("id", "demo-series")
                .put("name", "ZeroStream Sample Series")
                .put("overview", "A demo series whose episodes are public HLS test streams.")
                .put("type", "tv")
                .put("genres", JSONArray().put("Demo"))
                .put(
                    "seasons",
                    JSONArray().put(
                        JSONObject()
                            .put("number", 1)
                            .put("title", "Season 1")
                            .put("episodes", eps)
                    )
                )
                .toString()
        }

        throw IllegalStateException("Unknown media id: $mediaId")
    }

    override fun sources(mediaId: String): String {
        val list = movies.firstOrNull { it.id == mediaId }?.sources
            ?: episodes.firstOrNull { it.id == mediaId }?.let { listOf(it.source) }
            ?: throw IllegalStateException("Unknown media id: $mediaId")

        val out = JSONArray()
        list.forEachIndexed { index, s ->
            val src = JSONObject()
                .put("id", "$mediaId-src-$index")
                .put("name", "${NAME} - ${s.label}")
                .put("url", s.url)
                .put("type", "hls")
                .put("quality", s.quality)
            s.headers?.let { src.put("headers", it) }
            out.put(src)
        }
        return JSONObject().put("sources", out).toString()
    }

    companion object {
        const val ID = "demo"
        const val NAME = "ZeroStream Demo"
        const val VERSION = "1.0.0"
        const val ENTRY_CLASS = "com.devfahim00.zskotlin.demo.DemoPlugin"
    }
}
