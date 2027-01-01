package com.ahmet.canlitv.data

import com.ahmet.canlitv.model.ChannelStatus
import com.ahmet.canlitv.model.CheckRecord
import java.io.File

/** Denetim sonuçları: her satır kimlik, durum, zaman, anahtar, açıklama (sekmeyle ayrılmış). */
class StatusStore(private val file: File) {

    fun load(): Map<String, CheckRecord> =
        runCatching { file.readLines() }.getOrDefault(emptyList()).mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size != 5) return@mapNotNull null
            val status = ChannelStatus.entries.firstOrNull { it.name == parts[1] } ?: return@mapNotNull null
            val time = parts[2].toLongOrNull() ?: return@mapNotNull null
            parts[0] to CheckRecord(status, time, parts[4], parts[3])
        }.toMap()

    /** Yazma hatası uygulamayı durdurmaz. */
    fun save(records: Map<String, CheckRecord>) {
        runCatching {
            file.parentFile?.mkdirs()
            val temp = File(file.path + ".tmp")
            temp.writeText(
                records.entries.joinToString("\n") { (id, r) ->
                    listOf(id, r.status.name, r.checkedAt, r.key, r.detail.replace(Regex("[\t\r\n]"), " "))
                        .joinToString("\t")
                },
            )
            if (!temp.renameTo(file)) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            }
        }
    }
}
