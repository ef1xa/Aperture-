package com.example.data

import android.app.Activity
import android.content.ClipData
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class GoogleDriveAccountInfo(
    val email: String,
    val displayName: String
)

data class DriveBackedUpFile(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedTimeMillis: Long,
    val sha256: String,
    val originalFolder: String,
    val webViewLink: String
)

data class GoogleDriveUploadProgress(
    val isRunning: Boolean = false,
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val uploadedCount: Int = 0,
    val skippedDuplicateCount: Int = 0,
    val failedCount: Int = 0,
    val currentFileName: String = ""
)

sealed interface DriveAuthOutcome {
    data class Ready(val accessToken: String) : DriveAuthOutcome
    data class NeedsConsent(val intentSender: IntentSender) : DriveAuthOutcome
    data class Error(val message: String) : DriveAuthOutcome
}

data class DriveBackupResult(
    val folderId: String,
    val uploadedCount: Int,
    val skippedCount: Int,
    val failedCount: Int,
    val uploadedSha256s: Set<String>
)

class GoogleDriveBackupManager(private val context: Context) {

    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val APERTURE_FOLDER_NAME = "Aperture Backup"
        private const val GOOGLE_DRIVE_PACKAGE = "com.google.android.apps.docs"
        private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
        private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
        private const val MULTIPART_THRESHOLD_BYTES = 4 * 1024 * 1024L
        private const val TAG = "GoogleDriveBackup"
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    fun isDriveAppInstalled(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    GOOGLE_DRIVE_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(GOOGLE_DRIVE_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    private fun resolveWebClientId(): String {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        return if (resId != 0) context.getString(resId) else ""
    }

    suspend fun signInWithGoogle(activityContext: Context): Result<GoogleDriveAccountInfo> {
        val webClientId = resolveWebClientId()
        if (webClientId.isBlank()) {
            return Result.failure(
                IllegalStateException("Google OAuth client configuration not found in build resources.")
            )
        }
        return runCatching {
            val credentialManager = CredentialManager.create(activityContext)
            val option = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(
                context = activityContext,
                request = request
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleDriveAccountInfo(
                    email = googleId.id,
                    displayName = googleId.displayName ?: googleId.id
                )
            } else {
                error("Selected credential is not a Google Account.")
            }
        }.onFailure { err ->
            AppLogger.w(AppLogCategory.GOOGLE_PHOTOS, TAG, "Google Credential Manager sign-in notice: ${err.message}")
        }
    }

    suspend fun signOutGoogleAccount() {
        runCatching {
            val credentialManager = CredentialManager.create(context)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
    }

    suspend fun requestDriveAuthorization(): DriveAuthOutcome {
        return suspendCancellableCoroutine { cont ->
            val authRequest = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
                .build()
            Identity.getAuthorizationClient(context)
                .authorize(authRequest)
                .addOnSuccessListener { result ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val token = result.accessToken
                    val pendingIntent = result.pendingIntent
                    when {
                        result.hasResolution() && pendingIntent != null -> {
                            cont.resume(DriveAuthOutcome.NeedsConsent(pendingIntent.intentSender))
                        }
                        !token.isNullOrBlank() -> {
                            cont.resume(DriveAuthOutcome.Ready(token))
                        }
                        else -> {
                            cont.resume(DriveAuthOutcome.Error("Google Drive authorization returned no access token."))
                        }
                    }
                }
                .addOnFailureListener { err ->
                    if (!cont.isActive) return@addOnFailureListener
                    AppLogger.w(AppLogCategory.GOOGLE_PHOTOS, TAG, "Drive authorization failed: ${err.message}")
                    cont.resume(
                        DriveAuthOutcome.Error(
                            err.localizedMessage ?: "Google Play services authorization is unavailable on this device."
                        )
                    )
                }
        }
    }

    fun extractTokenFromConsentResult(intent: Intent?): String? {
        if (intent == null) return null
        return runCatching {
            Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(intent)
                .accessToken
        }.getOrNull()
    }

    suspend fun fetchGoogleUserEmail(accessToken: String): GoogleDriveAccountInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/about?fields=user(displayName,emailAddress)")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string().orEmpty())
                val user = json.optJSONObject("user") ?: return@runCatching null
                val email = user.optString("emailAddress")
                if (email.isBlank()) return@runCatching null
                GoogleDriveAccountInfo(
                    email = email,
                    displayName = user.optString("displayName", email).ifBlank { email }
                )
            }
        }.getOrNull()
    }

    suspend fun ensureApertureBackupFolder(
        accessToken: String,
        cachedFolderId: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!cachedFolderId.isNullOrBlank()) {
                val checkReq = Request.Builder()
                    .url("$DRIVE_FILES_URL/${cachedFolderId}?fields=id,trashed")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                val valid = runCatching {
                    httpClient.newCall(checkReq).execute().use { resp ->
                        resp.isSuccessful && !JSONObject(resp.body?.string().orEmpty()).optBoolean("trashed", true)
                    }
                }.getOrDefault(false)
                if (valid) return@runCatching cachedFolderId
            }

            val query = Uri.encode("name='$APERTURE_FOLDER_NAME' and mimeType='application/vnd.google-apps.folder' and trashed=false")
            val findReq = Request.Builder()
                .url("$DRIVE_FILES_URL?q=$query&fields=files(id,name)&spaces=drive")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(findReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Drive lookup failed (${resp.code}): $body")
                }
                val files = JSONObject(body).optJSONArray("files") ?: JSONArray()
                if (files.length() > 0) {
                    val existingId = files.getJSONObject(0).optString("id")
                    if (existingId.isNotBlank()) return@runCatching existingId
                }
            }

            val createPayload = JSONObject().apply {
                put("name", APERTURE_FOLDER_NAME)
                put("mimeType", "application/vnd.google-apps.folder")
            }
            val createReq = Request.Builder()
                .url("$DRIVE_FILES_URL?fields=id")
                .header("Authorization", "Bearer $accessToken")
                .post(createPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(createReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Could not create '$APERTURE_FOLDER_NAME' folder (${resp.code}): $body")
                }
                val id = JSONObject(body).optString("id")
                if (id.isBlank()) error("Google Drive did not return folder ID.")
                id
            }
        }
    }

    suspend fun listBackedUpFiles(
        accessToken: String,
        folderId: String
    ): Result<List<DriveBackedUpFile>> = withContext(Dispatchers.IO) {
        runCatching {
            val query = Uri.encode("'$folderId' in parents and trashed=false")
            val fields = Uri.encode("files(id,name,mimeType,size,modifiedTime,appProperties,webViewLink)")
            val req = Request.Builder()
                .url("$DRIVE_FILES_URL?q=$query&fields=$fields&orderBy=modifiedTime desc&pageSize=200")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Failed to list Drive backups (${resp.code}): $body")
                }
                val filesArray = JSONObject(body).optJSONArray("files") ?: JSONArray()
                buildList(filesArray.length()) {
                    for (i in 0 until filesArray.length()) {
                        val obj = filesArray.optJSONObject(i) ?: continue
                        val appProps = obj.optJSONObject("appProperties")
                        val modifiedIso = obj.optString("modifiedTime", "")
                        add(
                            DriveBackedUpFile(
                                id = obj.optString("id"),
                                name = obj.optString("name", "Photo"),
                                mimeType = obj.optString("mimeType", "application/octet-stream"),
                                sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L,
                                modifiedTimeMillis = parseIso8601Millis(modifiedIso),
                                sha256 = appProps?.optString("apertureSha256", "").orEmpty(),
                                originalFolder = appProps?.optString("apertureOriginalFolder", "").orEmpty(),
                                webViewLink = obj.optString("webViewLink", "")
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun backupPhotosToDrive(
        accessToken: String,
        cachedFolderId: String?,
        photos: List<PhotoItem>,
        knownBackedUpSha256s: Set<String>,
        onProgress: (GoogleDriveUploadProgress) -> Unit
    ): Result<DriveBackupResult> = withContext(Dispatchers.IO) {
        runCatching {
            val folderId = ensureApertureBackupFolder(accessToken, cachedFolderId).getOrThrow()
            val remoteFiles = listBackedUpFiles(accessToken, folderId).getOrDefault(emptyList())
            val existingRemoteShas = remoteFiles.mapNotNull { it.sha256.takeIf(String::isNotBlank) }.toHashSet()
            existingRemoteShas.addAll(knownBackedUpSha256s)
            val existingNameSizes = remoteFiles.mapTo(HashSet()) { "${it.name}|${it.sizeBytes}" }

            var uploadedCount = 0
            var skippedCount = 0
            var failedCount = 0
            val newlyBackedUpShas = HashSet<String>()

            photos.forEachIndexed { index, photo ->
                onProgress(
                    GoogleDriveUploadProgress(
                        isRunning = true,
                        processedCount = index,
                        totalCount = photos.size,
                        uploadedCount = uploadedCount,
                        skippedDuplicateCount = skippedCount,
                        failedCount = failedCount,
                        currentFileName = photo.displayName
                    )
                )

                val sha256 = computeContentSha256(photo.uri)
                val isAlreadyBackedUp = (sha256 != null && sha256 in existingRemoteShas) ||
                    "${photo.displayName}|${photo.sizeBytes}" in existingNameSizes

                if (isAlreadyBackedUp) {
                    skippedCount++
                    if (sha256 != null) newlyBackedUpShas.add(sha256)
                } else {
                    val uploaded = uploadSinglePhoto(
                        accessToken = accessToken,
                        folderId = folderId,
                        photo = photo,
                        sha256 = sha256.orEmpty()
                    )
                    if (uploaded) {
                        uploadedCount++
                        if (sha256 != null) {
                            existingRemoteShas.add(sha256)
                            newlyBackedUpShas.add(sha256)
                        }
                    } else {
                        failedCount++
                    }
                }
            }

            onProgress(
                GoogleDriveUploadProgress(
                    isRunning = false,
                    processedCount = photos.size,
                    totalCount = photos.size,
                    uploadedCount = uploadedCount,
                    skippedDuplicateCount = skippedCount,
                    failedCount = failedCount,
                    currentFileName = ""
                )
            )

            DriveBackupResult(
                folderId = folderId,
                uploadedCount = uploadedCount,
                skippedCount = skippedCount,
                failedCount = failedCount,
                uploadedSha256s = newlyBackedUpShas
            )
        }
    }

    private fun uploadSinglePhoto(
        accessToken: String,
        folderId: String,
        photo: PhotoItem,
        sha256: String
    ): Boolean {
        val mimeType = photo.mimeType.ifBlank {
            if (photo.isVideo) "video/mp4" else "image/jpeg"
        }
        val metadataJson = JSONObject().apply {
            put("name", photo.displayName)
            put("parents", JSONArray().put(folderId))
            put(
                "appProperties",
                JSONObject().apply {
                    if (sha256.isNotBlank()) put("apertureSha256", sha256)
                    put("apertureOriginalFolder", photo.folderPath)
                    put("apertureApp", "Aperture")
                }
            )
        }.toString()

        val size = photo.sizeBytes
        if (size in 1L..MULTIPART_THRESHOLD_BYTES) {
            val fileBytes = runCatching {
                context.contentResolver.openInputStream(photo.uri)?.use { it.readBytes() }
            }.getOrNull() ?: return false

            val boundary = "aperture_drive_${System.currentTimeMillis()}"
            val partHeader = "--$boundary\r\n" +
                "Content-Type: application/json; charset=UTF-8\r\n\r\n" +
                metadataJson + "\r\n" +
                "--$boundary\r\n" +
                "Content-Type: $mimeType\r\n\r\n"
            val partFooter = "\r\n--$boundary--"

            val body = object : RequestBody() {
                override fun contentType() = "multipart/related; boundary=$boundary".toMediaType()
                override fun contentLength(): Long =
                    partHeader.toByteArray().size.toLong() + fileBytes.size.toLong() + partFooter.toByteArray().size.toLong()

                override fun writeTo(sink: BufferedSink) {
                    sink.writeUtf8(partHeader)
                    sink.write(fileBytes)
                    sink.writeUtf8(partFooter)
                }
            }

            val req = Request.Builder()
                .url("$DRIVE_UPLOAD_URL?uploadType=multipart&fields=id")
                .header("Authorization", "Bearer $accessToken")
                .post(body)
                .build()

            return runCatching {
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        AppLogger.w(AppLogCategory.GOOGLE_PHOTOS, TAG, "Multipart upload failed (${resp.code}) for ${photo.displayName}")
                    }
                    resp.isSuccessful
                }
            }.getOrDefault(false)
        }

        // Resumable streaming upload for large photos and videos
        val initReq = Request.Builder()
            .url("$DRIVE_UPLOAD_URL?uploadType=resumable&fields=id")
            .header("Authorization", "Bearer $accessToken")
            .header("X-Upload-Content-Type", mimeType)
            .apply {
                if (size > 0L) header("X-Upload-Content-Length", size.toString())
            }
            .post(metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val sessionUri = runCatching {
            httpClient.newCall(initReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.header("Location")
            }
        }.getOrNull() ?: return false

        val streamingBody = object : RequestBody() {
            override fun contentType() = mimeType.toMediaType()
            override fun contentLength(): Long = if (size > 0L) size else -1L
            override fun writeTo(sink: BufferedSink) {
                val input = context.contentResolver.openInputStream(photo.uri)
                    ?: error("Unable to open photo stream: ${photo.uri}")
                input.use { stream ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        sink.write(buffer, 0, read)
                    }
                }
            }
        }

        val uploadReq = Request.Builder()
            .url(sessionUri)
            .put(streamingBody)
            .build()

        return runCatching {
            httpClient.newCall(uploadReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    AppLogger.w(AppLogCategory.GOOGLE_PHOTOS, TAG, "Resumable upload failed (${resp.code}) for ${photo.displayName}")
                }
                resp.isSuccessful
            }
        }.getOrDefault(false)
    }

    suspend fun downloadAndRestoreToGallery(
        accessToken: String,
        driveFile: DriveBackedUpFile
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$DRIVE_FILES_URL/${driveFile.id}?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Download failed (${resp.code})")
                }
                val isVideo = driveFile.mimeType.startsWith("video/", ignoreCase = true)
                val collection = if (isVideo) {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                val relativePath = if (isVideo) {
                    "${Environment.DIRECTORY_MOVIES}/Aperture Restored"
                } else {
                    "${Environment.DIRECTORY_PICTURES}/Aperture Restored"
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, driveFile.name)
                    put(MediaStore.MediaColumns.MIME_TYPE, driveFile.mimeType)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val destUri = resolver.insert(collection, values)
                    ?: error("Could not create MediaStore destination file")
                val input = resp.body?.byteStream() ?: error("Empty Drive download stream")
                resolver.openOutputStream(destUri)?.use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                } ?: error("Could not write to gallery file")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val publish = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(destUri, publish, null, null)
                }
                destUri
            }
        }
    }

    suspend fun deleteDriveFile(
        accessToken: String,
        fileId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$DRIVE_FILES_URL/$fileId")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 204 && resp.code != 404) {
                    error("Delete failed (${resp.code})")
                }
            }
        }
    }

    fun sharePhotosViaDriveApp(photos: List<PhotoItem>): Int {
        if (photos.isEmpty()) return 0
        val shareUris = photos.take(100).mapNotNull { photo ->
            if (photo.uri.scheme == ContentResolver.SCHEME_FILE) {
                val path = photo.uri.path ?: return@mapNotNull null
                runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
                }.getOrNull()
            } else {
                photo.uri
            }
        }
        if (shareUris.isEmpty()) return 0

        val clipData = ClipData.newRawUri("Save to Google Drive", shareUris.first()).apply {
            for (i in 1 until shareUris.size) {
                addItem(ClipData.Item(shareUris[i]))
            }
        }
        val hasPhotos = photos.any { !it.isVideo }
        val hasVideos = photos.any { it.isVideo }
        val mime = when {
            hasPhotos && hasVideos -> "*/*"
            hasVideos -> "video/*"
            else -> "image/*"
        }

        val baseIntent = if (shareUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, shareUris.first())
                this.clipData = clipData
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(shareUris))
                this.clipData = clipData
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        if (isDriveAppInstalled()) {
            val direct = Intent(baseIntent).apply {
                setPackage(GOOGLE_DRIVE_PACKAGE)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(direct); true }.getOrDefault(false)) {
                return shareUris.size
            }
        }

        val chooser = Intent.createChooser(baseIntent, "Back up to Google Drive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        return if (runCatching { context.startActivity(chooser); true }.getOrDefault(false)) {
            shareUris.size
        } else {
            0
        }
    }

    fun computeContentSha256(uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
        }.getOrNull()
    }

    private fun parseIso8601Millis(raw: String): Long {
        if (raw.isBlank()) return 0L
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            sdf.parse(raw)?.time ?: 0L
        }.getOrElse {
            runCatching {
                val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                sdf.parse(raw)?.time ?: 0L
            }.getOrDefault(0L)
        }
    }
}
