package com.heyheyon.armbandbot

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal const val LEGACY_ACTOR_BOT_ID = "LEGACY"
internal const val CHECKED_POST_SCOPE_INDEX_NAME = "index_checked_posts_scopeId"
internal const val HOLD_HISTORY_UNIQUE_INDEX_NAME =
    "index_hold_history_gallType_gallId_postNum_targetType_targetNo"

@Entity(
    tableName = "checked_posts",
    primaryKeys = ["scopeId", "gallType", "gallId", "postNum"],
    indices = [Index(value = ["scopeId"])],
)
data class CheckedPost(
    val gallType: String,
    val gallId: String,
    val postNum: String,
    val commentCount: Int,
    val checkTime: Long = System.currentTimeMillis(),
    val title: String? = null,
    val author: String? = null,
    val isBlocked: Boolean = false,
    val blockReason: String? = null,
    val snapshotPath: String? = null,
    val creationDate: String? = null,
    val scopeId: String,
)

@Entity(tableName = "block_history")
data class BlockHistory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val gallType: String,
    val gallId: String,
    val postNum: String,
    val targetType: String,
    val targetNo: String = "",
    val targetAuthor: String,
    val targetContent: String,
    val blockReason: String,
    val blockTime: Long = System.currentTimeMillis(),
    val snapshotPath: String? = null,
    val creationDate: String? = null,
    val actorBotId: String = LEGACY_ACTOR_BOT_ID,
    @ColumnInfo(defaultValue = "'LEGACY'") val scopeId: String = LEGACY_ACTOR_BOT_ID
)

@Entity(
    tableName = "hold_history",
    indices = [Index(value = ["gallType", "gallId", "postNum", "targetType", "targetNo"], unique = true)]
)
data class HoldHistory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val gallType: String,
    val gallId: String,
    val postNum: String,
    val targetType: String,
    val targetNo: String,
    val targetAuthor: String,
    val targetContent: String,
    val holdReason: String,
    val holdTime: Long = System.currentTimeMillis(),
    val snapshotPath: String? = null,
    val creationDate: String? = null,
    val actorBotId: String = LEGACY_ACTOR_BOT_ID,
    @ColumnInfo(defaultValue = "'LEGACY'") val scopeId: String = LEGACY_ACTOR_BOT_ID
)

@Dao
interface PostDao {
    @RawQuery
    fun dashboardPosts(query: androidx.sqlite.db.SupportSQLiteQuery): List<CheckedPost>

    @RawQuery
    fun dashboardBlocks(query: androidx.sqlite.db.SupportSQLiteQuery): List<BlockHistory>

    @RawQuery
    fun dashboardHolds(query: androidx.sqlite.db.SupportSQLiteQuery): List<HoldHistory>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertOrUpdate(post: CheckedPost)

    @Transaction
    fun insertOrUpdatePreservingSnapshot(post: CheckedPost) {
        val existing = getPost(post.scopeId, post.gallType, post.gallId, post.postNum)
        insertOrUpdate(mergeCheckedPostPreservingSnapshot(existing, post))
    }

    @Query("SELECT * FROM checked_posts WHERE scopeId = :scopeId AND gallType = :gallType AND gallId = :gallId AND postNum = :postNum LIMIT 1")
    fun getPost(scopeId: String, gallType: String, gallId: String, postNum: String): CheckedPost?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertOrUpdateAll(posts: List<CheckedPost>)

    @Query("SELECT * FROM checked_posts WHERE scopeId = :scopeId")
    fun getPostsForScope(scopeId: String): List<CheckedPost>

    @Query("DELETE FROM checked_posts WHERE scopeId = :scopeId")
    fun deletePostsForScope(scopeId: String)

    @Transaction
    fun replaceScopeBaseline(fromScopeId: String, toScopeId: String) {
        require(fromScopeId.isNotBlank()) { "fromScopeId가 필요합니다." }
        require(toScopeId.isNotBlank()) { "toScopeId가 필요합니다." }
        require(fromScopeId != toScopeId) { "같은 scope로 기준선을 복사할 수 없습니다." }
        val posts = getPostsForScope(fromScopeId).map { post ->
            post.copy(
                scopeId = toScopeId,
                snapshotPath = null,
            )
        }
        deletePostsForScope(toScopeId)
        if (posts.isNotEmpty()) insertOrUpdateAll(posts)
    }

    @Query("SELECT COUNT(*) FROM checked_posts")
    fun getPostCount(): Int

    @Query("SELECT snapshotPath FROM checked_posts WHERE snapshotPath IS NOT NULL UNION SELECT snapshotPath FROM block_history WHERE snapshotPath IS NOT NULL UNION SELECT snapshotPath FROM hold_history WHERE snapshotPath IS NOT NULL")
    fun getAllSnapshotPaths(): List<String>

    @Query("DELETE FROM checked_posts")
    fun clearAllPosts()

    @Query("DELETE FROM checked_posts WHERE scopeId = :scopeId AND gallType = :gallType AND gallId = :gallId AND postNum = :postNum")
    fun deletePost(scopeId: String, gallType: String, gallId: String, postNum: String)

    @Query("SELECT gallId FROM checked_posts UNION SELECT gallId FROM block_history UNION SELECT gallId FROM hold_history")
    fun getGalleries(): List<String>

    @Query("SELECT scopeId FROM checked_posts UNION SELECT scopeId FROM block_history UNION SELECT scopeId FROM hold_history")
    fun getHistoryScopeIds(): List<String>

    @Query("""
        SELECT * FROM checked_posts
        WHERE (:gallId = 'ALL' OR gallId = :gallId)
          AND (:query = '' OR postNum LIKE '%' || :query || '%' OR title LIKE '%' || :query || '%' OR author LIKE '%' || :query || '%')
        ORDER BY checkTime DESC
        LIMIT :limit OFFSET :offset
    """)
    fun getPostsCheckDesc(gallId: String, query: String, limit: Int, offset: Int): List<CheckedPost>

    @Query("""
        SELECT * FROM checked_posts
        WHERE (:gallId = 'ALL' OR gallId = :gallId)
          AND (:query = '' OR postNum LIKE '%' || :query || '%' OR title LIKE '%' || :query || '%' OR author LIKE '%' || :query || '%')
        ORDER BY checkTime ASC
        LIMIT :limit OFFSET :offset
    """)
    fun getPostsCheckAsc(gallId: String, query: String, limit: Int, offset: Int): List<CheckedPost>

    @Query("""
        SELECT * FROM checked_posts
        WHERE (:gallId = 'ALL' OR gallId = :gallId)
          AND (:query = '' OR postNum LIKE '%' || :query || '%' OR title LIKE '%' || :query || '%' OR author LIKE '%' || :query || '%')
        ORDER BY creationDate DESC
        LIMIT :limit OFFSET :offset
    """)
    fun getPostsCreateDesc(gallId: String, query: String, limit: Int, offset: Int): List<CheckedPost>

    @Query("""
        SELECT * FROM checked_posts
        WHERE (:gallId = 'ALL' OR gallId = :gallId)
          AND (:query = '' OR postNum LIKE '%' || :query || '%' OR title LIKE '%' || :query || '%' OR author LIKE '%' || :query || '%')
        ORDER BY creationDate ASC
        LIMIT :limit OFFSET :offset
    """)
    fun getPostsCreateAsc(gallId: String, query: String, limit: Int, offset: Int): List<CheckedPost>

    @Query("SELECT * FROM checked_posts ORDER BY checkTime DESC LIMIT 100")
    fun getRecentPosts(): List<CheckedPost>

    @Query("SELECT * FROM checked_posts")
    fun getAllPostsForBackupMerge(): List<CheckedPost>

    @Query("UPDATE checked_posts SET snapshotPath = :path WHERE scopeId = :scopeId AND gallType = :gallType AND gallId = :gallId AND postNum = :postNum")
    fun updateSnapshotPath(scopeId: String, gallType: String, gallId: String, postNum: String, path: String)

    @Query("""
        UPDATE checked_posts SET snapshotPath = :newPath
        WHERE scopeId = :scopeId AND gallType = :gallType AND gallId = :gallId AND postNum = :postNum
          AND ((snapshotPath IS NULL AND :expectedPath IS NULL) OR snapshotPath = :expectedPath)
    """)
    fun updateSnapshotPathIfUnchanged(
        scopeId: String,
        gallType: String,
        gallId: String,
        postNum: String,
        expectedPath: String?,
        newPath: String
    ): Int

    @Query("UPDATE block_history SET snapshotPath = :path WHERE gallType = :gallType AND gallId = :gallId AND postNum = :postNum")
    fun updateBlockHistorySnapshotPath(gallType: String, gallId: String, postNum: String, path: String)

    @Query("UPDATE block_history SET snapshotPath = :path WHERE id = :id")
    fun updateBlockHistorySnapshotPathById(id: Int, path: String)

    @Query("SELECT id FROM block_history ORDER BY id DESC LIMIT 1")
    fun getLastBlockHistoryId(): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertBlockHistory(history: BlockHistory): Long

    @Query("DELETE FROM block_history")
    fun clearAllBlockHistory()

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertHoldHistory(history: HoldHistory): Long

    @Query("DELETE FROM hold_history")
    fun clearAllHoldHistory()

    @Query("SELECT EXISTS(SELECT 1 FROM hold_history WHERE gallType = :gallType AND gallId = :gallId AND postNum = :postNum AND targetType = :targetType AND targetNo = :targetNo LIMIT 1)")
    fun hasHoldHistory(gallType: String, gallId: String, postNum: String, targetType: String, targetNo: String): Boolean

    @Query("SELECT * FROM block_history WHERE actorBotId = :actorBotId ORDER BY blockTime DESC")
    fun getBlockHistoryForActor(actorBotId: String): List<BlockHistory>

    @Query("SELECT * FROM hold_history WHERE actorBotId = :actorBotId ORDER BY holdTime DESC")
    fun getHoldHistoryForActor(actorBotId: String): List<HoldHistory>

    @Query("SELECT snapshotPath FROM hold_history WHERE gallType = :gallType AND gallId = :gallId AND postNum = :postNum AND snapshotPath IS NOT NULL")
    fun getHoldSnapshotPathsForPost(gallType: String, gallId: String, postNum: String): List<String>

    @Query("DELETE FROM hold_history WHERE gallType = :gallType AND gallId = :gallId AND postNum = :postNum")
    fun deleteHoldHistoryForPost(gallType: String, gallId: String, postNum: String)

    @Query("DELETE FROM hold_history WHERE id = :id")
    fun deleteHoldHistoryById(id: Int)

    @Query("""
        SELECT * FROM hold_history
        WHERE (:type = 'ALL' OR targetType = :type)
          AND (:query = '' OR postNum LIKE '%' || :query || '%' OR targetContent LIKE '%' || :query || '%' OR targetAuthor LIKE '%' || :query || '%')
        ORDER BY holdTime DESC
        LIMIT :limit OFFSET :offset
    """)
    fun getHoldHistoryCheckDesc(type: String, query: String, limit: Int, offset: Int): List<HoldHistory>

    @Query("""
        SELECT * FROM hold_history
        WHERE (:type = 'ALL' OR targetType = :type)
          AND (:query = '' OR postNum LIKE '%' || :query || '%' OR targetContent LIKE '%' || :query || '%' OR targetAuthor LIKE '%' || :query || '%')
        ORDER BY holdTime ASC
        LIMIT :limit OFFSET :offset
    """)
    fun getHoldHistoryCheckAsc(type: String, query: String, limit: Int, offset: Int): List<HoldHistory>

    @Query("""
        SELECT * FROM hold_history
        WHERE (:type = 'ALL' OR targetType = :type)
          AND (:query = '' OR postNum LIKE '%' || :query || '%' OR targetContent LIKE '%' || :query || '%' OR targetAuthor LIKE '%' || :query || '%')
        ORDER BY creationDate DESC
        LIMIT :limit OFFSET :offset
    """)
    fun getHoldHistoryCreateDesc(type: String, query: String, limit: Int, offset: Int): List<HoldHistory>

    @Query("""
        SELECT * FROM hold_history
        WHERE (:type = 'ALL' OR targetType = :type)
          AND (:query = '' OR postNum LIKE '%' || :query || '%' OR targetContent LIKE '%' || :query || '%' OR targetAuthor LIKE '%' || :query || '%')
        ORDER BY creationDate ASC
        LIMIT :limit OFFSET :offset
    """)
    fun getHoldHistoryCreateAsc(type: String, query: String, limit: Int, offset: Int): List<HoldHistory>

    @Query("SELECT snapshotPath FROM block_history WHERE gallType = :gallType AND gallId = :gallId AND postNum = :postNum AND snapshotPath IS NOT NULL")
    fun getBlockSnapshotPathsForPost(gallType: String, gallId: String, postNum: String): List<String>

    @Query("DELETE FROM block_history WHERE gallType = :gallType AND gallId = :gallId AND postNum = :postNum")
    fun deleteBlockHistoryForPost(gallType: String, gallId: String, postNum: String)

    @Query("DELETE FROM block_history WHERE id = :id")
    fun deleteBlockHistoryById(id: Int)

    @Query("""
        SELECT * FROM block_history
        WHERE (:type = 'ALL' OR targetType = :type)
          AND (:query = '' OR postNum LIKE '%' || :query || '%' OR targetContent LIKE '%' || :query || '%' OR targetAuthor LIKE '%' || :query || '%')
        ORDER BY blockTime DESC
        LIMIT :limit OFFSET :offset
    """)
    fun getBlockHistoryCheckDesc(type: String, query: String, limit: Int, offset: Int): List<BlockHistory>

    @Query("""
        SELECT * FROM block_history
        WHERE (:type = 'ALL' OR targetType = :type)
          AND (:query = '' OR postNum LIKE '%' || :query || '%' OR targetContent LIKE '%' || :query || '%' OR targetAuthor LIKE '%' || :query || '%')
        ORDER BY blockTime ASC
        LIMIT :limit OFFSET :offset
    """)
    fun getBlockHistoryCheckAsc(type: String, query: String, limit: Int, offset: Int): List<BlockHistory>

    @Query("""
        SELECT * FROM block_history
        WHERE (:type = 'ALL' OR targetType = :type)
          AND (:query = '' OR postNum LIKE '%' || :query || '%' OR targetContent LIKE '%' || :query || '%' OR targetAuthor LIKE '%' || :query || '%')
        ORDER BY creationDate DESC
        LIMIT :limit OFFSET :offset
    """)
    fun getBlockHistoryCreateDesc(type: String, query: String, limit: Int, offset: Int): List<BlockHistory>

    @Query("""
        SELECT * FROM block_history
        WHERE (:type = 'ALL' OR targetType = :type)
          AND (:query = '' OR postNum LIKE '%' || :query || '%' OR targetContent LIKE '%' || :query || '%' OR targetAuthor LIKE '%' || :query || '%')
        ORDER BY creationDate ASC
        LIMIT :limit OFFSET :offset
    """)
    fun getBlockHistoryCreateAsc(type: String, query: String, limit: Int, offset: Int): List<BlockHistory>

    @Query("""
        SELECT * FROM checked_posts
        WHERE (:gallId = 'ALL' OR gallId = :gallId)
        ORDER BY checkTime DESC
        LIMIT :limit OFFSET :offset
    """)
    fun getPostsDesc(gallId: String, limit: Int, offset: Int): List<CheckedPost>

    @Query("""
        SELECT * FROM checked_posts
        WHERE (:gallId = 'ALL' OR gallId = :gallId)
        ORDER BY checkTime ASC
        LIMIT :limit OFFSET :offset
    """)
    fun getPostsAsc(gallId: String, limit: Int, offset: Int): List<CheckedPost>

    @Query("""
        SELECT * FROM block_history
        WHERE (:type = 'ALL' OR targetType = :type)
        ORDER BY blockTime DESC
        LIMIT :limit OFFSET :offset
    """)
    fun getBlockHistoryDesc(type: String, limit: Int, offset: Int): List<BlockHistory>

    @Query("""
        SELECT * FROM block_history
        WHERE (:type = 'ALL' OR targetType = :type)
        ORDER BY blockTime ASC
        LIMIT :limit OFFSET :offset
    """)
    fun getBlockHistoryAsc(type: String, limit: Int, offset: Int): List<BlockHistory>

    @Query("SELECT * FROM block_history")
    fun getAllBlockHistoryForBackupMerge(): List<BlockHistory>

    @Query("SELECT * FROM hold_history")
    fun getAllHoldHistoryForBackupMerge(): List<HoldHistory>
}

@Database(
    entities = [CheckedPost::class, BlockHistory::class, HoldHistory::class, ModerationActionClaim::class],
    version = 10,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun postDao(): PostDao
    internal abstract fun moderationClaimDao(): ModerationClaimDao

    companion object {
        const val CREATE_HOLD_HISTORY_SQL = """
            CREATE TABLE IF NOT EXISTS `hold_history` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `gallType` TEXT NOT NULL,
                `gallId` TEXT NOT NULL,
                `postNum` TEXT NOT NULL,
                `targetType` TEXT NOT NULL,
                `targetNo` TEXT NOT NULL,
                `targetAuthor` TEXT NOT NULL,
                `targetContent` TEXT NOT NULL,
                `holdReason` TEXT NOT NULL,
                `holdTime` INTEGER NOT NULL,
                `snapshotPath` TEXT,
                `creationDate` TEXT
            )
        """

        const val CREATE_HOLD_HISTORY_INDEX_SQL =
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_hold_history_gallType_gallId_postNum_targetType_targetNo` " +
                "ON `hold_history` (`gallType`, `gallId`, `postNum`, `targetType`, `targetNo`)"

        const val ADD_BLOCK_HISTORY_TARGET_NO_SQL =
            "ALTER TABLE `block_history` ADD COLUMN `targetNo` TEXT NOT NULL DEFAULT ''"

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_HOLD_HISTORY_SQL.trimIndent())
                db.execSQL(CREATE_HOLD_HISTORY_INDEX_SQL)
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(ADD_BLOCK_HISTORY_TARGET_NO_SQL)
            }
        }

        const val CREATE_MODERATION_ACTION_CLAIMS_SQL = """
            CREATE TABLE IF NOT EXISTS `moderation_action_claims` (
                `gallType` TEXT NOT NULL,
                `gallId` TEXT NOT NULL,
                `postNum` TEXT NOT NULL,
                `targetType` TEXT NOT NULL,
                `targetNo` TEXT NOT NULL,
                `actionKind` TEXT NOT NULL,
                `actorBotId` TEXT NOT NULL,
                `ownerToken` TEXT NOT NULL DEFAULT '',
                `status` TEXT NOT NULL,
                `claimedAt` INTEGER NOT NULL,
                `finishedAt` INTEGER,
                PRIMARY KEY(`gallType`, `gallId`, `postNum`, `targetType`, `targetNo`, `actionKind`)
            )
        """

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE `checked_posts_v9` (
                        `gallType` TEXT NOT NULL,
                        `gallId` TEXT NOT NULL,
                        `postNum` TEXT NOT NULL,
                        `commentCount` INTEGER NOT NULL,
                        `checkTime` INTEGER NOT NULL,
                        `title` TEXT,
                        `author` TEXT,
                        `isBlocked` INTEGER NOT NULL,
                        `blockReason` TEXT,
                        `snapshotPath` TEXT,
                        `creationDate` TEXT,
                        `scopeId` TEXT NOT NULL,
                        PRIMARY KEY(`scopeId`, `gallType`, `gallId`, `postNum`)
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO `checked_posts_v9`
                        (`gallType`, `gallId`, `postNum`, `commentCount`, `checkTime`, `title`, `author`,
                         `isBlocked`, `blockReason`, `snapshotPath`, `creationDate`, `scopeId`)
                    SELECT `gallType`, `gallId`, `postNum`, `commentCount`, `checkTime`, `title`, `author`,
                           `isBlocked`, `blockReason`, `snapshotPath`, `creationDate`, '$GLOBAL_SCAN_SCOPE'
                    FROM `checked_posts`
                """.trimIndent())
                db.execSQL("DROP TABLE `checked_posts`")
                db.execSQL("ALTER TABLE `checked_posts_v9` RENAME TO `checked_posts`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `$CHECKED_POST_SCOPE_INDEX_NAME` ON `checked_posts` (`scopeId`)")
                db.execSQL("ALTER TABLE `block_history` ADD COLUMN `actorBotId` TEXT NOT NULL DEFAULT '$LEGACY_ACTOR_BOT_ID'")
                db.execSQL("ALTER TABLE `hold_history` ADD COLUMN `actorBotId` TEXT NOT NULL DEFAULT '$LEGACY_ACTOR_BOT_ID'")
                db.execSQL(CREATE_HOLD_HISTORY_INDEX_SQL)
                db.execSQL(CREATE_MODERATION_ACTION_CLAIMS_SQL.trimIndent())
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // The actor does not identify its historical DB mode. Preserve unknown provenance.
                db.execSQL("ALTER TABLE `block_history` ADD COLUMN `scopeId` TEXT NOT NULL DEFAULT 'LEGACY'")
                db.execSQL("ALTER TABLE `hold_history` ADD COLUMN `scopeId` TEXT NOT NULL DEFAULT 'LEGACY'")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                ensurePreMigrationDatabaseBackup(context, targetVersion = 10)
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "bot_database"
                )
                    .addMigrations(MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}