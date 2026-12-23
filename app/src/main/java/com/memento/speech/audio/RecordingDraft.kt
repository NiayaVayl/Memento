package com.memento.speech.audio

import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Only files with a pending marker are eligible for recovery. Never import arbitrary orphan WAVs. */
class RecordingDraft private constructor(
    val file: File,
    val createdAt: Long,
    val language: String,
) {
    private val marker = File(file.parentFile, file.name + ".pending")

    /** Keep the marker until the corresponding Room transaction has succeeded. */
    fun complete() {
        marker.delete()
        release()
    }

    fun release() {
        active.remove(file.absolutePath)
    }

    companion object {
        private val active = ConcurrentHashMap.newKeySet<String>()
        private val pattern = Regex("""recording_([0-9]{13})_(auto|zh|en)_([0-9a-f-]{36})\.wav\.pending""")

        fun begin(directory: File, language: String): RecordingDraft {
            check(directory.isDirectory || directory.mkdirs() || directory.isDirectory)
            val now = System.currentTimeMillis()
            val file = File(directory, "recording_${now}_${language}_${UUID.randomUUID()}.wav")
            val draft = RecordingDraft(file, now, language)
            check(active.add(file.absolutePath))
            try {
                check(draft.marker.createNewFile())
                return draft
            } catch (error: Exception) {
                draft.release()
                throw error
            }
        }

        fun pending(directory: File): List<RecordingDraft> {
            val root = directory.canonicalFile
            return directory.listFiles().orEmpty().mapNotNull { marker ->
                val match = pattern.matchEntire(marker.name) ?: return@mapNotNull null
                val file = File(directory, marker.name.removeSuffix(".pending"))
                if (file.absolutePath in active || !marker.isFile) return@mapNotNull null
                if (file.canonicalFile != File(root, file.name) ||
                    marker.canonicalFile != File(root, marker.name)
                ) return@mapNotNull null
                RecordingDraft(file, match.groupValues[1].toLong(), match.groupValues[2])
            }.sortedBy { it.createdAt }
        }
    }
}
