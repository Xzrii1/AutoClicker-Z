package com.autoclicker.pro.data

import android.content.Context
import android.net.Uri
import com.autoclicker.pro.domain.ScriptProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ExportPayload(
    val version: Int = 1,
    val profiles: List<ScriptProfile>
)

@Singleton
class ScriptRepository @Inject constructor(
    private val dao: ScriptDao,
    @ApplicationContext private val context: Context
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    fun observeProfiles(): Flow<List<ScriptProfile>> = dao.observeProfiles().map { list ->
        list.map { entity -> entity.toDomain(emptyList()) }
    }

    suspend fun getProfiles(): List<ScriptProfile> = withContext(Dispatchers.IO) {
        dao.getProfiles().map { e -> dao.loadFullProfile(e.id)?.let { (p, a) -> p.toDomain(a) } ?: e.toDomain(emptyList()) }
    }

    suspend fun loadProfile(id: Long): ScriptProfile? = withContext(Dispatchers.IO) {
        dao.loadFullProfile(id)?.let { (p, a) -> p.toDomain(a) }
    }

    suspend fun saveFullProfile(profile: ScriptProfile): Long = withContext(Dispatchers.IO) {
        val clamped = profile.copy(
            globalLoopCount = profile.globalLoopCount.coerceAtLeast(0),
            startDelaySeconds = profile.startDelaySeconds.coerceIn(0, 3600),
            autoStopMinutes = profile.autoStopMinutes.coerceAtLeast(0),
            antiDetect = profile.antiDetect.copy(
                randomDelayMaxMs = profile.antiDetect.randomDelayMaxMs.coerceIn(0L, 10000L),
                randomDurationMaxMs = profile.antiDetect.randomDurationMaxMs.coerceIn(0L, 5000L),
                randomPositionRadiusPx = profile.antiDetect.randomPositionRadiusPx.coerceIn(0, 200)
            ),
            updatedAt = System.currentTimeMillis(),
            actions = profile.actions.mapIndexed { i, a ->
                val endX = if (a.type.name == "CLICK") a.startX else a.endX
                val endY = if (a.type.name == "CLICK") a.startY else a.endY
                a.copy(
                    stepOrder = i + 1,
                    endX = endX,
                    endY = endY,
                    durationMs = a.durationMs.coerceAtLeast(1L),
                    delayAfterMs = a.delayAfterMs.coerceAtLeast(1L),
                    repeatCount = a.repeatCount.coerceAtLeast(1)
                )
            }
        )
        dao.saveFullProfile(clamped.toEntity(), clamped.actions.map { it.toEntity(clamped.id) })
    }

    suspend fun deleteProfile(id: Long) = withContext(Dispatchers.IO) { dao.deleteProfile(id) }

    suspend fun duplicateProfile(id: Long, newName: String): Long? = withContext(Dispatchers.IO) {
        val src = loadProfile(id) ?: return@withContext null
        val copy = src.copy(id = 0L, name = newName, updatedAt = System.currentTimeMillis(), actions = src.actions.map { it.copy(id = 0L, profileId = 0L) })
        saveFullProfile(copy)
    }

    suspend fun renameProfile(id: Long, newName: String): Boolean = withContext(Dispatchers.IO) {
        val src = loadProfile(id) ?: return@withContext false
        saveFullProfile(src.copy(name = newName, updatedAt = System.currentTimeMillis()))
        true
    }

    suspend fun exportProfiles(ids: List<Long>, uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val profiles = ids.mapNotNull { loadProfile(it) }.map { p -> p.copy(actions = p.actions.map { it.copy(id = 0L, profileId = 0L) }) }
            val payload = ExportPayload(version = 1, profiles = profiles)
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json.encodeToString(payload)) }
                ?: error("Tidak bisa membuka file tujuan")
            profiles.size
        }
    }

    suspend fun importProfiles(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Tidak bisa membaca file")
            val payload = json.decodeFromString<ExportPayload>(text)
            var count = 0
            payload.profiles.forEach { p ->
                saveFullProfile(p.copy(id = 0L, updatedAt = System.currentTimeMillis(), actions = p.actions.map { it.copy(id = 0L, profileId = 0L) }))
                count++
            }
            count
        }
    }
}
