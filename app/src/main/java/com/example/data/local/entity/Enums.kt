package com.example.data.local.entity

enum class PlanTier {
    FREE,
    PRO,
}

enum class BackupStatus {
    LOCAL_ONLY,
    PENDING,
    SYNCED,
    FAILED,
}

enum class OfflineRegionStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    DOWNLOADED,
    FAILED,
}

enum class PromotionStatus {
    ACTIVE,
    EXPIRED,
    CANCELLED,
}

enum class CrewRole {
    ADMIN,
    MEMBER,
}

enum class RsvpStatus {
    GOING,
    CANCELLED,
}

enum class RecurrenceRule {
    NONE,
    WEEKLY,
    BIWEEKLY,
    MONTHLY,
}

enum class RoadConditionTag {
    SMOOTH,
    WET,
    GRAVEL,
    POTHOLE,
    HEAVY_TRAFFIC,
    SCENIC,
}

enum class CommunitySyncStatus {
    LOCAL_ONLY,
    PENDING,
    SYNCED,
    FAILED,
}
