package com.vita.healthtracker.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.vita.healthtracker.BuildConfig
import com.vita.healthtracker.data.local.VitaDatabase
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream

sealed interface BackupImportResult {
    data class Success(val envelope: BackupEnvelope) : BackupImportResult
    data object PassphraseRequired : BackupImportResult
    data object WrongPassphrase : BackupImportResult
    data object FileTooLarge : BackupImportResult
    data object InvalidFormat : BackupImportResult
    data class IoError(val message: String) : BackupImportResult
}

@OptIn(ExperimentalSerializationApi::class)
class BackupManager(
    private val context: Context,
    private val db: VitaDatabase,
) {
    private val json = Json {
        prettyPrint = false
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    /**
     * Exports all local health tables to [uri] via SAF using `"wt"` truncate mode.
     * When [passphrase] is non-null and non-empty, wraps the backup in an AES-256-GCM
     * `vita-encrypted-v1` envelope; otherwise streams compact plaintext JSON.
     */
    suspend fun exportToUri(uri: Uri, passphrase: String? = null): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val envelope = BackupEnvelope(
                appVersion = BuildConfig.VERSION_NAME,
                exportedAtEpochMs = System.currentTimeMillis(),
                daily = db.dailyHealthDao().all(),
                sleep = db.sleepDao().all(),
                heartRate = db.heartRateDao().all(),
                exercise = db.exerciseDao().all(),
                bodyBattery = db.bodyBatteryDao().all(),
                garminRaw = db.garminRawDao().all(),
                cycle = db.cycleDao().all(),
                moods = db.moodDao().all(),
                customMoods = db.customMoodDao().all(),
                habits = db.habitDao().allHabits(),
                habitCheckIns = db.habitDao().allCheckIns(),
                weather = db.weatherDao().all(),
                syncMarkers = db.syncMarkerDao().all(),
            )
            val rawOut = context.contentResolver.openOutputStream(uri, "wt")
                ?: error("cannot open output stream")
            BufferedOutputStream(rawOut, STREAM_BUFFER_BYTES).use { out ->
                if (passphrase.isNullOrEmpty()) {
                    json.encodeToStream(BackupEnvelope.serializer(), envelope, out)
                } else {
                    val plainOut = ByteArrayOutputStream()
                    json.encodeToStream(BackupEnvelope.serializer(), envelope, plainOut)
                    val encrypted = BackupCrypto.encrypt(plainOut.toByteArray(), passphrase)
                    json.encodeToStream(EncryptedBackupEnvelope.serializer(), encrypted, out)
                }
                out.flush()
            }
            true
        }.getOrElse { false }
    }

    /** Inspects the leading bytes of [uri] without loading the whole file to check if it is encrypted. */
    suspend fun isEncryptedBackup(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val prefix = readUpTo(input, HEADER_PEEK_BYTES)
                BackupCrypto.looksEncrypted(prefix)
            } ?: false
        }.getOrDefault(false)
    }

    /**
     * Imports a plaintext or encrypted backup from [uri] inside a single Room transaction.
     * Returns the parsed [BackupEnvelope] on success or null on error (wrong/missing passphrase,
     * oversized file, or malformed JSON).
     */
    suspend fun importFromUri(uri: Uri, passphrase: String? = null): BackupEnvelope? =
        (importFromUriDetailed(uri, passphrase) as? BackupImportResult.Success)?.envelope

    /**
     * Detailed variant of [importFromUri] that distinguishes missing/wrong passphrase,
     * file size cap violations, malformed JSON, and I/O errors for Wave 2 UI feedback.
     */
    suspend fun importFromUriDetailed(uri: Uri, passphrase: String? = null): BackupImportResult =
        withContext(Dispatchers.IO) {
            try {
                val rawIn = context.contentResolver.openInputStream(uri)
                    ?: return@withContext BackupImportResult.IoError("Cannot open backup file")
                val envelope = rawIn.use { stream ->
                    val bounded = BoundedInputStream(stream, MAX_BACKUP_BYTES)
                    val buffered = BufferedInputStream(bounded, HEADER_PEEK_BYTES * 2)
                    buffered.mark(HEADER_PEEK_BYTES)
                    val prefix = readUpTo(buffered, HEADER_PEEK_BYTES)
                    buffered.reset()

                    if (BackupCrypto.looksEncrypted(prefix)) {
                        if (passphrase.isNullOrEmpty()) {
                            return@withContext BackupImportResult.PassphraseRequired
                        }
                        val encrypted = json.decodeFromStream(EncryptedBackupEnvelope.serializer(), buffered)
                        val plaintext = BackupCrypto.decrypt(encrypted, passphrase)
                        if (plaintext.size.toLong() > MAX_BACKUP_BYTES) {
                            throw BackupTooLargeException()
                        }
                        json.decodeFromStream(BackupEnvelope.serializer(), ByteArrayInputStream(plaintext))
                    } else {
                        json.decodeFromStream(BackupEnvelope.serializer(), buffered)
                    }
                }

                persistEnvelopeTransactionally(envelope)
                BackupImportResult.Success(envelope)
            } catch (_: BackupTooLargeException) {
                BackupImportResult.FileTooLarge
            } catch (_: BackupCrypto.WrongPassphraseException) {
                BackupImportResult.WrongPassphrase
            } catch (_: BackupCrypto.InvalidBackupFormatException) {
                BackupImportResult.InvalidFormat
            } catch (_: SerializationException) {
                BackupImportResult.InvalidFormat
            } catch (_: IllegalArgumentException) {
                BackupImportResult.InvalidFormat
            } catch (e: IOException) {
                BackupImportResult.IoError(e.message ?: "Backup I/O error")
            } catch (e: Exception) {
                BackupImportResult.IoError(e.message ?: "Backup import failed")
            }
        }

    private suspend fun persistEnvelopeTransactionally(envelope: BackupEnvelope) {
        db.withTransaction {
            if (envelope.daily.isNotEmpty()) db.dailyHealthDao().upsertAll(envelope.daily)
            if (envelope.sleep.isNotEmpty()) db.sleepDao().upsertAll(envelope.sleep)
            if (envelope.heartRate.isNotEmpty()) db.heartRateDao().upsertAll(envelope.heartRate)
            if (envelope.exercise.isNotEmpty()) db.exerciseDao().upsertAll(envelope.exercise)
            if (envelope.bodyBattery.isNotEmpty()) db.bodyBatteryDao().upsertAll(envelope.bodyBattery)
            if (envelope.garminRaw.isNotEmpty()) db.garminRawDao().upsertAll(envelope.garminRaw)
            if (envelope.cycle.isNotEmpty()) db.cycleDao().upsertAll(envelope.cycle)
            // Legacy backups stored one mood entry per day without id/recordedAtEpochMs.
            if (envelope.moods.isNotEmpty()) {
                val normalized = envelope.moods.mapIndexed { index, mood ->
                    if (mood.id.isNotBlank() && mood.recordedAtEpochMs > 0L) {
                        mood
                    } else {
                        mood.copy(
                            id = mood.id.ifBlank { "${mood.date}#$index" },
                            recordedAtEpochMs = mood.recordedAtEpochMs.takeIf { it > 0L }
                                ?: mood.updatedAtEpochMs,
                        )
                    }
                }
                db.moodDao().upsertAll(normalized)
            }
            if (envelope.customMoods.isNotEmpty()) db.customMoodDao().upsertAll(envelope.customMoods)
            if (envelope.habits.isNotEmpty()) db.habitDao().upsertHabits(envelope.habits)
            if (envelope.habitCheckIns.isNotEmpty()) db.habitDao().upsertCheckIns(envelope.habitCheckIns)
            if (envelope.weather.isNotEmpty()) db.weatherDao().upsertAll(envelope.weather)
            envelope.syncMarkers.forEach { db.syncMarkerDao().upsert(it) }
        }
    }

    private fun readUpTo(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream(maxBytes.coerceAtMost(4096))
        val buffer = ByteArray(1024)
        var remaining = maxBytes
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (read <= 0) break
            out.write(buffer, 0, read)
            remaining -= read
        }
        return out.toByteArray()
    }

    private class BackupTooLargeException : IOException("Backup file exceeds maximum allowed size")

    private class BoundedInputStream(
        input: InputStream,
        private val maxBytes: Long,
    ) : FilterInputStream(input) {
        private var bytesRead: Long = 0L

        override fun read(): Int {
            val b = super.read()
            if (b != -1) {
                bytesRead++
                if (bytesRead > maxBytes) throw BackupTooLargeException()
            }
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = super.read(b, off, len)
            if (count > 0) {
                bytesRead += count
                if (bytesRead > maxBytes) throw BackupTooLargeException()
            }
            return count
        }
    }

    companion object {
        const val MAX_BACKUP_BYTES = 100L * 1024L * 1024L
        private const val HEADER_PEEK_BYTES = 4096
        private const val STREAM_BUFFER_BYTES = 64 * 1024
    }
}
