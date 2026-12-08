package com.example.photoselect

import com.example.photoselect.data.exif.ExifReader
import com.example.photoselect.data.exif.XmpWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class RealFileExifTest {

    private val minimalJpegBytes = byteArrayOf(
        0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10,
        'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 0x00, 0x01, 0x01, 0x01, 0x00, 0x48,
        0x00, 0x48, 0x00, 0x00, 0xFF.toByte(), 0xDB.toByte(), 0x00, 0x43, 0x00, 0x08, 0x06, 0x06, 0x07, 0x06,
        0x05, 0x08, 0x07, 0x07, 0x07, 0x09, 0x09, 0x08, 0x0A, 0x0C, 0x14, 0x0D, 0x0C, 0x0B, 0x0B, 0x0C,
        0x19, 0x12, 0x13, 0x0F, 0x14, 0x1D, 0x1A, 0x1F, 0x1E, 0x1D, 0x1A, 0x1C, 0x1C, 0x20, 0x24, 0x2E,
        0x27, 0x20, 0x22, 0x2C, 0x23, 0x1C, 0x1C, 0x28, 0x37, 0x29, 0x2C, 0x30, 0x31, 0x34, 0x34, 0x34,
        0x1D, 0x24, 0x39, 0x3D, 0x38, 0x32, 0x3C, 0x2E, 0x33, 0x34, 0x32, 0xFF.toByte(), 0xC0.toByte(), 0x00, 0x0B,
        0x08, 0x00, 0x01, 0x00, 0x01, 0x01, 0x01, 0x11, 0x00, 0xFF.toByte(), 0xC4.toByte(), 0x00, 0x1F, 0x00, 0x00,
        0x01, 0x05, 0x01, 0x01, 0x01, 0x01, 0x01, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B, 0xFF.toByte(), 0xDA.toByte(), 0x00, 0x08,
        0x01, 0x01, 0x00, 0x00, 0x3F, 0x00, 0x7F, 0x00, 0xFF.toByte(), 0xD9.toByte()
    )

    @Test
    fun writeAndReadExifRating() {
        val tempFile = File.createTempFile("test_exif_rating", ".jpg")
        tempFile.writeBytes(minimalJpegBytes)

        try {
            // 1. 初期状態の Rating が 0 であること
            val initialMetadata = ExifReader.readExifFromFile(tempFile)
            assertEquals(0, initialMetadata.rating)

            // 2. Rating 4 を書き込み
            val writeSuccess4 = XmpWriter.writeRatingToFile(tempFile, 4)
            assertTrue(writeSuccess4)

            // 3. 読み込み結果が Rating 4 になること
            val metadata4 = ExifReader.readExifFromFile(tempFile)
            assertEquals(4, metadata4.rating)

            // 4. Rating 5 へ更新
            val writeSuccess5 = XmpWriter.writeRatingToFile(tempFile, 5)
            assertTrue(writeSuccess5)

            // 5. 読み込み結果が Rating 5 になること
            val metadata5 = ExifReader.readExifFromFile(tempFile)
            assertEquals(5, metadata5.rating)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun inspectRealFilesWithExifReader() {
        // テスト用のファイルは src/test/resources に配置することを想定
        // assetsからコピーする場合は、テスト環境に合わせてクラスローダー経由で取得する
        val res = this.javaClass.classLoader

        val file3Stream = res?.getResourceAsStream("test_image_rating3.jpg")
        val file5Stream = res?.getResourceAsStream("test_image_rating5.jpg")

        assumeTrue("Test resources not found, skipping inspection.", file3Stream != null && file5Stream != null)

        val tempFile3 = File.createTempFile("test_r3", ".jpg").apply { writeBytes(file3Stream!!.readBytes()) }
        val tempFile5 = File.createTempFile("test_r5", ".jpg").apply { writeBytes(file5Stream!!.readBytes()) }

        try {
            val metadata = ExifReader.readExifFromFile(tempFile3)
            println("=== File: Rating 3 Sample ===")
            println("ExifReader Rating Value: ${metadata.rating}")
            assertEquals(3, metadata.rating)
        } finally {
            tempFile3.delete()
            tempFile5.delete()
        }
    }
}
