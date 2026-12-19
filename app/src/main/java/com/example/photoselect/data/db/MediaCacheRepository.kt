package com.example.photoselect.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.photoselect.data.model.MediaFile
import com.example.photoselect.data.model.MediaGroup

/**
 * キャッシュ用の簡易メタデータレコード
 */
data class CacheMeta(
    val uri: String,
    val size: Long,
    val lastModified: Long,
    val exifDateTime: Long?,
    val rating: Int
)

/**
 * メディアメタデータの高速キャッシュを担当する SQLiteOpenHelper ベースのデータリポジトリ
 */
class MediaCacheRepository(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "media_cache.db"
        private const val DB_VERSION = 1

        private const val TABLE_NAME = "media_files"
        private const val COL_URI = "uri"
        private const val COL_TREE_URI = "tree_uri"
        private const val COL_NAME = "name"
        private const val COL_BASE_NAME = "base_name"
        private const val COL_EXTENSION = "extension"
        private const val COL_SIZE = "size"
        private const val COL_LAST_MODIFIED = "last_modified"
        private const val COL_EXIF_DATE_TIME = "exif_date_time"
        private const val COL_RATING = "rating"
        private const val COL_IS_VIDEO = "is_video"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTableQuery = """
            CREATE TABLE $TABLE_NAME (
                $COL_URI TEXT PRIMARY KEY,
                $COL_TREE_URI TEXT NOT NULL,
                $COL_NAME TEXT NOT NULL,
                $COL_BASE_NAME TEXT NOT NULL,
                $COL_EXTENSION TEXT NOT NULL,
                $COL_SIZE INTEGER NOT NULL,
                $COL_LAST_MODIFIED INTEGER NOT NULL,
                $COL_EXIF_DATE_TIME INTEGER,
                $COL_RATING INTEGER NOT NULL DEFAULT 0,
                $COL_IS_VIDEO INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent()
        db.execSQL(createTableQuery)

        // インデックスを作成して tree_uri / base_name での高速クエリを保証
        db.execSQL("CREATE INDEX idx_tree_uri ON $TABLE_NAME ($COL_TREE_URI);")
        db.execSQL("CREATE INDEX idx_tree_base ON $TABLE_NAME ($COL_TREE_URI, $COL_BASE_NAME);")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    /**
     * 指定された Tree URI 配下のキャッシュ済みの [MediaGroup] 一覧を読み込みます（所要時間 < 15ms）。
     */
    fun getCachedMediaGroups(
        treeUriStr: String,
        primaryExtensions: Set<String>,
        rawExtensions: Set<String>
    ): List<MediaGroup> {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            null,
            "$COL_TREE_URI = ?",
            arrayOf(treeUriStr),
            null,
            null,
            null
        )

        val filesByBaseName = linkedMapOf<String, MutableList<Pair<MediaFile, Pair<Long?, Int>>>>()

        cursor.use { c ->
            val idxUri = c.getColumnIndexOrThrow(COL_URI)
            val idxName = c.getColumnIndexOrThrow(COL_NAME)
            val idxBaseName = c.getColumnIndexOrThrow(COL_BASE_NAME)
            val idxExt = c.getColumnIndexOrThrow(COL_EXTENSION)
            val idxSize = c.getColumnIndexOrThrow(COL_SIZE)
            val idxLastMod = c.getColumnIndexOrThrow(COL_LAST_MODIFIED)
            val idxExifDt = c.getColumnIndexOrThrow(COL_EXIF_DATE_TIME)
            val idxRating = c.getColumnIndexOrThrow(COL_RATING)

            while (c.moveToNext()) {
                val uriStr = c.getString(idxUri)
                val name = c.getString(idxName)
                val baseName = c.getString(idxBaseName)
                val ext = c.getString(idxExt)
                val size = c.getLong(idxSize)
                val lastMod = c.getLong(idxLastMod)
                val exifDt = if (c.isNull(idxExifDt)) null else c.getLong(idxExifDt)
                val rating = c.getInt(idxRating)

                val mediaFile = MediaFile(
                    uri = Uri.parse(uriStr),
                    name = name,
                    extension = ext,
                    size = size,
                    lastModified = lastMod,
                    documentFile = null
                )

                filesByBaseName.getOrPut(baseName) { mutableListOf() }
                    .add(mediaFile to (exifDt to rating))
            }
        }

        val result = mutableListOf<MediaGroup>()

        for ((baseName, filePairs) in filesByBaseName) {
            var primary: MediaFile? = null
            var raw: MediaFile? = null
            var video: MediaFile? = null
            val others = mutableListOf<MediaFile>()

            var maxRating = 0
            var exifDateTime: Long? = null

            for ((file, meta) in filePairs) {
                val (exifDt, rating) = meta
                if (rating > maxRating) maxRating = rating
                if (exifDt != null && (exifDateTime == null || exifDt > exifDateTime)) {
                    exifDateTime = exifDt
                }

                val ext = file.extension.uppercase()
                if (primaryExtensions.contains(ext) && primary == null) {
                    primary = file
                } else if (rawExtensions.contains(ext) && raw == null) {
                    raw = file
                } else if (MediaGroup.isVideoExtension(ext) && video == null) {
                    video = file
                } else {
                    others.add(file)
                }
            }

            result.add(
                MediaGroup(
                    baseName = baseName,
                    primaryFile = primary,
                    rawFile = raw,
                    videoFile = video,
                    otherFiles = others,
                    rating = maxRating,
                    exifDateTime = exifDateTime
                )
            )
        }

        return result
    }

    /**
     * 高速な差分比較用の全 URI -> CacheMeta マップを取得します。
     */
    fun getCacheMetaMap(treeUriStr: String): Map<String, CacheMeta> {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            arrayOf(COL_URI, COL_SIZE, COL_LAST_MODIFIED, COL_EXIF_DATE_TIME, COL_RATING),
            "$COL_TREE_URI = ?",
            arrayOf(treeUriStr),
            null,
            null,
            null
        )

        val map = hashMapOf<String, CacheMeta>()
        cursor.use { c ->
            val idxUri = c.getColumnIndexOrThrow(COL_URI)
            val idxSize = c.getColumnIndexOrThrow(COL_SIZE)
            val idxLastMod = c.getColumnIndexOrThrow(COL_LAST_MODIFIED)
            val idxExifDt = c.getColumnIndexOrThrow(COL_EXIF_DATE_TIME)
            val idxRating = c.getColumnIndexOrThrow(COL_RATING)

            while (c.moveToNext()) {
                val uriStr = c.getString(idxUri)
                val size = c.getLong(idxSize)
                val lastMod = c.getLong(idxLastMod)
                val exifDt = if (c.isNull(idxExifDt)) null else c.getLong(idxExifDt)
                val rating = c.getInt(idxRating)

                map[uriStr] = CacheMeta(
                    uri = uriStr,
                    size = size,
                    lastModified = lastMod,
                    exifDateTime = exifDt,
                    rating = rating
                )
            }
        }
        return map
    }

    /**
     * 複数メディアグループをバッチトランザクションでデータベースに一括保存/更新します。
     */
    fun saveMediaGroups(treeUriStr: String, groups: List<MediaGroup>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (group in groups) {
                for (file in group.allFiles) {
                    val uri = file.uri ?: continue
                    val cv = ContentValues().apply {
                        put(COL_URI, uri.toString())
                        put(COL_TREE_URI, treeUriStr)
                        put(COL_NAME, file.name)
                        put(COL_BASE_NAME, group.baseName)
                        put(COL_EXTENSION, file.extension)
                        put(COL_SIZE, file.size)
                        put(COL_LAST_MODIFIED, file.lastModified)
                        if (group.exifDateTime != null) {
                            put(COL_EXIF_DATE_TIME, group.exifDateTime)
                        } else {
                            putNull(COL_EXIF_DATE_TIME)
                        }
                        put(COL_RATING, group.rating)
                        put(COL_IS_VIDEO, if (group.isVideo) 1 else 0)
                    }
                    db.insertWithOnConflict(TABLE_NAME, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * 削除されたファイルの URI をキャッシュから消去します。
     */
    fun deleteByUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (uri in uris) {
                db.delete(TABLE_NAME, "$COL_URI = ?", arrayOf(uri.toString()))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * 特定のグループのレーティングを更新します。
     */
    fun updateGroupRating(treeUriStr: String, baseName: String, rating: Int) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_RATING, rating)
        }
        db.update(
            TABLE_NAME,
            cv,
            "$COL_TREE_URI = ? AND $COL_BASE_NAME = ?",
            arrayOf(treeUriStr, baseName)
        )
    }
}
