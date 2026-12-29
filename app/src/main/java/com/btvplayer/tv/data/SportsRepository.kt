package com.btvplayer.tv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class SportsRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val timeOutFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private val isoFmtSec = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    suspend fun fetchMatches(
        settings: AppSettings,
        leagueFilter: LeagueKey
    ): List<MatchItem> = withContext(Dispatchers.IO) {
        val targetLeagues = if (leagueFilter == LeagueKey.ALL) {
            listOf(LeagueKey.EGYPT, LeagueKey.LALIGA, LeagueKey.UCL, LeagueKey.AFCON)
        } else {
            listOf(leagueFilter)
        }

        val results = mutableListOf<MatchItem>()

        for (league in targetLeagues) {
            val leagueMatches = mutableListOf<MatchItem>()

            // 1) Optional user-provided API-Football v3 key (best coverage for Egypt PL + AFCON)
            if (settings.apiFootballKey.isNotBlank() && league.apiFootballId > 0) {
                runCatching { leagueMatches.addAll(fetchFromApiFootball(league, settings.apiFootballKey.trim())) }
            }

            // 2) Optional user-provided football-data.org v4 key (official free tier for La Liga & UCL)
            if (leagueMatches.isEmpty() && settings.footballDataApiKey.isNotBlank() && league.footballDataCode.isNotBlank()) {
                runCatching { leagueMatches.addAll(fetchFromFootballData(league, settings.footballDataApiKey.trim())) }
            }

            // 3) Free keyless public ESPN soccer scoreboard JSON (works out of the box!)
            if (leagueMatches.isEmpty() && league.espnSlug.isNotBlank()) {
                runCatching { leagueMatches.addAll(fetchFromEspn(league)) }
            }

            results.addAll(leagueMatches)
        }

        if (results.isEmpty()) {
            return@withContext sampleFixturesFor(leagueFilter)
        }

        results.sortedWith(
            compareBy<MatchItem> {
                when (it.status) {
                    MatchStatus.LIVE -> 0
                    MatchStatus.UPCOMING -> 1
                    MatchStatus.FINISHED -> 2
                }
            }.thenBy { it.kickoffEpochMs }
        )
    }

    private fun fetchFromEspn(league: LeagueKey): List<MatchItem> {
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/${league.espnSlug}/scoreboard"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "B-Tv-Player/1.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val root = JSONObject(resp.body?.string().orEmpty())
            val events = root.optJSONArray("events") ?: return emptyList()
            val list = mutableListOf<MatchItem>()

            for (i in 0 until events.length()) {
                val ev = events.getJSONObject(i)
                val comp = ev.optJSONArray("competitions")?.optJSONObject(0) ?: continue
                val competitors = comp.optJSONArray("competitors") ?: continue
                if (competitors.length() < 2) continue

                var home = competitors.getJSONObject(0)
                var away = competitors.getJSONObject(1)
                if (home.optString("homeAway") == "away") {
                    val tmp = home; home = away; away = tmp
                }

                val homeTeamObj = home.optJSONObject("team")
                val awayTeamObj = away.optJSONObject("team")
                val statusObj = ev.optJSONObject("status")
                val statusType = statusObj?.optJSONObject("type")
                val state = statusType?.optString("state", "pre").orEmpty()
                val matchStatus = when (state) {
                    "in" -> MatchStatus.LIVE
                    "post" -> MatchStatus.FINISHED
                    else -> MatchStatus.UPCOMING
                }

                val epoch = parseIsoMillis(ev.optString("date"))
                val homeScore = home.optString("score").toIntOrNull()
                val awayScore = away.optString("score").toIntOrNull()

                list.add(
                    MatchItem(
                        id = "espn_${ev.optString("id")}",
                        league = league,
                        homeTeam = homeTeamObj?.optString("shortDisplayName").orEmpty().ifBlank { homeTeamObj?.optString("displayName").orEmpty() },
                        awayTeam = awayTeamObj?.optString("shortDisplayName").orEmpty().ifBlank { awayTeamObj?.optString("displayName").orEmpty() },
                        homeBadge = homeTeamObj?.optString("logo").orEmpty(),
                        awayBadge = awayTeamObj?.optString("logo").orEmpty(),
                        homeScore = if (matchStatus == MatchStatus.UPCOMING) null else homeScore,
                        awayScore = if (matchStatus == MatchStatus.UPCOMING) null else awayScore,
                        kickoffEpochMs = epoch,
                        displayTime = if (epoch > 0) timeOutFmt.format(Date(epoch)) else "",
                        status = matchStatus,
                        minuteLabel = statusObj?.optString("displayClock").orEmpty(),
                        venue = comp.optJSONObject("venue")?.optString("fullName").orEmpty(),
                        lastEvent = statusType?.optString("shortDetail").orEmpty()
                    )
                )
            }
            return list
        }
    }

    private fun fetchFromFootballData(league: LeagueKey, apiKey: String): List<MatchItem> {
        val url = "https://api.football-data.org/v4/competitions/${league.footballDataCode}/matches?status=IN_PLAY,PAUSED,SCHEDULED,TIMED"
        val req = Request.Builder()
            .url(url)
            .header("X-Auth-Token", apiKey)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val root = JSONObject(resp.body?.string().orEmpty())
            val arr = root.optJSONArray("matches") ?: return emptyList()
            val list = mutableListOf<MatchItem>()
            for (i in 0 until minOf(arr.length(), 16)) {
                val m = arr.getJSONObject(i)
                val st = m.optString("status")
                val matchStatus = when (st) {
                    "IN_PLAY", "PAUSED" -> MatchStatus.LIVE
                    "FINISHED" -> MatchStatus.FINISHED
                    else -> MatchStatus.UPCOMING
                }
                val epoch = parseIsoMillis(m.optString("utcDate"))
                val ft = m.optJSONObject("score")?.optJSONObject("fullTime")
                list.add(
                    MatchItem(
                        id = "fd_${m.optString("id")}",
                        league = league,
                        homeTeam = m.optJSONObject("homeTeam")?.optString("shortName").orEmpty(),
                        awayTeam = m.optJSONObject("awayTeam")?.optString("shortName").orEmpty(),
                        homeBadge = m.optJSONObject("homeTeam")?.optString("crest").orEmpty(),
                        awayBadge = m.optJSONObject("awayTeam")?.optString("crest").orEmpty(),
                        homeScore = if (ft != null && !ft.isNull("home")) ft.optInt("home") else null,
                        awayScore = if (ft != null && !ft.isNull("away")) ft.optInt("away") else null,
                        kickoffEpochMs = epoch,
                        displayTime = if (epoch > 0) timeOutFmt.format(Date(epoch)) else "",
                        status = matchStatus,
                        minuteLabel = if (matchStatus == MatchStatus.LIVE) "LIVE" else ""
                    )
                )
            }
            return list
        }
    }

    private fun fetchFromApiFootball(league: LeagueKey, apiKey: String): List<MatchItem> {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val url = "https://v3.football.api-sports.io/fixtures?league=${league.apiFootballId}&date=$today"
        val req = Request.Builder()
            .url(url)
            .header("x-apisports-key", apiKey)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val root = JSONObject(resp.body?.string().orEmpty())
            val arr = root.optJSONArray("response") ?: return emptyList()
            val list = mutableListOf<MatchItem>()
            for (i in 0 until arr.length()) {
                val r = arr.getJSONObject(i)
                val fix = r.getJSONObject("fixture")
                val statusObj = fix.getJSONObject("status")
                val shortCode = statusObj.optString("short")
                val matchStatus = when (shortCode) {
                    "1H", "HT", "2H", "ET", "P" -> MatchStatus.LIVE
                    "FT", "AET", "PEN" -> MatchStatus.FINISHED
                    else -> MatchStatus.UPCOMING
                }
                val teams = r.getJSONObject("teams")
                val goals = r.getJSONObject("goals")
                val epoch = fix.optLong("timestamp", 0L) * 1000L
                val elapsed = statusObj.optInt("elapsed", 0)
                list.add(
                    MatchItem(
                        id = "af_${fix.optString("id")}",
                        league = league,
                        homeTeam = teams.getJSONObject("home").optString("name"),
                        awayTeam = teams.getJSONObject("away").optString("name"),
                        homeBadge = teams.getJSONObject("home").optString("logo"),
                        awayBadge = teams.getJSONObject("away").optString("logo"),
                        homeScore = if (!goals.isNull("home")) goals.optInt("home") else null,
                        awayScore = if (!goals.isNull("away")) goals.optInt("away") else null,
                        kickoffEpochMs = epoch,
                        displayTime = if (epoch > 0) timeOutFmt.format(Date(epoch)) else "",
                        status = matchStatus,
                        minuteLabel = if (elapsed > 0) "$elapsed'" else shortCode,
                        venue = fix.optJSONObject("venue")?.optString("name").orEmpty()
                    )
                )
            }
            return list
        }
    }

    private fun parseIsoMillis(raw: String): Long {
        if (raw.isBlank()) return 0L
        return runCatching { isoFmtSec.parse(raw)?.time ?: 0L }
            .recoverCatching { isoFmt.parse(raw)?.time ?: 0L }
            .getOrDefault(0L)
    }

    private fun sampleFixturesFor(filter: LeagueKey): List<MatchItem> {
        val now = System.currentTimeMillis()
        val all = listOf(
            MatchItem("demo_eg1", LeagueKey.EGYPT, "الأهلي", "الزمالك", homeScore = 2, awayScore = 1, kickoffEpochMs = now - 60 * 60_000, status = MatchStatus.LIVE, minuteLabel = "67'", venue = "ستاد القاهرة"),
            MatchItem("demo_eg2", LeagueKey.EGYPT, "بيراميدز", "المصري", kickoffEpochMs = now + 2 * 60 * 60_000, displayTime = timeOutFmt.format(Date(now + 2 * 60 * 60_000)), status = MatchStatus.UPCOMING),
            MatchItem("demo_es1", LeagueKey.LALIGA, "Real Madrid", "Barcelona", kickoffEpochMs = now + 4 * 60 * 60_000, displayTime = timeOutFmt.format(Date(now + 4 * 60 * 60_000)), status = MatchStatus.UPCOMING),
            MatchItem("demo_ucl1", LeagueKey.UCL, "Liverpool", "Bayern", homeScore = 1, awayScore = 0, kickoffEpochMs = now - 35 * 60_000, status = MatchStatus.LIVE, minuteLabel = "35'"),
            MatchItem("demo_af1", LeagueKey.AFCON, "مصر", "المغرب", kickoffEpochMs = now + 6 * 60 * 60_000, displayTime = timeOutFmt.format(Date(now + 6 * 60 * 60_000)), status = MatchStatus.UPCOMING)
        )
        return if (filter == LeagueKey.ALL) all else all.filter { it.league == filter }
    }
}
