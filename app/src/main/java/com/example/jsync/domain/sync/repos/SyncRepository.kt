package com.example.jsync.domain.sync.repos

import com.example.jsync.data.models.PersonalSyncDataDTO
import com.example.jsync.data.models.RoomSyncDataDTO
import com.example.jsync.data.models.UnifiedSyncDataDTO

interface SyncRepository {
    suspend fun syncData(sinceSeq: Long = 0L): Result<UnifiedSyncDataDTO>
    suspend fun syncPersonalTask(sinceSeq: Long = 0L): Result<PersonalSyncDataDTO>
    suspend fun syncRooms(sinceSeq: Long = 0L): Result<RoomSyncDataDTO>
}
