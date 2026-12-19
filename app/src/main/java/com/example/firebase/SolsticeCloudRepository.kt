package com.example.firebase

import android.content.Context
import com.example.R
import com.example.model.WidgetConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val VALID_DOC_ID = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
private const val DEFAULT_CONFIG_DOC_ID = "default"
private const val PRESETS_LIMIT = 30L

class SolsticeCloudRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id),
    ),
  )

  private fun requireUserId(expectedUserId: String): String {
    val uid = auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user write." }
    require(VALID_DOC_ID.matches(uid)) { "Invalid user identifier." }
    return uid
  }

  private fun userDoc(userId: String) = db.collection("users").document(userId)

  private fun defaultConfigDoc(userId: String) =
    userDoc(userId).collection("configs").document(DEFAULT_CONFIG_DOC_ID)

  private fun presetsCollection(userId: String) =
    userDoc(userId).collection("presets")

  suspend fun ensureUserProfile(
    userId: String,
    displayName: String?,
    photoUrl: String?,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId(userId)
      val safeName = displayName?.trim()?.takeIf { it.isNotEmpty() }
        ?.take(MAX_DISPLAY_NAME_LENGTH) ?: "Solstice User"
      val safePhoto = photoUrl?.trim()?.takeIf { it.isNotEmpty() }
        ?.take(MAX_PHOTO_URL_LENGTH)

      val docRef = userDoc(uid)
      val existing = docRef.get().await()
      if (existing.exists()) {
        val updatePayload = buildMap<String, Any> {
          put("displayName", safeName)
          if (safePhoto != null) put("photoUrl", safePhoto)
          put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.update(updatePayload).await()
      } else {
        val createPayload = buildMap<String, Any> {
          put("userId", uid)
          put("displayName", safeName)
          if (safePhoto != null) put("photoUrl", safePhoto)
          put("createdAt", FieldValue.serverTimestamp())
          put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.set(createPayload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  fun observeDefaultConfig(userId: String): Flow<RemoteConfigSnapshot> {
    val path = "users/$userId/configs/$DEFAULT_CONFIG_DOC_ID"
    return defaultConfigDoc(userId)
      .snapshots()
      .map { snapshot ->
        if (!snapshot.exists()) {
          RemoteConfigSnapshot(
            exists = false,
            config = null,
            updatedAt = null,
            hasPendingWrites = snapshot.metadata.hasPendingWrites(),
          )
        } else {
          val settingsMap = snapshot.get("settings") as? Map<*, *>
          RemoteConfigSnapshot(
            exists = true,
            config = widgetConfigFromFirestoreMap(settingsMap),
            updatedAt = snapshot.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            hasPendingWrites = snapshot.metadata.hasPendingWrites(),
          )
        }
      }
      .catch { error ->
        if (isPureCancellation(error)) throw error
        if (auth.currentUser?.uid == userId) {
          handleFirestoreError(error, OperationType.GET, path)
        }
        throw error
      }
  }

  suspend fun saveDefaultConfig(
    userId: String,
    config: WidgetConfig,
    knownExists: Boolean,
  ): Result<Unit> {
    val path = "users/$userId/configs/$DEFAULT_CONFIG_DOC_ID"
    return try {
      val uid = requireUserId(userId)
      val docRef = defaultConfigDoc(uid)
      val settingsMap = config.toFirestoreMap()
      val updatePayload = mapOf<String, Any>(
        "settings" to settingsMap,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      val createPayload = mapOf<String, Any>(
        "userId" to uid,
        "settings" to settingsMap,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )

      if (knownExists) {
        try {
          docRef.update(updatePayload).await()
        } catch (e: FirebaseFirestoreException) {
          if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
            docRef.set(createPayload).await()
          } else {
            throw e
          }
        }
      } else {
        val snap = docRef.get().await()
        if (snap.exists()) {
          docRef.update(updatePayload).await()
        } else {
          docRef.set(createPayload).await()
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  fun observePresets(userId: String): Flow<List<SavedPreset>> {
    val path = "users/$userId/presets"
    return presetsCollection(userId)
      .orderBy("updatedAt", Query.Direction.DESCENDING)
      .limit(PRESETS_LIMIT)
      .snapshots()
      .map { querySnapshot ->
        querySnapshot.toObjects(
          SavedPreset::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      }
      .catch { error ->
        if (isPureCancellation(error)) throw error
        if (auth.currentUser?.uid == userId) {
          handleFirestoreError(error, OperationType.LIST, path)
        }
        throw error
      }
  }

  suspend fun savePreset(
    userId: String,
    name: String,
    config: WidgetConfig,
  ): Result<String> {
    val basePath = "users/$userId/presets"
    var docPath = basePath
    return try {
      val uid = requireUserId(userId)
      val trimmed = name.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= MAX_PRESET_NAME_LENGTH) {
        "Preset name must be 1 to $MAX_PRESET_NAME_LENGTH characters."
      }
      val docRef = presetsCollection(uid).document()
      docPath = docRef.path
      val payload = mapOf<String, Any>(
        "userId" to uid,
        "name" to trimmed,
        "settings" to config.toFirestoreMap(),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deletePreset(userId: String, presetId: String): Result<Unit> {
    val path = "users/$userId/presets/$presetId"
    return try {
      val uid = requireUserId(userId)
      require(VALID_DOC_ID.matches(presetId)) { "Invalid preset identifier." }
      presetsCollection(uid).document(presetId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }
}
