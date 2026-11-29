package com.example.core.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.model.AuthConfig
import com.example.core.model.AuthType
import com.example.core.model.BodyType
import com.example.core.model.KeyValueEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        CollectionEntity::class,
        SavedRequestEntity::class,
        RequestHistoryEntity::class,
        EnvironmentEntity::class,
        EnvVariableEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class ApiDatabase : RoomDatabase() {
    abstract fun apiDao(): ApiDao

    companion object {
        @Volatile
        private var INSTANCE: ApiDatabase? = null

        fun getInstance(context: Context): ApiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_requests_updatedAt ON saved_requests(updatedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_request_history_executedAt ON request_history(executedAt)")
            }
        }

        private fun buildDatabase(context: Context): ApiDatabase {
            lateinit var database: ApiDatabase
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            database = Room.databaseBuilder(context, ApiDatabase::class.java, "apiclient_db")
                .addMigrations(MIGRATION_1_2)
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            scope.launch {
                                seedInitialWorkspace(database.apiDao())
                            }
                        }
                    },
                )
                .build()
            return database
        }

        private suspend fun seedInitialWorkspace(dao: ApiDao) {
            // Seed Environments
            val prodId = dao.insertEnvironment(EnvironmentEntity(name = "Production"))
            val stagingId = dao.insertEnvironment(EnvironmentEntity(name = "Staging"))
            val localId = dao.insertEnvironment(EnvironmentEntity(name = "Local"))

            dao.insertEnvVariable(EnvVariableEntity(environmentId = prodId, varKey = "base_url", varValue = "https://jsonplaceholder.typicode.com", isSecret = false))
            dao.insertEnvVariable(EnvVariableEntity(environmentId = prodId, varKey = "token", varValue = "sk_live_demo_98f2a1c4", isSecret = true))
            dao.insertEnvVariable(EnvVariableEntity(environmentId = prodId, varKey = "api_version", varValue = "v1", isSecret = false))
            dao.insertEnvVariable(EnvVariableEntity(environmentId = prodId, varKey = "timeout", varValue = "30s", isSecret = false))

            dao.insertEnvVariable(EnvVariableEntity(environmentId = stagingId, varKey = "base_url", varValue = "https://httpbin.org", isSecret = false))
            dao.insertEnvVariable(EnvVariableEntity(environmentId = stagingId, varKey = "token", varValue = "sk_test_staging_42d9e0", isSecret = true))
            dao.insertEnvVariable(EnvVariableEntity(environmentId = stagingId, varKey = "timeout", varValue = "30s", isSecret = false))

            dao.insertEnvVariable(EnvVariableEntity(environmentId = localId, varKey = "base_url", varValue = "http://10.0.2.2:8080", isSecret = false))
            dao.insertEnvVariable(EnvVariableEntity(environmentId = localId, varKey = "token", varValue = "dev_local_token", isSecret = true))
            dao.insertEnvVariable(EnvVariableEntity(environmentId = localId, varKey = "timeout", varValue = "10s", isSecret = false))

            // Seed Collections & Starter Requests (real working public endpoints)
            val jsonPlaceholderCol = dao.insertCollection(
                CollectionEntity(name = "JSONPlaceholder", description = "Free fake REST API for testing & prototyping"),
            )
            val httpBinCol = dao.insertCollection(
                CollectionEntity(name = "HTTPBin Tools", description = "HTTP request & response inspection service"),
            )
            val githubCol = dao.insertCollection(
                CollectionEntity(name = "GitHub Public", description = "Public REST API endpoints without auth"),
            )
            val localDevCol = dao.insertCollection(
                CollectionEntity(name = "Local Dev", description = "Emulator localhost backend routes"),
            )

            val jsonHeaders = EntityJsonCodec.encodeKeyValues(
                listOf(
                    KeyValueEntry(key = "Accept", value = "application/json", enabled = true),
                    KeyValueEntry(key = "Content-Type", value = "application/json", enabled = true),
                ),
            )
            val acceptJsonHeader = EntityJsonCodec.encodeKeyValues(
                listOf(KeyValueEntry(key = "Accept", value = "application/json", enabled = true)),
            )

            dao.insertSavedRequest(
                SavedRequestEntity(
                    collectionId = jsonPlaceholderCol,
                    name = "List posts",
                    method = "GET",
                    url = "{base_url}/posts",
                    headersJson = acceptJsonHeader,
                    paramsJson = EntityJsonCodec.encodeKeyValues(
                        listOf(KeyValueEntry(key = "_limit", value = "5", enabled = true)),
                    ),
                ),
            )
            dao.insertSavedRequest(
                SavedRequestEntity(
                    collectionId = jsonPlaceholderCol,
                    name = "Create post",
                    method = "POST",
                    url = "{base_url}/posts",
                    headersJson = jsonHeaders,
                    bodyType = BodyType.JSON.name,
                    rawBody = "{\n  \"title\": \"ApiClient Launch\",\n  \"body\": \"Testing POST request from Android\",\n  \"userId\": 1\n}",
                ),
            )
            dao.insertSavedRequest(
                SavedRequestEntity(
                    collectionId = jsonPlaceholderCol,
                    name = "Update post #1",
                    method = "PUT",
                    url = "{base_url}/posts/1",
                    headersJson = jsonHeaders,
                    bodyType = BodyType.JSON.name,
                    rawBody = "{\n  \"id\": 1,\n  \"title\": \"Updated Title\",\n  \"body\": \"Edited payload\",\n  \"userId\": 1\n}",
                ),
            )
            dao.insertSavedRequest(
                SavedRequestEntity(
                    collectionId = jsonPlaceholderCol,
                    name = "Delete post #1",
                    method = "DELETE",
                    url = "{base_url}/posts/1",
                    headersJson = acceptJsonHeader,
                ),
            )

            dao.insertSavedRequest(
                SavedRequestEntity(
                    collectionId = httpBinCol,
                    name = "Echo POST JSON",
                    method = "POST",
                    url = "https://httpbin.org/post",
                    headersJson = jsonHeaders,
                    bodyType = BodyType.JSON.name,
                    rawBody = "{\n  \"amount\": 4200,\n  \"currency\": \"usd\",\n  \"customer\": \"cus_88\"\n}",
                ),
            )
            dao.insertSavedRequest(
                SavedRequestEntity(
                    collectionId = httpBinCol,
                    name = "Bearer token test",
                    method = "GET",
                    url = "https://httpbin.org/bearer",
                    headersJson = acceptJsonHeader,
                    authJson = EntityJsonCodec.encodeAuth(
                        AuthConfig(type = AuthType.BEARER, bearerToken = "{token}"),
                    ),
                ),
            )
            dao.insertSavedRequest(
                SavedRequestEntity(
                    collectionId = httpBinCol,
                    name = "Rate limit 429",
                    method = "GET",
                    url = "https://httpbin.org/status/429",
                    headersJson = acceptJsonHeader,
                ),
            )

            dao.insertSavedRequest(
                SavedRequestEntity(
                    collectionId = githubCol,
                    name = "Get octocat profile",
                    method = "GET",
                    url = "https://api.github.com/users/octocat",
                    headersJson = acceptJsonHeader,
                ),
            )
            dao.insertSavedRequest(
                SavedRequestEntity(
                    collectionId = githubCol,
                    name = "Octocat repos",
                    method = "GET",
                    url = "https://api.github.com/users/octocat/repos",
                    headersJson = acceptJsonHeader,
                    paramsJson = EntityJsonCodec.encodeKeyValues(
                        listOf(KeyValueEntry(key = "per_page", value = "5", enabled = true)),
                    ),
                ),
            )

            dao.insertSavedRequest(
                SavedRequestEntity(
                    collectionId = localDevCol,
                    name = "Local health check",
                    method = "GET",
                    url = "http://10.0.2.2:8080/health",
                    headersJson = acceptJsonHeader,
                ),
            )
            dao.insertSavedRequest(
                SavedRequestEntity(
                    collectionId = localDevCol,
                    name = "Local auth login",
                    method = "POST",
                    url = "http://10.0.2.2:8080/auth/login",
                    headersJson = jsonHeaders,
                    bodyType = BodyType.JSON.name,
                    rawBody = "{\n  \"email\": \"dev@example.com\",\n  \"password\": \"secret\"\n}",
                ),
            )

            // Seed Recent History
            val now = System.currentTimeMillis()
            dao.insertHistory(
                RequestHistoryEntity(
                    name = "List posts",
                    method = "GET",
                    url = "{base_url}/posts",
                    displayPath = "/posts",
                    statusCode = 200,
                    durationMs = 142,
                    sizeBytes = 2480,
                    responseBody = "[\n  {\n    \"userId\": 1,\n    \"id\": 1,\n    \"title\": \"ApiClient ready\"\n  }\n]",
                    responseHeadersJson = EntityJsonCodec.encodeKeyValues(
                        listOf(KeyValueEntry(key = "content-type", value = "application/json; charset=utf-8")),
                    ),
                    requestHeadersJson = acceptJsonHeader,
                    requestParamsJson = "[]",
                    requestBodyType = BodyType.NONE.name,
                    requestRawBody = "",
                    requestAuthJson = "{}",
                    executedAt = now - 60_000,
                ),
            )
            dao.insertHistory(
                RequestHistoryEntity(
                    name = "Create post",
                    method = "POST",
                    url = "{base_url}/posts",
                    displayPath = "/posts",
                    statusCode = 201,
                    durationMs = 214,
                    sizeBytes = 1433,
                    responseBody = "{\n  \"id\": 101,\n  \"title\": \"ApiClient Launch\",\n  \"body\": \"Testing POST request from Android\",\n  \"userId\": 1\n}",
                    responseHeadersJson = EntityJsonCodec.encodeKeyValues(
                        listOf(KeyValueEntry(key = "content-type", value = "application/json; charset=utf-8")),
                    ),
                    requestHeadersJson = jsonHeaders,
                    requestParamsJson = "[]",
                    requestBodyType = BodyType.JSON.name,
                    requestRawBody = "{\n  \"title\": \"ApiClient Launch\",\n  \"body\": \"Testing POST request from Android\",\n  \"userId\": 1\n}",
                    requestAuthJson = "{}",
                    executedAt = now - 120_000,
                ),
            )
            dao.insertHistory(
                RequestHistoryEntity(
                    name = "Rate limit 429",
                    method = "GET",
                    url = "https://httpbin.org/status/429",
                    displayPath = "/status/429",
                    statusCode = 429,
                    durationMs = 310,
                    sizeBytes = 0,
                    responseBody = "",
                    responseHeadersJson = "[]",
                    requestHeadersJson = acceptJsonHeader,
                    requestParamsJson = "[]",
                    requestBodyType = BodyType.NONE.name,
                    requestRawBody = "",
                    requestAuthJson = "{}",
                    executedAt = now - 180_000,
                ),
            )
            dao.insertHistory(
                RequestHistoryEntity(
                    name = "Local health check",
                    method = "DELETE",
                    url = "{base_url}/posts/1",
                    displayPath = "/posts/1",
                    statusCode = 200,
                    durationMs = 185,
                    sizeBytes = 2,
                    responseBody = "{}",
                    responseHeadersJson = "[]",
                    requestHeadersJson = acceptJsonHeader,
                    requestParamsJson = "[]",
                    requestBodyType = BodyType.NONE.name,
                    requestRawBody = "",
                    requestAuthJson = "{}",
                    executedAt = now - 240_000,
                ),
            )
        }
    }
}
