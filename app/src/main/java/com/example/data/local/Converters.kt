package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.local.entity.BackupStatus
import com.example.data.local.entity.CommunitySyncStatus
import com.example.data.local.entity.CrewRole
import com.example.data.local.entity.OfflineRegionStatus
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.PromotionStatus
import com.example.data.local.entity.RecurrenceRule
import com.example.data.local.entity.RoadConditionTag
import com.example.data.local.entity.RsvpStatus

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

    @TypeConverter
    fun fromCrewRole(value: CrewRole): String = value.name

    @TypeConverter
    fun toCrewRole(value: String): CrewRole = CrewRole.valueOf(value)

    @TypeConverter
    fun fromRsvpStatus(value: RsvpStatus): String = value.name

    @TypeConverter
    fun toRsvpStatus(value: String): RsvpStatus = RsvpStatus.valueOf(value)

    @TypeConverter
    fun fromRecurrenceRule(value: RecurrenceRule): String = value.name

    @TypeConverter
    fun toRecurrenceRule(value: String): RecurrenceRule = RecurrenceRule.valueOf(value)

    @TypeConverter
    fun fromRoadConditionTag(value: RoadConditionTag): String = value.name

    @TypeConverter
    fun toRoadConditionTag(value: String): RoadConditionTag = RoadConditionTag.valueOf(value)

    @TypeConverter
    fun fromCommunitySyncStatus(value: CommunitySyncStatus): String = value.name

    @TypeConverter
    fun toCommunitySyncStatus(value: String): CommunitySyncStatus =
        CommunitySyncStatus.valueOf(value)
}
