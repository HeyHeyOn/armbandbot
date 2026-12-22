package com.heyheyon.armbandbot

import java.io.File

/** Reserve a new numeric timestamp even if two holds share a clock tick or a restored file exists. */
internal fun saveModerationSnapshot(
    directory: File, gallery: String, postNo: String, recordedAt: Long, html: String,
): File {
    var timestamp = recordedAt
    while (true) {
        val file = File(directory, "${gallery}_${postNo}_blocked_$timestamp.html")
        if (file.createNewFile()) {
            try {
                file.writeText(html)
                return file
            } catch (e: Exception) {
                file.delete()
                throw e
            }
        }
        timestamp++
    }
}
