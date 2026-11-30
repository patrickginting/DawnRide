package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.local.entity.BackupStatus
import com.example.data.local.entity.OfflineRegionStatus
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.PromotionStatus

class Converters {
    @TypeConverter
    fun fromPlanTier(value: PlanTier): String = value.name

    @TypeConverter
    fun toPlanTier(value: String): PlanTier = PlanTier.valueOf(value)

    @TypeConverter
    fun fromBackupStatus(value: BackupStatus): String = value.name

    @TypeConverter
    fun toBackupStatus(value: String): BackupStatus = BackupStatus.valueOf(value)

    @TypeConverter
    fun fromOfflineRegionStatus(value: OfflineRegionStatus): String = value.name

    @TypeConverter
    fun toOfflineRegionStatus(value: String): OfflineRegionStatus =
        OfflineRegionStatus.valueOf(value)

    @TypeConverter
    fun fromPromotionStatus(value: PromotionStatus): String = value.name

    @TypeConverter
    fun toPromotionStatus(value: String): PromotionStatus = PromotionStatus.valueOf(value)
}
