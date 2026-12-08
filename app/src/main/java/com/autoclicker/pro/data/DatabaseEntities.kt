package com.autoclicker.pro.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.autoclicker.pro.domain.AntiDetectConfig
import com.autoclicker.pro.domain.GestureAction
import com.autoclicker.pro.domain.GestureType
import com.autoclicker.pro.domain.ScriptProfile

@Entity(tableName = "script_profiles")
data class ScriptProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val globalLoopCount: Int = 0,
    val startDelaySeconds: Int = 0,
    val autoStopMinutes: Int = 0,
    val stopOnScreenOff: Boolean = true,
    val stopOnIncomingCall: Boolean = true,
    val stopOnVolumeDown: Boolean = true,
    val antiDetectEnabled: Boolean = false,
    val randomDelayMaxMs: Long = 0L,
    val randomDurationMaxMs: Long = 0L,
    val randomPositionRadiusPx: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "gesture_actions",
    foreignKeys = [
        ForeignKey(
            entity = ScriptProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId"), Index(value = ["profileId", "stepOrder"])]
)
data class GestureActionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val profileId: Long = 0L,
    val stepOrder: Int,
    val type: String,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val durationMs: Long,
    val delayAfterMs: Long,
    val repeatCount: Int = 1
)

fun ScriptProfileEntity.toDomain(actions: List<GestureActionEntity>): ScriptProfile = ScriptProfile(
    id = id,
    name = name,
    globalLoopCount = globalLoopCount,
    startDelaySeconds = startDelaySeconds,
    autoStopMinutes = autoStopMinutes,
    stopOnScreenOff = stopOnScreenOff,
    stopOnIncomingCall = stopOnIncomingCall,
    stopOnVolumeDown = stopOnVolumeDown,
    antiDetect = AntiDetectConfig(
        enabled = antiDetectEnabled,
        randomDelayMaxMs = randomDelayMaxMs,
        randomDurationMaxMs = randomDurationMaxMs,
        randomPositionRadiusPx = randomPositionRadiusPx
    ),
    actions = actions.sortedBy { it.stepOrder }.map { it.toDomain() },
    updatedAt = updatedAt
)

fun GestureActionEntity.toDomain(): GestureAction = GestureAction(
    id = id,
    profileId = profileId,
    stepOrder = stepOrder,
    type = runCatching { GestureType.valueOf(type) }.getOrDefault(GestureType.CLICK),
    startX = startX,
    startY = startY,
    endX = endX,
    endY = endY,
    durationMs = durationMs,
    delayAfterMs = delayAfterMs,
    repeatCount = repeatCount
)

fun ScriptProfile.toEntity(): ScriptProfileEntity = ScriptProfileEntity(
    id = id,
    name = name,
    globalLoopCount = globalLoopCount.coerceAtLeast(0),
    startDelaySeconds = startDelaySeconds.coerceIn(0, 3600),
    autoStopMinutes = autoStopMinutes.coerceAtLeast(0),
    stopOnScreenOff = stopOnScreenOff,
    stopOnIncomingCall = stopOnIncomingCall,
    stopOnVolumeDown = stopOnVolumeDown,
    antiDetectEnabled = antiDetect.enabled,
    randomDelayMaxMs = antiDetect.randomDelayMaxMs.coerceIn(0L, 10000L),
    randomDurationMaxMs = antiDetect.randomDurationMaxMs.coerceIn(0L, 5000L),
    randomPositionRadiusPx = antiDetect.randomPositionRadiusPx.coerceIn(0, 200),
    updatedAt = updatedAt
)

fun GestureAction.toEntity(profileId: Long): GestureActionEntity = GestureActionEntity(
    id = id,
    profileId = profileId,
    stepOrder = stepOrder,
    type = type.name,
    startX = startX,
    startY = startY,
    endX = endX,
    endY = endY,
    durationMs = durationMs.coerceAtLeast(1L),
    delayAfterMs = delayAfterMs.coerceAtLeast(1L),
    repeatCount = repeatCount.coerceAtLeast(1)
)
