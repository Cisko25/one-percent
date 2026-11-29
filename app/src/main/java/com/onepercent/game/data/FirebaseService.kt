package com.onepercent.game.data

import com.onepercent.game.BuildConfig
import com.onepercent.game.auth.GoogleUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class CloudUserStats(
    val bestTimeSec: Float = 0f,
    val runsPlayed: Int = 0,
    val totalHazardsCleared: Int = 0
)

data class LeaderboardEntry(
    val userId: String,
    val name: String,
    val bestTimeSec: Float,
    val bestHazardsCleared: Int,
    val photoUrl: String? = null
)

class FirebaseService {

    private val baseUrl: String = BuildConfig.FIREBASE_DB_URL.trimEnd('/')

    suspend fun syncOnSignIn(user: GoogleUser, localBestSec: Float): CloudUserStats =
        withContext(Dispatchers.IO) {
            runCatching {
                val existing = getJson("$baseUrl/users/${user.id}.json")
                val cloudBest = existing?.optDouble("bestTimeSec", 0.0)?.toFloat() ?: 0f
                val runsPlayed = existing?.optInt("runsPlayed", 0) ?: 0
                val totalHazards = existing?.optInt("totalHazardsCleared", 0) ?: 0
                val bestHazards = existing?.optInt("bestHazardsCleared", 0) ?: 0

                val mergedBest = maxOf(localBestSec, cloudBest)

                val userPayload = JSONObject().apply {
                    put("name", user.name)
                    put("bestTimeSec", mergedBest.toDouble())
                    put("runsPlayed", runsPlayed)
                    put("totalHazardsCleared", totalHazards)
                    if (!user.photoUrl.isNullOrBlank()) {
                        put("photoUrl", user.photoUrl)
                    }
                }
                patchJson("$baseUrl/users/${user.id}.json", userPayload)

                if (mergedBest > 0f) {
                    val lbPayload = JSONObject().apply {
                        put("name", user.name)
                        put("bestTimeSec", mergedBest.toDouble())
                        put("bestHazardsCleared", bestHazards)
                        if (!user.photoUrl.isNullOrBlank()) {
                            put("photoUrl", user.photoUrl)
                        }
                    }
                    patchJson("$baseUrl/leaderboard/${user.id}.json", lbPayload)
                }

                CloudUserStats(
                    bestTimeSec = mergedBest,
                    runsPlayed = runsPlayed,
                    totalHazardsCleared = totalHazards
                )
            }.getOrDefault(CloudUserStats(bestTimeSec = localBestSec))
        }

    suspend fun recordRun(
        user: GoogleUser,
        elapsedSec: Float,
        hazardsCleared: Int,
        bestTimeSec: Float
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val existing = getJson("$baseUrl/users/${user.id}.json")
            val prevCloudBest = existing?.optDouble("bestTimeSec", 0.0)?.toFloat() ?: 0f
            val prevRuns = existing?.optInt("runsPlayed", 0) ?: 0
            val prevTotalHazards = existing?.optInt("totalHazardsCleared", 0) ?: 0
            val prevBestHazards = existing?.optInt("bestHazardsCleared", 0) ?: 0

            val newBest = maxOf(prevCloudBest, bestTimeSec, elapsedSec)
            val newBestHazards = if (elapsedSec >= prevCloudBest) hazardsCleared else prevBestHazards

            val userPayload = JSONObject().apply {
                put("name", user.name)
                put("bestTimeSec", newBest.toDouble())
                put("runsPlayed", prevRuns + 1)
                put("totalHazardsCleared", prevTotalHazards + hazardsCleared)
                put("bestHazardsCleared", newBestHazards)
                if (!user.photoUrl.isNullOrBlank()) {
                    put("photoUrl", user.photoUrl)
                }
            }
            patchJson("$baseUrl/users/${user.id}.json", userPayload)

            val lbPayload = JSONObject().apply {
                put("name", user.name)
                put("bestTimeSec", newBest.toDouble())
                put("bestHazardsCleared", newBestHazards)
                if (!user.photoUrl.isNullOrBlank()) {
                    put("photoUrl", user.photoUrl)
                }
            }
            patchJson("$baseUrl/leaderboard/${user.id}.json", lbPayload)
        }
    }

    suspend fun fetchLeaderboard(limit: Int = 10): List<LeaderboardEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = getJson("$baseUrl/leaderboard.json") ?: return@runCatching emptyList()
                val entries = mutableListOf<LeaderboardEntry>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val uid = keys.next()
                    val obj = root.optJSONObject(uid) ?: continue
                    val score = obj.optDouble("bestTimeSec", 0.0).toFloat()
                    if (score <= 0f) continue
                    entries.add(
                        LeaderboardEntry(
                            userId = uid,
                            name = obj.optString("name", "Player"),
                            bestTimeSec = score,
                            bestHazardsCleared = obj.optInt("bestHazardsCleared", 0),
                            photoUrl = obj.optString("photoUrl").ifBlank { null }
                        )
                    )
                }
                entries.sortedByDescending { it.bestTimeSec }.take(limit)
            }.getOrDefault(emptyList())
        }

    private fun getJson(urlStr: String): JSONObject? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }.trim()
            if (body.isEmpty() || body == "null") null else JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun patchJson(urlStr: String, payload: JSONObject) {
        // Firebase RTDB supports ?x-http-method-override=PATCH via POST for universal HttpURLConnection compatibility
        val target = "$urlStr?x-http-method-override=PATCH"
        val conn = (URL(target).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("X-HTTP-Method-Override", "PATCH")
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
            conn.responseCode // trigger request
        } finally {
            conn.disconnect()
        }
    }
}
