package com.sentinel.intruderguard.data.security

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class EvidenceFileStore(
    private val evidenceDirectory: File,
    private val cipher: EvidenceCipher
) {
    constructor(context: Context, cipher: EvidenceCipher) : this(
        evidenceDirectory = File(context.filesDir, EVIDENCE_DIR_NAME),
        cipher = cipher
    )

    suspend fun saveEncryptedPhoto(incidentId: String, jpegBytes: ByteArray): String =
        withContext(Dispatchers.IO) {
            if (!evidenceDirectory.exists()) {
                evidenceDirectory.mkdirs()
            }
            val safeName = incidentId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val targetFile = File(evidenceDirectory, "$safeName.enc")
            val encryptedBytes = cipher.encrypt(jpegBytes)
            targetFile.writeBytes(encryptedBytes)
            targetFile.absolutePath
        }

    suspend fun readDecryptedPhoto(filePath: String): ByteArray? =
        withContext(Dispatchers.IO) {
            val file = File(filePath)
            val canonicalBase = evidenceDirectory.canonicalPath
            val canonicalTarget = file.canonicalPath
            if (!canonicalTarget.startsWith(canonicalBase) || !file.exists()) {
                return@withContext null
            }
            runCatching {
                cipher.decrypt(file.readBytes())
            }.getOrNull()
        }

    suspend fun deleteEvidenceFile(filePath: String?): Boolean =
        withContext(Dispatchers.IO) {
            if (filePath.isNullOrBlank()) return@withContext false
            val file = File(filePath)
            val canonicalBase = evidenceDirectory.canonicalPath
            if (!file.canonicalPath.startsWith(canonicalBase)) return@withContext false
            if (file.exists()) file.delete() else false
        }

    suspend fun clearAllEvidence() = withContext(Dispatchers.IO) {
        if (evidenceDirectory.exists()) {
            evidenceDirectory.listFiles()?.forEach { it.delete() }
        }
    }

    companion object {
        private const val EVIDENCE_DIR_NAME = "evidence"
    }
}
