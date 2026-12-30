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
        leagueFilter: LeagueKey,
        dayOffset: Int = 0
    ): List<MatchItem> = withContext(Dispatchers.IO) {
        val targetLeagues = if (leagueFilter == LeagueKey.ALL) {
            listOf(
                LeagueKey.EGYPT, LeagueKey.EPL, LeagueKey.LALIGA, LeagueKey.SERIE_A,
                LeagueKey.BUNDESLIGA, LeagueKey.LIGUE1, LeagueKey.UCL, LeagueKey.AFCON
            )
        } else {
            listOf(leagueFilter)
        }

        val results = mutableListOf<MatchItem>()

        for (league in targetLeagues) {
            val leagueMatches = mutableListOf<MatchItem>()

            // 0) LiveScore public feed: free, no key, and the only one of these that carries
            //    the Egyptian Premier League. Used for Egypt + UCL, with the key-based feeds as
            //    an extra source and ESPN as the fallback below.
            if (league != LeagueKey.AFCON) {
                runCatching { leagueMatches.addAll(fetchFromLiveScore(league, dayOffset)) }
            }

            // 1) Optional user-provided API-Football v3 key (best coverage for Egypt PL + AFCON)
            if (dayOffset == 0 && leagueMatches.isEmpty() && settings.apiFootballKey.isNotBlank() && league.apiFootballId > 0) {
                runCatching { leagueMatches.addAll(fetchFromApiFootball(league, settings.apiFootballKey.trim())) }
            }

            // 2) Optional user-provided football-data.org v4 key (official free tier for La Liga & UCL)
            if (dayOffset == 0 && leagueMatches.isEmpty() && settings.footballDataApiKey.isNotBlank() && league.footballDataCode.isNotBlank()) {
                runCatching { leagueMatches.addAll(fetchFromFootballData(league, settings.footballDataApiKey.trim())) }
            }

            // 3) Free keyless public ESPN soccer scoreboard JSON (works out of the box!)
            // ESPN carries its own date parameter and covers the big European leagues well, so it
            // fills in for any day LiveScore has nothing for. It has no Egyptian league (that
            // request answers 400), so Egypt stays on LiveScore and the cup stage.
            if (leagueMatches.isEmpty() && league.espnSlug.isNotBlank()) {
                runCatching { leagueMatches.addAll(fetchFromEspn(league, dayOffset)) }
            }

            results.addAll(leagueMatches)
        }

        if (results.isEmpty()) {
            // Other days are shown as they are; the demo fixtures only stand in for today.
            if (dayOffset != 0) return@withContext emptyList()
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

    // ---------------- LiveScore public feed ----------------

    private val liveScoreCache = mutableMapOf<Int, Pair<Long, List<MatchItem>>>()

    /** The date the LiveScore feed takes for a day offset: 0 is today, -1 yesterday, 1 tomorrow. */
    private fun liveScoreDate(dayOffset: Int): String {
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        return fmt.format(Date(System.currentTimeMillis() + dayOffset * 86_400_000L))
    }

    /** Pulls Egypt Premier League / UEFA Champions League fixtures from LiveScore's public JSON. */
    private fun fetchFromLiveScore(league: LeagueKey, dayOffset: Int = 0): List<MatchItem> {
        val cached = liveScoreCache[dayOffset]
        val now = System.currentTimeMillis()
        val all: List<MatchItem> = if (cached != null && now - cached.first < 60_000L) {
            cached.second
        } else {
            val collected = mutableListOf<MatchItem>()
            for (date in listOf(liveScoreDate(dayOffset))) {
                val url = "https://prod-public-api.livescore.com/v1/api/app/date/soccer/$date/0?locale=en"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) B-Tv-Player/1.4")
                    .build()
                runCatching {
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use
                        val root = JSONObject(resp.body?.string().orEmpty())
                        val stages = root.optJSONArray("Stages") ?: return@use
                        for (i in 0 until stages.length()) {
                            val stage = stages.getJSONObject(i)
                            val country = stage.optString("Cnm")
                            val comp = stage.optString("Snm")
                            // Feed spelling matters here: Spain is "LaLiga" with no space, and the
                            // England check is an exact match so "Premier League 2" and the lower
                            // divisions do not leak into the Premier League list.
                            val key = when {
                                country == "Egypt" && (comp.contains("Premier League", ignoreCase = true) || comp.contains("Cup", ignoreCase = true)) -> LeagueKey.EGYPT
                                country == "England" && comp.equals("Premier League", ignoreCase = true) -> LeagueKey.EPL
                                country == "Spain" && comp.equals("LaLiga", ignoreCase = true) -> LeagueKey.LALIGA
                                country == "Italy" && comp.equals("Serie A", ignoreCase = true) -> LeagueKey.SERIE_A
                                country == "Germany" && comp.equals("Bundesliga", ignoreCase = true) -> LeagueKey.BUNDESLIGA
                                country == "France" && comp.equals("Ligue 1", ignoreCase = true) -> LeagueKey.LIGUE1
                                country == "Europe" && comp.contains("Champions League", ignoreCase = true) -> LeagueKey.UCL
                                else -> null
                            } ?: continue
                            // The Egypt Cup plays inside the same country entry, and its stage name
                            // is just "Cup", so the fixture keeps the league key for filtering but
                            // carries the cup's own name for display.
                            val isCup = country == "Egypt" && comp.contains("Cup", ignoreCase = true)
                            val events = stage.optJSONArray("Events") ?: continue
                            for (j in 0 until events.length()) {
                                parseLiveScoreEvent(events.getJSONObject(j), key, isCup)?.let { collected.add(it) }
                            }
                        }
                    }
                }
            }
            liveScoreCache[dayOffset] = now to collected
            collected
        }
        return all.filter { it.league == league }
    }

    private fun parseLiveScoreEvent(ev: JSONObject, league: LeagueKey, isCup: Boolean = false): MatchItem? {
        val home = ev.optJSONArray("T1")?.optJSONObject(0) ?: return null
        val away = ev.optJSONArray("T2")?.optJSONObject(0) ?: return null
        val homeName = home.optString("Nm").ifBlank { return null }
        val awayName = away.optString("Nm").ifBlank { return null }
        val eps = ev.optString("Eps").uppercase(Locale.US)
        val status = when (eps) {
            "NS" -> MatchStatus.UPCOMING
            "FT", "AET", "AP", "ABD", "AWD", "CANC", "PST" -> MatchStatus.FINISHED
            else -> MatchStatus.LIVE
        }
        val kickoff = parseLiveScoreDate(ev.optString("Esd"))
        val minute = when (eps) {
            "H1" -> "1H"
            "HT" -> "HT"
            "H2" -> "2H"
            "ET" -> "ET"
            "PEN" -> "PEN"
            "NS" -> ""
            "FT", "AET", "AP" -> "FT"
            else -> eps
        }
        return MatchItem(
            id = "ls_" + ev.optString("Eid") + "_" + league.name,
            league = league,
            homeTeam = homeName,
            awayTeam = awayName,
            // The LiveScore feed carries each club's crest path; without it the card could only
            // show a single letter, which is what he saw on the box.
            homeBadge = liveScoreCrest(home.optString("Img")),
            awayBadge = liveScoreCrest(away.optString("Img")),
            homeScore = ev.optString("Tr1").toIntOrNull(),
            awayScore = ev.optString("Tr2").toIntOrNull(),
            kickoffEpochMs = kickoff,
            displayTime = if (kickoff > 0) timeOutFmt.format(Date(kickoff)) else "",
            status = status,
            minuteLabel = minute,
            lastEvent = if (status == MatchStatus.LIVE) "LIVE" else "",
            isCup = isCup
        )
    }

    /** Turns the feed's crest path ("enet/101915.png") into a real logo URL. */
    private fun liveScoreCrest(path: String): String {
        val clean = path.trim()
        if (clean.isBlank()) return ""
        if (clean.startsWith("http")) return clean
        return "https://lsm-static-prod.livescore.com/medium/" + clean.trimStart('/')
    }

    private fun parseLiveScoreDate(raw: String): Long {
        if (raw.length < 14) return 0L
        return runCatching {
            val fmt = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            fmt.parse(raw)?.time ?: 0L
        }.getOrDefault(0L)
    }

    private fun fetchFromEspn(league: LeagueKey, dayOffset: Int = 0): List<MatchItem> {
        val date = SimpleDateFormat("yyyyMMdd", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(System.currentTimeMillis() + dayOffset * 86_400_000L))
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/${league.espnSlug}/scoreboard?dates=$date"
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
