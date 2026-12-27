package com.example.backup

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

sealed class DriveApiException(message: String, cause: Throwable? = null) : IOException(message, cause) {
  class Unauthorized(message: String = "Google Drive session expired. Please authorize again.") :
    DriveApiException(message)

  class InsufficientPermissions(
    message: String = "Pocket PDF Tools needs Google Drive permission to access its backup folder.",
  ) : DriveApiException(message)

  class QuotaExceeded(
    message: String = "Your Google Drive storage is full or API quota was reached. Free up space and try again.",
  ) : DriveApiException(message)

  class NotFound(message: String = "Backup file or folder was not found on Google Drive.") :
    DriveApiException(message)

  class NetworkOffline(message: String = "Internet connection required to reach Google Drive.") :
    DriveApiException(message)

  class ServerError(message: String = "Google Drive returned a temporary error. Please try again.") :
    DriveApiException(message)
}

interface CloudBackupDriveClient {
  suspend fun ensureBackupFolder(accessToken: String, cachedFolderId: String? = null): String

  suspend fun listBackups(
    accessToken: String,
    folderId: String?,
    ownerUid: String,
  ): List<RemoteBackupItem>

  suspend fun uploadBackupResumable(
    accessToken: String,
    folderId: String,
    archive: LocalBackupArchive,
    onProgress: (Int) -> Unit = {},
  ): RemoteBackupItem

  suspend fun downloadBackup(
    accessToken: String,
    fileId: String,
    destFile: File,
    expectedSizeBytes: Long = 0L,
    onProgress: (Int) -> Unit = {},
  )

  suspend fun deleteBackup(accessToken: String, fileId: String)
}

/**
 * Lightweight official Google Drive REST API v3 client using [HttpsURLConnection].
 *
 * - Strictly targets `https://www.googleapis.com/` with redirects disabled.
 * - Uses visible user folder `Pocket PDF Tools Backups` (never hidden `appDataFolder`).
 * - Implements Drive resumable chunked uploads with offset recovery on transient failures.
 * - Never logs OAuth access tokens.
 */
class HttpGoogleDriveBackupClient : CloudBackupDriveClient {
  private val json = Json { ignoreUnknownKeys = true }

  override suspend fun ensureBackupFolder(accessToken: String, cachedFolderId: String?): String =
    withContext(Dispatchers.IO) {
      // 1. Validate cached folder ID if present
      if (!cachedFolderId.isNullOrBlank()) {
        val valid =
          runCatching {
            val resp =
              executeGet(
                url = "$DRIVE_API_BASE/files/${urlEncode(cachedFolderId)}?fields=id,name,mimeType,trashed",
                accessToken = accessToken,
              )
            val obj = json.parseToJsonElement(resp).jsonObject
            obj["trashed"]?.jsonPrimitive?.content != "true" &&
              obj["mimeType"]?.jsonPrimitive?.content == FOLDER_MIME_TYPE
          }.getOrDefault(false)
        if (valid) return@withContext cachedFolderId
      }

      // 2. Search for existing Pocket PDF Tools Backups folder created with drive.file scope
      val queryRole =
        "mimeType='$FOLDER_MIME_TYPE' and trashed=false and appProperties has { key='${CloudBackupConstants.APP_PROP_ROLE}' and value='${CloudBackupConstants.APP_PROP_ROLE_ROOT}' }"
      findFirstFolderId(accessToken, queryRole)?.let { return@withContext it }

      val escapedName = CloudBackupConstants.DRIVE_BACKUP_FOLDER_NAME.replace("'", "\\'")
      val queryByName = "mimeType='$FOLDER_MIME_TYPE' and trashed=false and name='$escapedName'"
      findFirstFolderId(accessToken, queryByName)?.let { return@withContext it }

      // 3. Create visible normal Google Drive folder
      val metadata =
        buildJsonObject {
          put("name", CloudBackupConstants.DRIVE_BACKUP_FOLDER_NAME)
          put("mimeType", FOLDER_MIME_TYPE)
          put("description", "Visible backups created by Pocket PDF Tools (edgarworks).")
          put(
            "appProperties",
            buildJsonObject {
              put(CloudBackupConstants.APP_PROP_ROLE, CloudBackupConstants.APP_PROP_ROLE_ROOT)
            },
          )
        }
      val createdJson =
        executeJsonRequest(
          method = "POST",
          url = "$DRIVE_API_BASE/files?fields=id,name",
          accessToken = accessToken,
          bodyJson = metadata.toString(),
        )
      json.parseToJsonElement(createdJson).jsonObject["id"]?.jsonPrimitive?.content
        ?.takeIf { it.isNotBlank() }
        ?: throw DriveApiException.ServerError("Google Drive did not return a backup folder ID.")
    }

  override suspend fun listBackups(
    accessToken: String,
    folderId: String?,
    ownerUid: String,
  ): List<RemoteBackupItem> =
    withContext(Dispatchers.IO) {
      val q =
        if (!folderId.isNullOrBlank()) {
          "('$folderId' in parents or appProperties has { key='${CloudBackupConstants.APP_PROP_ROLE}' and value='${CloudBackupConstants.APP_PROP_ROLE_ARCHIVE}' }) and trashed=false and mimeType='application/zip'"
        } else {
          "appProperties has { key='${CloudBackupConstants.APP_PROP_ROLE}' and value='${CloudBackupConstants.APP_PROP_ROLE_ARCHIVE}' } and trashed=false and mimeType='application/zip'"
        }
      val fields =
        "files(id,name,size,createdTime,modifiedTime,description,appProperties)"
      val url =
        "$DRIVE_API_BASE/files?q=${urlEncode(q)}&fields=${urlEncode(fields)}&orderBy=createdTime%20desc&pageSize=50"
      val responseText = executeGet(url, accessToken)
      val files = json.parseToJsonElement(responseText).jsonObject["files"]?.jsonArray ?: return@withContext emptyList()
      files.mapNotNull { el ->
        val obj = el.jsonObject
        val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
        val name = obj["name"]?.jsonPrimitive?.content ?: "backup.zip"
        val size = obj["size"]?.jsonPrimitive?.longOrNull ?: 0L
        val props = obj["appProperties"]?.jsonObject
        val propOwner = props?.get(CloudBackupConstants.APP_PROP_OWNER_UID)?.jsonPrimitive?.content.orEmpty()
        if (ownerUid.isNotBlank() && propOwner.isNotBlank() && propOwner != ownerUid) {
          return@mapNotNull null
        }
        val createdTimeStr = obj["createdTime"]?.jsonPrimitive?.content
          ?: obj["modifiedTime"]?.jsonPrimitive?.content
        RemoteBackupItem(
          driveFileId = id,
          name = name,
          sizeBytes = size,
          createdAtEpochMs = parseIso8601(createdTimeStr),
          backupId = props?.get(CloudBackupConstants.APP_PROP_BACKUP_ID)?.jsonPrimitive?.content.orEmpty(),
          backupVersion =
            props?.get(CloudBackupConstants.APP_PROP_BACKUP_VERSION)?.jsonPrimitive?.content?.toIntOrNull()
              ?: CloudBackupConstants.BACKUP_FORMAT_VERSION,
          appVersionName = props?.get(CloudBackupConstants.APP_PROP_APP_VERSION)?.jsonPrimitive?.content.orEmpty(),
          ownerUid = propOwner,
          entryCount = props?.get(CloudBackupConstants.APP_PROP_ENTRY_COUNT)?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
          sha256 = props?.get(CloudBackupConstants.APP_PROP_SHA256)?.jsonPrimitive?.content.orEmpty(),
          description = obj["description"]?.jsonPrimitive?.content.orEmpty(),
        )
      }.sortedByDescending { it.createdAtEpochMs }
    }

  override suspend fun uploadBackupResumable(
    accessToken: String,
    folderId: String,
    archive: LocalBackupArchive,
    onProgress: (Int) -> Unit,
  ): RemoteBackupItem =
    withContext(Dispatchers.IO) {
      val totalBytes = archive.file.length()
      if (totalBytes <= 0L) {
        throw IllegalStateException("Cannot upload an empty backup archive.")
      }

      // 1. Initiate resumable upload session
      val metadata =
        buildJsonObject {
          put("name", archive.file.name)
          put("mimeType", "application/zip")
          put("parents", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive(folderId)) })
          put(
            "description",
            "Pocket PDF Tools backup v${archive.manifest.backupFormatVersion} (${archive.manifest.entries.size} files)",
          )
          put(
            "appProperties",
            buildJsonObject {
              put(CloudBackupConstants.APP_PROP_ROLE, CloudBackupConstants.APP_PROP_ROLE_ARCHIVE)
              put(CloudBackupConstants.APP_PROP_BACKUP_ID, archive.manifest.backupId)
              put(CloudBackupConstants.APP_PROP_BACKUP_VERSION, archive.manifest.backupFormatVersion.toString())
              put(CloudBackupConstants.APP_PROP_APP_VERSION, archive.manifest.appVersionName)
              put(CloudBackupConstants.APP_PROP_OWNER_UID, archive.manifest.ownerUid)
              put(CloudBackupConstants.APP_PROP_ENTRY_COUNT, archive.manifest.entries.size.toString())
              put(CloudBackupConstants.APP_PROP_SHA256, archive.sha256)
            },
          )
        }

      val sessionUrl =
        initiateResumableSession(
          accessToken = accessToken,
          metadataJson = metadata.toString(),
          totalBytes = totalBytes,
        )

      // 2. Upload file in chunks with automatic offset recovery on interrupted chunks
      var uploadedOffset = 0L
      var retries = 0
      var finalResponseJson: String? = null
      val chunkBuf = ByteArray(UPLOAD_CHUNK_BYTES)

      RandomAccessFile(archive.file, "r").use { raf ->
        while (uploadedOffset < totalBytes) {
          raf.seek(uploadedOffset)
          val remaining = totalBytes - uploadedOffset
          val toRead = minOf(chunkBuf.size.toLong(), remaining).toInt()
          var filled = 0
          while (filled < toRead) {
            val r = raf.read(chunkBuf, filled, toRead - filled)
            if (r <= 0) break
            filled += r
          }
          val endByte = uploadedOffset + filled - 1L
          val conn = openSecureConnection(sessionUrl, "PUT", accessToken)
          try {
            conn.doOutput = true
            conn.setFixedLengthStreamingMode(filled)
            conn.setRequestProperty("Content-Type", "application/zip")
            conn.setRequestProperty("Content-Range", "bytes $uploadedOffset-$endByte/$totalBytes")
            conn.outputStream.use { out ->
              out.write(chunkBuf, 0, filled)
              out.flush()
            }
            val code = conn.responseCode
            when (code) {
              200, 201 -> {
                finalResponseJson = readBody(conn)
                uploadedOffset = totalBytes
                onProgress(100)
              }
              308 -> {
                val rangeHeader = conn.getHeaderField("Range")
                uploadedOffset = parseRangeUpperBound(rangeHeader)?.plus(1L) ?: (uploadedOffset + filled)
                retries = 0
                onProgress(((uploadedOffset.toFloat() / totalBytes.toFloat()) * 100f).toInt().coerceIn(0, 99))
              }
              else -> {
                val errBody = readErrorBody(conn)
                if (code in 500..599 && retries < MAX_CHUNK_RETRIES) {
                  retries++
                  uploadedOffset = queryUploadOffset(sessionUrl, accessToken, totalBytes)
                } else {
                  throw mapHttpError(code, errBody)
                }
              }
            }
          } catch (e: DriveApiException) {
            throw e
          } catch (e: IOException) {
            if (retries < MAX_CHUNK_RETRIES) {
              retries++
              uploadedOffset = queryUploadOffset(sessionUrl, accessToken, totalBytes)
            } else {
              throw DriveApiException.NetworkOffline("Upload was interrupted. Check your connection and retry.")
            }
          } finally {
            conn.disconnect()
          }
        }
      }

      val createdBody = finalResponseJson
        ?: throw DriveApiException.ServerError("Google Drive upload finished without a file confirmation.")
      val createdObj = json.parseToJsonElement(createdBody).jsonObject
      val fileId = createdObj["id"]?.jsonPrimitive?.content
        ?: throw DriveApiException.ServerError("Uploaded backup did not include a Drive file ID.")

      // 3. Verify uploaded file exists and byte size matches exactly
      val verifyBody =
        executeGet(
          "$DRIVE_API_BASE/files/${urlEncode(fileId)}?fields=id,name,size,createdTime",
          accessToken,
        )
      val verifyObj = json.parseToJsonElement(verifyBody).jsonObject
      val remoteSize = verifyObj["size"]?.jsonPrimitive?.longOrNull ?: 0L
      if (remoteSize != totalBytes) {
        throw DriveApiException.ServerError(
          "Upload verification failed: expected $totalBytes bytes on Drive, found $remoteSize."
        )
      }

      RemoteBackupItem(
        driveFileId = fileId,
        name = verifyObj["name"]?.jsonPrimitive?.content ?: archive.file.name,
        sizeBytes = remoteSize,
        createdAtEpochMs = parseIso8601(verifyObj["createdTime"]?.jsonPrimitive?.content),
        backupId = archive.manifest.backupId,
        backupVersion = archive.manifest.backupFormatVersion,
        appVersionName = archive.manifest.appVersionName,
        ownerUid = archive.manifest.ownerUid,
        entryCount = archive.manifest.entries.size,
        sha256 = archive.sha256,
      )
    }

  override suspend fun downloadBackup(
    accessToken: String,
    fileId: String,
    destFile: File,
    expectedSizeBytes: Long,
    onProgress: (Int) -> Unit,
  ) =
    withContext(Dispatchers.IO) {
      destFile.parentFile?.mkdirs()
      var downloaded = if (destFile.exists()) destFile.length() else 0L
      if (expectedSizeBytes > 0L && downloaded > expectedSizeBytes) {
        destFile.delete()
        downloaded = 0L
      }
      var attempts = 0
      while (true) {
        val url = "$DRIVE_API_BASE/files/${urlEncode(fileId)}?alt=media"
        val conn = openSecureConnection(url, "GET", accessToken)
        try {
          if (downloaded > 0L) {
            conn.setRequestProperty("Range", "bytes=$downloaded-")
          }
          val code = conn.responseCode
          if (code !in listOf(200, 206)) {
            throw mapHttpError(code, readErrorBody(conn))
          }
          val append = code == 206 && downloaded > 0L
          if (!append) downloaded = 0L
          val contentLen = conn.contentLengthLong.takeIf { it > 0L } ?: 0L
          val total = if (expectedSizeBytes > 0L) expectedSizeBytes else (downloaded + contentLen)

          BufferedOutputStream(FileOutputStream(destFile, append)).use { out ->
            conn.inputStream.use { input ->
              val buf = ByteArray(16 * 1024)
              while (true) {
                val r = input.read(buf)
                if (r <= 0) break
                out.write(buf, 0, r)
                downloaded += r
                if (total > 0L) {
                  onProgress(((downloaded.toFloat() / total.toFloat()) * 100f).toInt().coerceIn(0, 100))
                }
              }
            }
          }
          if (expectedSizeBytes > 0L && destFile.length() != expectedSizeBytes) {
            throw IOException("Downloaded size mismatch (${destFile.length()} of $expectedSizeBytes bytes).")
          }
          onProgress(100)
          return@withContext
        } catch (e: DriveApiException) {
          throw e
        } catch (e: IOException) {
          attempts++
          if (attempts >= MAX_CHUNK_RETRIES) {
            throw DriveApiException.NetworkOffline("Download interrupted. Check your connection and try again.")
          }
        } finally {
          conn.disconnect()
        }
      }
    }

  override suspend fun deleteBackup(accessToken: String, fileId: String) =
    withContext(Dispatchers.IO) {
      val conn = openSecureConnection("$DRIVE_API_BASE/files/${urlEncode(fileId)}", "DELETE", accessToken)
      try {
        val code = conn.responseCode
        if (code !in listOf(200, 204)) {
          throw mapHttpError(code, readErrorBody(conn))
        }
      } finally {
        conn.disconnect()
      }
    }

  private fun findFirstFolderId(accessToken: String, query: String): String? {
    val resp =
      executeGet(
        url = "$DRIVE_API_BASE/files?q=${urlEncode(query)}&fields=${urlEncode("files(id,name)")}&pageSize=5",
        accessToken = accessToken,
      )
    val files = json.parseToJsonElement(resp).jsonObject["files"]?.jsonArray ?: return null
    return files.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
  }

  private fun initiateResumableSession(
    accessToken: String,
    metadataJson: String,
    totalBytes: Long,
  ): String {
    val conn =
      openSecureConnection(
        "$DRIVE_UPLOAD_BASE/files?uploadType=resumable&fields=id,name,size,createdTime",
        "POST",
        accessToken,
      )
    try {
      val bytes = metadataJson.toByteArray(Charsets.UTF_8)
      conn.doOutput = true
      conn.setFixedLengthStreamingMode(bytes.size)
      conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
      conn.setRequestProperty("X-Upload-Content-Type", "application/zip")
      conn.setRequestProperty("X-Upload-Content-Length", totalBytes.toString())
      conn.outputStream.use { it.write(bytes) }
      val code = conn.responseCode
      if (code !in 200..201) {
        throw mapHttpError(code, readErrorBody(conn))
      }
      val location = conn.getHeaderField("Location").orEmpty().trim()
      if (!location.startsWith("https://www.googleapis.com/")) {
        throw DriveApiException.ServerError("Google Drive returned an unexpected upload URL.")
      }
      return location
    } finally {
      conn.disconnect()
    }
  }

  private fun queryUploadOffset(sessionUrl: String, accessToken: String, totalBytes: Long): Long {
    val conn = openSecureConnection(sessionUrl, "PUT", accessToken)
    return try {
      conn.doOutput = true
      conn.setFixedLengthStreamingMode(0)
      conn.setRequestProperty("Content-Range", "bytes */$totalBytes")
      val code = conn.responseCode
      if (code == 308) {
        parseRangeUpperBound(conn.getHeaderField("Range"))?.plus(1L) ?: 0L
      } else {
        0L
      }
    } catch (_: Exception) {
      0L
    } finally {
      conn.disconnect()
    }
  }

  private fun executeGet(url: String, accessToken: String): String {
    val conn = openSecureConnection(url, "GET", accessToken)
    try {
      val code = conn.responseCode
      if (code !in 200..299) throw mapHttpError(code, readErrorBody(conn))
      return readBody(conn)
    } finally {
      conn.disconnect()
    }
  }

  private fun executeJsonRequest(
    method: String,
    url: String,
    accessToken: String,
    bodyJson: String,
  ): String {
    val conn = openSecureConnection(url, method, accessToken)
    try {
      val bytes = bodyJson.toByteArray(Charsets.UTF_8)
      conn.doOutput = true
      conn.setFixedLengthStreamingMode(bytes.size)
      conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
      conn.outputStream.use { it.write(bytes) }
      val code = conn.responseCode
      if (code !in 200..299) throw mapHttpError(code, readErrorBody(conn))
      return readBody(conn)
    } finally {
      conn.disconnect()
    }
  }

  private fun openSecureConnection(
    urlString: String,
    method: String,
    accessToken: String,
  ): HttpURLConnection {
    if (!urlString.startsWith("https://www.googleapis.com/")) {
      throw SecurityException("Blocked non-Google-API backup request URL.")
    }
    return (URL(urlString).openConnection() as HttpsURLConnection).apply {
      requestMethod = method
      connectTimeout = 20_000
      readTimeout = 60_000
      instanceFollowRedirects = false
      useCaches = false
      setRequestProperty("Authorization", "Bearer $accessToken")
      setRequestProperty("Accept", "application/json")
    }
  }

  private fun mapHttpError(statusCode: Int, errorBody: String): DriveApiException {
    val reason =
      runCatching {
        val obj = json.parseToJsonElement(errorBody).jsonObject["error"]?.jsonObject
        val firstErr = obj?.get("errors")?.jsonArray?.firstOrNull()?.jsonObject
        firstErr?.get("reason")?.jsonPrimitive?.content.orEmpty()
      }.getOrDefault("")
    return when {
      statusCode == 401 -> DriveApiException.Unauthorized()
      statusCode == 403 && reason.contains("storageQuotaExceeded", ignoreCase = true) ->
        DriveApiException.QuotaExceeded("Your Google Drive storage is full. Free up space on Drive and retry.")
      statusCode == 403 && (reason.contains("rateLimit", ignoreCase = true) || reason.contains("quota", ignoreCase = true)) ->
        DriveApiException.QuotaExceeded("Google Drive API limit reached temporarily. Please wait a minute and retry.")
      statusCode == 403 && (reason.contains("accessNotConfigured", ignoreCase = true)) ->
        DriveApiException.InsufficientPermissions(
          "Google Drive API is not enabled yet for this app's Google Cloud project."
        )
      statusCode == 403 ->
        DriveApiException.InsufficientPermissions()
      statusCode == 404 -> DriveApiException.NotFound()
      statusCode in 500..599 -> DriveApiException.ServerError()
      else -> DriveApiException.ServerError("Google Drive request failed (HTTP $statusCode).")
    }
  }

  private fun readBody(conn: HttpURLConnection): String =
    conn.inputStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

  private fun readErrorBody(conn: HttpURLConnection): String =
    conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

  private fun parseRangeUpperBound(rangeHeader: String?): Long? {
    if (rangeHeader.isNullOrBlank()) return null
    val match = Regex("""bytes=\d+-(\d+)""").find(rangeHeader) ?: return null
    return match.groupValues[1].toLongOrNull()
  }

  private fun parseIso8601(raw: String?): Long {
    if (raw.isNullOrBlank()) return System.currentTimeMillis()
    val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'")
    for (p in patterns) {
      val parsed =
        runCatching {
          SimpleDateFormat(p, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(raw)?.time
        }.getOrNull()
      if (parsed != null) return parsed
    }
    return System.currentTimeMillis()
  }

  private fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")

  companion object {
    private const val DRIVE_API_BASE = "https://www.googleapis.com/drive/v3"
    private const val DRIVE_UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3"
    private const val FOLDER_MIME_TYPE = "application/vnd.google-apps.folder"
    private const val UPLOAD_CHUNK_BYTES = 2 * 1024 * 1024
    private const val MAX_CHUNK_RETRIES = 3
  }
}
