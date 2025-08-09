package eu.kanade.tachiyomi.extension.en.rawg

import eu.kanade.tachiyomi.source.model.*
import eu.kanade.tachiyomi.source.online.HttpSource
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

class Rawg : HttpSource() {

    override val name = "RAWG Games"
    override val baseUrl = "https://api.rawg.io/api"
    override val lang = "en"
    override val supportsLatest = true

    private val RAWG_API_KEY = "63d82503d5724530856d0a9a9b00a95a"

    override val client: OkHttpClient = OkHttpClient()

    override fun popularMangaRequest(page: Int): Request {
        val url = "$baseUrl/games?key=$RAWG_API_KEY&page=$page&page_size=20&ordering=-rating"
        return Request.Builder().url(url).get().build()
    }

    override fun popularMangaParse(response: Response): MangasPage {
        return parseGamesListResponse(response)
    }

    override fun searchMangaRequest(page: Int, query: String, filters: FilterList): Request {
        val q = URLEncoder.encode(query, "utf-8")
        val url = "$baseUrl/games?key=$RAWG_API_KEY&search=$q&page=$page&page_size=20"
        return Request.Builder().url(url).get().build()
    }

    override fun searchMangaParse(response: Response): MangasPage {
        return parseGamesListResponse(response)
    }

    private fun parseGamesListResponse(response: Response): MangasPage {
        val body = response.body?.string().orEmpty()
        if (body.isEmpty()) return MangasPage(emptyList(), false)

        val json = JSONObject(body)
        val results = json.optJSONArray("results") ?: JSONArray()

        val list = mutableListOf<SManga>()
        for (i in 0 until results.length()) {
            val obj = results.optJSONObject(i) ?: continue
            val id = obj.optInt("id", -1)
            val title = obj.optString("name", "Unknown")
            val thumb = obj.optString("background_image", "")

            val manga = SManga.create().apply {
                this.title = title
                this.thumbnail_url = if (thumb.isBlank()) null else thumb
                this.url = "/game/$id"
                this.initialized = true
            }
            list.add(manga)
        }

        val hasNext = !json.optString("next", "").isNullOrBlank()
        return MangasPage(list, hasNext)
    }

    override fun mangaDetailsRequest(manga: SManga): Request {
        val id = manga.url.removePrefix("/game/").substringBefore('/')
        val url = "$baseUrl/games/$id?key=$RAWG_API_KEY"
        return Request.Builder().url(url).get().build()
    }

    override fun mangaDetailsParse(response: Response): SManga {
        val body = response.body?.string().orEmpty()
        val json = JSONObject(if (body.isBlank()) "{}" else body)

        val manga = SManga.create()
        manga.title = json.optString("name", manga.title)
        manga.thumbnail_url = json.optString("background_image", null)
        manga.description = buildString {
            append(json.optString("description_raw", json.optString("description", "")))
            val released = json.optString("released", "")
            if (released.isNotBlank()) append("\n\nReleased: $released")
            val rating = json.optDouble("rating", -1.0)
            if (rating >= 0) append("\nRating: $rating / 5")
        }

        val devs = json.optJSONArray("developers")
        manga.author = if (devs != null && devs.length() > 0) devs.optJSONObject(0)?.optString("name", "") ?: "" else ""
        val pubs = json.optJSONArray("publishers")
        manga.artist = if (pubs != null && pubs.length() > 0) pubs.optJSONObject(0)?.optString("name", "") ?: "" else ""

        manga.status = SManga.COMPLETED
        manga.initialized = true
        return manga
    }

    override fun chapterListRequest(manga: SManga): Request {
        return mangaDetailsRequest(manga)
    }

    override fun chapterListParse(response: Response): List<SChapter> {
        val body = response.body?.string().orEmpty()
        val json = JSONObject(if (body.isBlank()) "{}" else body)
        val id = json.optInt("id", -1)

        val chapter = SChapter.create().apply {
            name = "Screenshots"
            url = "/game/$id/screenshots"
            chapter_number = 1F
            scanlator = ""
        }
        return listOf(chapter)
    }

    override fun pageListRequest(chapter: SChapter): Request {
        val parts = chapter.url.split("/")
        val id = parts.getOrNull(2) ?: ""
        val url = "$baseUrl/games/$id?key=$RAWG_API_KEY"
        return Request.Builder().url(url).get().build()
    }

    override fun pageListParse(response: Response): List<Page> {
        val pages = mutableListOf<Page>()
        val body = response.body?.string().orEmpty()
        if (body.isEmpty()) return pages

        val json = JSONObject(body)
        val shots = json.optJSONArray("short_screenshots") ?: JSONArray()
        for (i in 0 until shots.length()) {
            val img = shots.optJSONObject(i)?.optString("image", "") ?: continue
            pages.add(Page(i, "", img))
        }
        return pages
    }

    override fun imageUrlParse(response: Response): String {
        return response.request.url.toString()
    }

    // Unused
    override fun popularMangaSelector(): String = throw UnsupportedOperationException("Not used")
    override fun popularMangaFromElement(element: org.jsoup.nodes.Element): SManga = throw UnsupportedOperationException("Not used")
    override fun latestUpdatesRequest(page: Int): Request = popularMangaRequest(page)
    override fun latestUpdatesParse(response: Response) = popularMangaParse(response)
    override fun latestUpdatesSelector(): String = throw UnsupportedOperationException("Not used")
    override fun latestUpdatesFromElement(element: org.jsoup.nodes.Element): SManga = throw UnsupportedOperationException("Not used")
    override fun searchMangaSelector(): String = throw UnsupportedOperationException("Not used")
    override fun searchMangaFromElement(element: org.jsoup.nodes.Element): SManga = throw UnsupportedOperationException("Not used")
    override fun mangaDetailsSelector(): String = throw UnsupportedOperationException("Not used")
}
