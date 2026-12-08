package com.example.photoselect.data.exif

import android.content.Context
import android.net.Uri
import android.system.Os
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * JPEG ファイル等の EXIF / XMP メタデータ（Rating等）の書き込み・更新を行う専用クラス
 */
object XmpWriter {

    private val XMP_HEADER = "http://ns.adobe.com/xap/1.0/\u0000".toByteArray(Charsets.UTF_8)
    private val EXIF_HEADER = "Exif\u0000\u0000".toByteArray(Charsets.UTF_8)

    /**
     * 指定された [Uri] の EXIF/XMP メタデータ Rating を更新します。
     * 一時ファイルを使用したアトミックな書き込みと fsync フラッシュにより、
     * SD カード抜き出し時などの書き込み未反映および 0KB 化を防止します。
     *
     * @param context [Context]
     * @param uri 対象の [Uri]
     * @param rating 書き換える [rating]
     * @return 成功した場合は true、失敗した場合は false
     */
    fun writeRatingToUri(context: Context, uri: Uri, rating: Int): Boolean {
        return try {
            val scheme = uri.scheme
            val path = uri.path
            if (scheme == "file" && path != null) {
                return writeRatingToFile(File(path), rating)
            } else if (path != null && File(path).exists()) {
                return writeRatingToFile(File(path), rating)
            } else {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    val updatedBytes = updateRatingInJpegBytes(bytes, rating)
                    if (updatedBytes != null && updatedBytes.isNotEmpty()) {
                        val tempFile = File(context.cacheDir, "temp_rating_${System.currentTimeMillis()}.jpg")
                        try {
                            FileOutputStream(tempFile).use { fos ->
                                fos.write(updatedBytes)
                                fos.flush()
                                try { fos.fd.sync() } catch (_: Exception) {}
                            }
                            if (tempFile.length() > 0) {
                                val success = context.contentResolver.openOutputStream(uri, "w")?.use { os ->
                                    tempFile.inputStream().use { isStream ->
                                        isStream.copyTo(os)
                                    }
                                    os.flush()
                                    if (os is FileOutputStream) {
                                        try { os.fd.sync() } catch (_: Exception) {}
                                    }
                                    true
                                } ?: false

                                if (success) {
                                    try {
                                        context.contentResolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                                            try {
                                                pfd.fileDescriptor.sync()
                                            } catch (_: Exception) {
                                                Os.fsync(pfd.fileDescriptor)
                                            }
                                        }
                                    } catch (_: Exception) {}
                                    return true
                                }
                            }
                        } finally {
                            if (tempFile.exists()) tempFile.delete()
                        }
                    }
                }
                // フォールバック: Jpeg 構造の解析に失敗した場合、ExifInterface を使用
                context.contentResolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                    val exif = ExifInterface(pfd.fileDescriptor)
                    val existingXmp = exif.getAttribute(ExifInterface.TAG_XMP)
                    val newXmp = updateOrCreateXmpXml(existingXmp, rating)
                    exif.setAttribute(ExifInterface.TAG_XMP, newXmp)
                    exif.saveAttributes()
                    try {
                        pfd.fileDescriptor.sync()
                    } catch (_: Exception) {}
                    return true
                } ?: false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * [File] の EXIF/XMP メタデータ Rating を更新します。
     * アトミックなファイル置換と fsync による物理ストレージ同期を行います。
     *
     * @param file 対象の [File]
     * @param rating 書き換える [rating]
     * @return 成功した場合は true、失敗した場合は false
     */
    fun writeRatingToFile(file: File, rating: Int): Boolean {
        return try {
            val bytes = file.readBytes()
            val updatedBytes = updateRatingInJpegBytes(bytes, rating)
            if (updatedBytes != null && updatedBytes.isNotEmpty()) {
                val parentDir = file.parentFile ?: return false
                val tempFile = File(parentDir, "${file.name}.tmp_${System.currentTimeMillis()}")
                try {
                    FileOutputStream(tempFile).use { fos ->
                        fos.write(updatedBytes)
                        fos.flush()
                        try { fos.fd.sync() } catch (_: Exception) {}
                    }
                    if (tempFile.length() > 0) {
                        val destFile = if (tempFile.renameTo(file)) {
                            file
                        } else {
                            FileOutputStream(file).use { fos ->
                                tempFile.inputStream().use { it.copyTo(fos) }
                                fos.flush()
                                try { fos.fd.sync() } catch (_: Exception) {}
                            }
                            tempFile.delete()
                            file
                        }
                        try {
                            FileOutputStream(destFile, true).use { fos ->
                                fos.fd.sync()
                            }
                        } catch (_: Exception) {}
                        return true
                    } else {
                        tempFile.delete()
                        return false
                    }
                } catch (e: Exception) {
                    if (tempFile.exists()) tempFile.delete()
                    throw e
                }
            } else {
                val exif = ExifInterface(file)
                val existingXmp = exif.getAttribute(ExifInterface.TAG_XMP)
                val newXmp = updateOrCreateXmpXml(existingXmp, rating)
                exif.setAttribute(ExifInterface.TAG_XMP, newXmp)
                exif.saveAttributes()
                try {
                    FileOutputStream(file, true).use { fos ->
                        fos.fd.sync()
                    }
                } catch (_: Exception) {}
                return true
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }

    private fun updateRatingInJpegBytes(jpegBytes: ByteArray, rating: Int): ByteArray? {
        if (jpegBytes.size < 4 || (jpegBytes[0].toInt() and 0xFF) != 0xFF || (jpegBytes[1].toInt() and 0xFF) != 0xD8) {
            return null
        }

        var offset = 2
        var existingXmpStart = -1
        var existingXmpEnd = -1
        var existingXmpString: String? = null
        var insertPosition = -1

        while (offset < jpegBytes.size - 2) {
            while (offset < jpegBytes.size && (jpegBytes[offset].toInt() and 0xFF) == 0xFF) {
                offset++
            }
            if (offset >= jpegBytes.size) break

            val marker = jpegBytes[offset].toInt() and 0xFF
            offset++

            if (marker == 0xD8) continue

            if (marker == 0xDA || marker == 0xD9) {
                if (insertPosition == -1) insertPosition = offset - 2
                break
            }

            if (offset + 2 > jpegBytes.size) break
            val length = ((jpegBytes[offset].toInt() and 0xFF) shl 8) or (jpegBytes[offset + 1].toInt() and 0xFF)
            val segmentStart = offset - 2
            val segmentEnd = offset + length

            if (segmentEnd > jpegBytes.size || length < 2) break

            val payloadStart = offset + 2

            if (marker == 0xE1) {
                if (isHeaderMatch(jpegBytes, payloadStart, XMP_HEADER)) {
                    existingXmpStart = segmentStart
                    existingXmpEnd = segmentEnd
                    val xmpXmlStart = payloadStart + XMP_HEADER.size
                    val xmpXmlLength = segmentEnd - xmpXmlStart
                    if (xmpXmlLength > 0 && xmpXmlStart + xmpXmlLength <= jpegBytes.size) {
                        existingXmpString = String(jpegBytes, xmpXmlStart, xmpXmlLength, Charsets.UTF_8)
                    }
                } else if (isHeaderMatch(jpegBytes, payloadStart, EXIF_HEADER)) {
                    insertPosition = segmentEnd
                }
            } else if (insertPosition == -1 && (marker and 0xF0) == 0xE0) {
                insertPosition = segmentEnd
            }

            offset = segmentEnd
        }

        if (insertPosition == -1) {
            insertPosition = 2
        }

        val updatedXmlString = updateOrCreateXmpXml(existingXmpString, rating)
        val updatedXmlBytes = updatedXmlString.toByteArray(Charsets.UTF_8)

        val newXmpSegmentLength = 2 + XMP_HEADER.size + updatedXmlBytes.size
        val newXmpSegment = ByteArray(2 + newXmpSegmentLength)
        newXmpSegment[0] = 0xFF.toByte()
        newXmpSegment[1] = 0xE1.toByte()
        newXmpSegment[2] = ((newXmpSegmentLength shr 8) and 0xFF).toByte()
        newXmpSegment[3] = (newXmpSegmentLength and 0xFF).toByte()
        System.arraycopy(XMP_HEADER, 0, newXmpSegment, 4, XMP_HEADER.size)
        System.arraycopy(updatedXmlBytes, 0, newXmpSegment, 4 + XMP_HEADER.size, updatedXmlBytes.size)

        val baos = ByteArrayOutputStream(jpegBytes.size + newXmpSegment.size)

        if (existingXmpStart != -1 && existingXmpEnd != -1) {
            baos.write(jpegBytes, 0, existingXmpStart)
            baos.write(newXmpSegment)
            baos.write(jpegBytes, existingXmpEnd, jpegBytes.size - existingXmpEnd)
        } else {
            baos.write(jpegBytes, 0, insertPosition)
            baos.write(newXmpSegment)
            baos.write(jpegBytes, insertPosition, jpegBytes.size - insertPosition)
        }

        return baos.toByteArray()
    }

    private fun isHeaderMatch(bytes: ByteArray, offset: Int, header: ByteArray): Boolean {
        if (offset + header.size > bytes.size) return false
        for (i in header.indices) {
            if (bytes[offset + i] != header[i]) return false
        }
        return true
    }

    private fun updateOrCreateXmpXml(existingXmp: String?, rating: Int): String {
        val bom = "\uFEFF"
        val defaultXmp = """<?xpacket begin='$bom' id='W5M0MpCehiHzreSzNTczkc9d'?><x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"><rdf:Description rdf:about="" xmlns:xmp="http://ns.adobe.com/xap/1.0/"><xmp:Rating>$rating</xmp:Rating></rdf:Description></rdf:RDF></x:xmpmeta><?xpacket end='w'?>"""

        if (existingXmp.isNullOrBlank()) {
            return defaultXmp
        }

        val attrRegex = Regex("""xmp:Rating\s*=\s*["'](-?\d+)["']""")
        val elemRegex = Regex("""<xmp:Rating\s*>\s*(-?\d+)\s*</xmp:Rating>""")

        val hasAttr = attrRegex.containsMatchIn(existingXmp)
        val hasElem = elemRegex.containsMatchIn(existingXmp)

        var updatedXmp = existingXmp

        if (hasAttr || hasElem) {
            if (hasAttr) {
                updatedXmp = attrRegex.replace(updatedXmp, """xmp:Rating="$rating"""")
            }
            if (hasElem) {
                updatedXmp = elemRegex.replace(updatedXmp, "<xmp:Rating>$rating</xmp:Rating>")
            }
        } else if (updatedXmp.contains("</rdf:Description>")) {
            if (!updatedXmp.contains("xmlns:xmp")) {
                updatedXmp = updatedXmp.replace("<rdf:Description", """<rdf:Description xmlns:xmp="http://ns.adobe.com/xap/1.0/"""")
            }
            updatedXmp = updatedXmp.replace("</rdf:Description>", "<xmp:Rating>$rating</xmp:Rating></rdf:Description>")
        } else if (updatedXmp.contains("<rdf:Description") && updatedXmp.contains("/>")) {
            if (!updatedXmp.contains("xmlns:xmp")) {
                updatedXmp = updatedXmp.replace("<rdf:Description", """<rdf:Description xmlns:xmp="http://ns.adobe.com/xap/1.0/"""")
            }
            val index = updatedXmp.indexOf("/>")
            if (index != -1) {
                updatedXmp = updatedXmp.substring(0, index) + "><xmp:Rating>$rating</xmp:Rating></rdf:Description>" + updatedXmp.substring(index + 2)
            }
        } else {
            updatedXmp = defaultXmp
        }

        if (!updatedXmp.contains("begin='$bom'") && !updatedXmp.contains("begin=\"$bom\"")) {
            updatedXmp = Regex("""begin=["'][^"']*["']""").replace(updatedXmp, """begin='$bom'""")
        }

        return updatedXmp
    }
}
