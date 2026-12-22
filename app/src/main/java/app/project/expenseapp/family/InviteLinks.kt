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

package app.project.expenseapp.family

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.core.content.edit

/**
 * Invite links: https://<firebase-project>.web.app/join/CODE
 *
 * The page lives on Firebase Hosting (free plan, files in /hosting). When the app is installed,
 * Android opens the link straight in the app; otherwise the page offers "Open in app" (which
 * uses familyexpenses://join/CODE) and the APK download.
 *
 * A code from a link is kept until the person is signed in and can join, so signing up first
 * doesn't lose it.
 */
object InviteLinks {
    const val SCHEME = "familyexpenses"
    private const val PREFS = "invite" // not "family": that file is cleared on leaving
    private const val KEY_PENDING = "pending_invite"

    /** Hosting address of this build's Firebase project, e.g. "my-project.web.app". */
    fun host(): String? = runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull()
        ?.takeIf { it.isNotBlank() }?.let { "$it.web.app" }

    fun link(code: String): String = host()?.let { "https://$it/join/$code" } ?: "$SCHEME://join/$code"

    fun shareText(familyName: String, code: String): String =
        "Join \"$familyName\" on Family Expenses: ${link(code)}\n\n" +
            "Or open the app > Settings > Family > Join with a code, and enter $code"

    /** Opens WhatsApp with the invite ready to send; falls back to the share sheet. */
    fun shareToWhatsApp(context: Context, familyName: String, code: String) {
        val send = sendIntent(shareText(familyName, code))
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                context.startActivity(Intent(send).setPackage(pkg))
                return
            } catch (_: ActivityNotFoundException) {
                // Not installed: try the next one.
            }
        }
        share(context, familyName, code)
    }

    fun share(context: Context, familyName: String, code: String) {
        context.startActivity(Intent.createChooser(sendIntent(shareText(familyName, code)), "Share invite"))
    }

    private fun sendIntent(text: String) = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }

    /** The code in an invite link, or null if [uri] isn't one. */
    fun codeFrom(uri: Uri?): String? {
        if (uri == null) return null
        return codeFrom(uri.scheme, uri.host, uri.path)
    }

    /** Plain-string version of [codeFrom], so it can be unit tested. */
    fun codeFrom(scheme: String?, host: String?, path: String?): String? {
        val segments = path.orEmpty().split('/').filter { it.isNotEmpty() }
        val raw = when (scheme?.lowercase()) {
            "https", "http" -> if (segments.size >= 2 && segments[0] == "join") segments[1] else null
            SCHEME -> if (host == "join") segments.firstOrNull() else null
            else -> null
        } ?: return null
        return raw.uppercase().filter { it.isLetterOrDigit() }.takeIf { it.length == FamilyRepository.CODE_LENGTH }
    }

    private val _pending = MutableStateFlow<String?>(null)
    private var loaded = false

    /** The code from the last invite link opened, until it is used or dismissed. */
    fun pending(context: Context): StateFlow<String?> {
        if (!loaded) {
            loaded = true
            _pending.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PENDING, null)
        }
        return _pending.asStateFlow()
    }

    fun setPending(context: Context, code: String?) {
        loaded = true
        _pending.value = code
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            if (code == null) remove(KEY_PENDING) else putString(KEY_PENDING, code)
        }
    }
}
