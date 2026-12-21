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

package app.project.expenseapp.auth

import android.annotation.SuppressLint
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** A message that can be shown to the user as it is. */
class AuthError(message: String) : Exception(message)

/**
 * Google sign-in only. It works when the fork's google-services.json includes a web OAuth client
 * (the Firebase console adds it when Google sign-in is enabled; see README Step 4).
 */
class AuthRepository(private val appContext: Context) {

    private val auth = FirebaseAuth.getInstance()

    val currentUser: FirebaseUser? get() = auth.currentUser

    fun userChanges(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    /** Read at runtime so a fork without Google sign-in still compiles. */
    @SuppressLint("DiscouragedApi")
    fun googleWebClientId(): String? {
        val resId = appContext.resources.getIdentifier("default_web_client_id", "string", appContext.packageName)
        return if (resId != 0) appContext.getString(resId).takeIf { it.isNotBlank() } else null
    }

    /** [activityContext] must be an Activity: the Google account picker is shown over it. */
    suspend fun signInWithGoogle(activityContext: Context) {
        val clientId = googleWebClientId()
            ?: throw AuthError("Google sign-in isn't set up in this copy of the app yet. Whoever built it needs to turn it on in Firebase.")
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()
        val credential = try {
            CredentialManager.create(activityContext).getCredential(activityContext, request).credential
        } catch (e: GetCredentialCancellationException) {
            return // user closed the picker
        } catch (e: NoCredentialException) {
            throw AuthError("No Google account found on this phone.")
        } catch (e: GetCredentialException) {
            throw AuthError("Google sign-in failed: ${e.message ?: "unknown error"}")
        }
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            throw AuthError("Google sign-in returned an unexpected credential.")
        }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        friendly { auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await() }
    }

    suspend fun signOut() {
        auth.signOut()
        try {
            CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // Nothing to clear.
        }
    }

    /** Deletes the Firebase sign-in account itself. Firebase asks for a recent sign-in first. */
    suspend fun deleteSignInAccount() {
        val user = auth.currentUser ?: return
        try {
            user.delete().await()
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            throw AuthError("For your safety, sign out, sign in again, then delete the account straight away.")
        }
        signOut()
    }

    private suspend fun <T> friendly(block: suspend () -> T): T = try {
        block()
    } catch (e: FirebaseAuthUserCollisionException) {
        throw AuthError("This email is already linked to another sign-in method in this app's Firebase project.")
    } catch (e: FirebaseAuthInvalidUserException) {
        throw AuthError("This account was disabled.")
    } catch (e: FirebaseAuthInvalidCredentialsException) {
        throw AuthError("Google sign-in was rejected. Try again.")
    } catch (e: FirebaseNetworkException) {
        throw AuthError("No internet connection.")
    }
}
