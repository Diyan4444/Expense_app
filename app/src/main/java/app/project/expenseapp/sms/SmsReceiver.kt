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

package app.project.expenseapp.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import app.project.expenseapp.data.TransactionRepository
import app.project.expenseapp.notify.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Called by Android for every incoming SMS (needs RECEIVE_SMS). The SMS text is only parsed here,
 * on the phone; it is never stored or uploaded. Only the parsed fields are saved.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (parts.isNullOrEmpty()) return

        val sender = parts[0].displayOriginatingAddress ?: parts[0].originatingAddress ?: return
        // Long SMS arrive in several parts; join them back into one message.
        val body = parts.joinToString("") { it.displayMessageBody ?: it.messageBody ?: "" }
        val timestamp = parts[0].timestampMillis.takeIf { it > 0 } ?: System.currentTimeMillis()

        val parsed = SmsParser.parse(sender, body) ?: return

        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val result = TransactionRepository(appContext).logFromSms(sender, body, timestamp, parsed)
                if (result != null) Notifications.showAutoLogged(appContext, result)
            } catch (e: Exception) {
                Log.e("SmsReceiver", "Could not log SMS transaction", e)
            } finally {
                pending.finish()
            }
        }
    }
}
