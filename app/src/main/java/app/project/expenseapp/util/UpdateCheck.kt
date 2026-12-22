/*
 * Copyright 2026 Diyan Shah
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.project.expenseapp.util

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import androidx.core.content.edit

/**
 * Checks GitHub Releases for a newer version, at most once a day. Uses the public GitHub API, no
 * key needed. Forks: set [REPO] to your own "owner/repository".
 */
object UpdateCheck {
    const val REPO = "Diyan4444/Expense_app"
    const val RELEASES_URL = "https://github.com/$REPO/releases/latest"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    data class Update(val version: String, val url: String)

    /** A newer release than [current], or null (none, offline, or checked less than a day ago). */
    suspend fun newer(context: Context, current: String, force: Boolean = false): Update? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("update", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val cached = prefs.getString("latest", null)
        val latest = if (!force && cached != null && now - prefs.getLong("checked_at", 0L) < DAY_MS) {
            cached
        } else {
            fetchLatestTag()?.also { prefs.edit {putString("latest", it).putLong("checked_at", now)} } ?: cached
        }
        latest?.takeIf { isNewer(it, current) }?.let { Update(it.trimStart('v', 'V'), RELEASES_URL) }
    }

    private fun fetchLatestTag(): String? = try {
        val conn = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
        conn.connectTimeout = 8_000
        conn.readTimeout = 8_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (conn.responseCode != 200) null
            else JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optString("tag_name").takeIf { it.isNotBlank() }
        } finally {
            conn.disconnect()
        }
    } catch (_: Exception) {
        null
    }

    /** "v0.3.0" vs "0.2.1": compares number by number; anything unreadable counts as not newer. */
    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(v: String): List<Int>? {
            val numbers = v.trim().trimStart('v', 'V').substringBefore('-').split('.').map { it.toIntOrNull() }
            return if (numbers.isEmpty() || numbers.any { it == null }) null else numbers.filterNotNull()
        }
        val a = parts(candidate) ?: return false
        val b = parts(current) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
