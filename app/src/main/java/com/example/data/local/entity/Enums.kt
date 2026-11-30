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
