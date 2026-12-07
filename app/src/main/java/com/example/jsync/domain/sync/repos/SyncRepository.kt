package com.example.jsync.domain.sync.repos

import com.example.jsync.data.models.PersonalSyncDataDTO
import com.example.jsync.data.models.RoomSyncDataDTO

interface SyncRepository {
    suspend fun syncPersonalTask(sinceSeq: Long = 0L): Result<PersonalSyncDataDTO>
    suspend fun syncRooms(sinceSeq: Long = 0L): Result<RoomSyncDataDTO>
}
