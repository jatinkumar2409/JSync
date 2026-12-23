package com.example.jsync.data.models

import com.example.jsync.data.room.entities.SYNC_STATE
import com.example.jsync.data.room.entities.TaskCompletion
import com.example.jsync.data.room.entities.TaskEntity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Serializable
data class StaleTaskCompletionException(
    val detail: StaleTaskCompletionError
) : Exception(detail.error)

@Serializable
data class StaleTaskCompletionError(
    val error: String,
    val data: StaleTaskCompletionData
)

@Serializable
data class StaleTaskCompletionData(
    val id: String = "",
    @SerialName("task_id") val taskId: String,
    @SerialName("completion_date") val completionDate: String,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    val version: Long = 1L
)

@Serializable
data class StaleTaskException(
    val detail: StaleTaskError
) : Exception(detail.error)

@Serializable
data class StaleTaskError(
    val error: String,
    val data: StaleTaskData
)

@Serializable
data class StaleTaskData(
    val id: String,
    @SerialName("task_name") val taskName: String,
    @SerialName("user_id") val userId: String,
    @SerialName("due_at") val dueAt: String? = null,
    val type: Int,
    val priority: Int,
    @SerialName("has_done") val hasDone: Boolean = false,
    val tags: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val version: Long = 1L,
    @SerialName("belongs_to_date") val belongsToDate: String = "",
    @SerialName("expiry_time") val expiryTime: String? = null,
    @SerialName("is_deleted") val isDeleted: Boolean = false
)

fun parseDateToMillis(dateStr: String?): Long? {
    if (dateStr.isNullOrBlank()) return null
    dateStr.toLongOrNull()?.let { return it }
    return try {
        val cleanStr = if (dateStr.contains(".")) dateStr.substringBefore(".") else dateStr
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
        format.timeZone = TimeZone.getDefault()
        format.parse(cleanStr)?.time
    } catch (_: Exception) {
        null
    }
}

fun StaleTaskData.toTaskEntity(syncState: SYNC_STATE = SYNC_STATE.SYNCED): TaskEntity {
    return TaskEntity(
        id = this.id,
        taskName = this.taskName,
        userId = this.userId,
        dueAt = parseDateToMillis(this.dueAt),
        type = this.type,
        priority = this.priority,
        hasDone = this.hasDone,
        tags = this.tags,
        updatedAt = parseDateToMillis(this.updatedAt) ?: System.currentTimeMillis(),
        belongsToDate = parseDateToMillis(this.belongsToDate) ?: System.currentTimeMillis(),
        expiryTime = parseDateToMillis(this.expiryTime),
        version = this.version,
        syncState = syncState
    )
}

fun StaleTaskCompletionData.toTaskCompletion(syncState: SYNC_STATE = SYNC_STATE.SYNCED): TaskCompletion {
    return TaskCompletion(
        taskId = this.taskId,
        completionDate = parseDateToMillis(this.completionDate) ?: System.currentTimeMillis(),
        version = this.version,
        syncState = syncState
    )
}

@Serializable
data class StaleTaskForRoomException(
    val detail: StaleTaskForRoomError
) : Exception(detail.error)

@Serializable
data class StaleTaskForRoomError(
    val error: String,
    val data: TaskForRoomDTO
)

@Serializable
data class StaleTaskCompletionForRoomException(
    val detail: StaleTaskCompletionForRoomError
) : Exception(detail.error)

@Serializable
data class StaleTaskCompletionForRoomError(
    val error: String,
    val data: TaskCompletionForRoomDTO
)

@Serializable
data class StaleTaskAssigneeForRoomException(
    val detail: StaleTaskAssigneeForRoomError
) : Exception(detail.error)

@Serializable
data class StaleTaskAssigneeForRoomError(
    val error: String,
    val data: TaskForRoomAssigneeDTO
)

@Serializable
data class StaleTaskRoomMemberException(
    val detail: StaleTaskRoomMemberError
) : Exception(detail.error)

@Serializable
data class StaleTaskRoomMemberError(
    val error: String,
    val data: TaskRoomMemberDTO
)

@Serializable
data class StaleTaskRoomSettingsException(
    val detail: StaleTaskRoomSettingsError
) : Exception(detail.error)

@Serializable
data class StaleTaskRoomSettingsError(
    val error: String,
    val data: TaskRoomSettingsDTO
)

@Serializable
data class StaleTaskDiscussionMessageException(
    val detail: StaleTaskDiscussionMessageError
) : Exception(detail.error)

@Serializable
data class StaleTaskDiscussionMessageError(
    val error: String,
    val data: TaskForRoomDiscussionMessageDTO
)
