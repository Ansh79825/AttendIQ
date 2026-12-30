package com.attendiq.core.data.firebase

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Production Google Sign-In powered by Android Credential Manager + Firebase Auth.
 * Offline attendance never requires authentication — sign-in is only prompted for Community Notes.
 * Public email addresses are NOT exposed in the public `users` document.
 */
@Singleton
class FirebaseAuthManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _currentUser = MutableStateFlow<CommunityUser?>(null)
    val currentUser: StateFlow<CommunityUser?> = _currentUser.asStateFlow()

    val isFirebaseConfigured: Boolean
        get() = FirebaseConfigGuard.isConfigured(context)

    init {
        FirebaseConfigGuard.authOrNull(context)?.let { auth ->
            _currentUser.value = auth.currentUser?.toCommunityUser()
            auth.addAuthStateListener { fbAuth ->
                _currentUser.value = fbAuth.currentUser?.toCommunityUser()
            }
        }
    }

    suspend fun signInWithGoogle(
        activity: Activity,
        branchCode: String = "IT",
        semesterNumber: Int = 6,
        sectionName: String = "A"
    ): Result<CommunityUser> = runCatching {
        val auth = FirebaseConfigGuard.authOrNull(context) ?: throw FirebaseNotConfiguredException()
        val webClientId = FirebaseConfigGuard.webClientIdOrNull(context)
            ?: throw IllegalStateException(
                "Missing default_web_client_id. Enable Google Sign-In in Firebase Console, add your SHA-1/SHA-256 fingerprint, and re-download google-services.json."
            )

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credManager = CredentialManager.create(activity)
        val result = credManager.getCredential(request = request, context = activity)
        val credential = result.credential
        if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val fbCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val authResult = auth.signInWithCredential(fbCred).await()
            val user = authResult.user ?: error("Google Sign-In succeeded but Firebase returned no user.")
            val communityUser = user.toCommunityUser(branchCode, semesterNumber, sectionName)
            syncUserProfileToFirestore(communityUser)
            _currentUser.value = communityUser
            communityUser
        } else {
            error("Unexpected credential type received from Google Sign-In.")
        }
    }

    suspend fun syncUserProfileToFirestore(user: CommunityUser) = withContext(Dispatchers.IO) {
        val db = FirebaseConfigGuard.firestoreOrNull(context) ?: return@withContext
        // Public profile excludes personal email address for privacy
        val publicDoc = mapOf(
            "uid" to user.uid,
            "displayName" to user.displayName,
            "photoUrl" to (user.photoUrl ?: ""),
            "branchCode" to user.branchCode,
            "semesterNumber" to user.semesterNumber,
            "sectionName" to user.sectionName,
            "isInstitutionalEmail" to user.isInstitutionalEmail,
            "isEmailVerified" to user.isEmailVerified,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        runCatching {
            db.collection("users").document(user.uid).set(publicDoc, SetOptions.merge()).await()
            // Private subdocument visible strictly to owner (uid)
            db.collection("users").document(user.uid).collection("private").document("account")
                .set(mapOf("email" to user.email, "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge())
                .await()
        }.onFailure { FirebaseConfigGuard.recordNonFatal(context, it) }
    }

    suspend fun sendEmailVerification(): Result<Unit> = runCatching {
        val auth = FirebaseConfigGuard.authOrNull(context) ?: throw FirebaseNotConfiguredException()
        val user = auth.currentUser ?: error("Please sign in first.")
        user.sendEmailVerification().await()
        Unit
    }

    suspend fun reloadCurrentUser(): Result<CommunityUser?> = runCatching {
        val auth = FirebaseConfigGuard.authOrNull(context) ?: return@runCatching null
        val user = auth.currentUser ?: return@runCatching null
        user.reload().await()
        val updated = auth.currentUser?.toCommunityUser()
        _currentUser.value = updated
        updated
    }

    suspend fun signOut() {
        runCatching { FirebaseConfigGuard.authOrNull(context)?.signOut() }
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
        _currentUser.value = null
    }

    suspend fun deleteAccount(): Result<Unit> = runCatching {
        val auth = FirebaseConfigGuard.authOrNull(context) ?: throw FirebaseNotConfiguredException()
        val user = auth.currentUser ?: error("No active cloud account.")
        val uid = user.uid
        val db = FirebaseConfigGuard.firestoreOrNull(context)
        val storage = FirebaseConfigGuard.storageOrNull(context)

        // Best-effort cleanup of user-owned notes, storage objects, and user doc
        if (db != null) {
            val ownedNotes = runCatching {
                db.collection("notes").whereEqualTo("uploaderId", uid).get().await()
            }.getOrNull()
            ownedNotes?.documents?.forEach { doc ->
                val path = doc.getString("storagePath")
                if (!path.isNullOrBlank() && storage != null) {
                    runCatching { storage.reference.child(path).delete().await() }
                }
                runCatching { doc.reference.delete().await() }
            }
            runCatching { db.collection("users").document(uid).collection("private").document("account").delete().await() }
            runCatching { db.collection("users").document(uid).delete().await() }
        }
        user.delete().await()
        signOut()
    }

    private fun FirebaseUser.toCommunityUser(
        branchCode: String = _currentUser.value?.branchCode ?: "IT",
        semesterNumber: Int = _currentUser.value?.semesterNumber ?: 6,
        sectionName: String = _currentUser.value?.sectionName ?: "A"
    ) = CommunityUser(
        uid = uid,
        displayName = displayName?.ifBlank { "DTU Student" } ?: "DTU Student",
        email = email ?: "",
        isEmailVerified = isEmailVerified,
        photoUrl = photoUrl?.toString(),
        branchCode = branchCode,
        semesterNumber = semesterNumber,
        sectionName = sectionName
    )
}
