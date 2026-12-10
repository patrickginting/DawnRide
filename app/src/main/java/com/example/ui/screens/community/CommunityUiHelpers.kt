package com.example.ui.screens.community

import com.example.data.local.entity.CommunitySyncStatus
import com.example.data.local.entity.CrewRole
import com.example.data.local.entity.RecurrenceRule
import com.example.data.local.entity.RoadConditionTag
import com.example.data.local.entity.RsvpStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatCommunityDateTime(millis: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))
    return formatter.format(Date(millis))
}

internal fun CommunitySyncStatus.label(): String = when (this) {
    CommunitySyncStatus.SYNCED -> "Tersinkron"
    CommunitySyncStatus.PENDING -> "Menunggu Sync"
    CommunitySyncStatus.LOCAL_ONLY -> "Lokal"
    CommunitySyncStatus.FAILED -> "Gagal Sync"
}

internal fun CrewRole.label(): String = when (this) {
    CrewRole.ADMIN -> "Admin"
    CrewRole.MEMBER -> "Anggota"
}

internal fun RecurrenceRule.label(): String = when (this) {
    RecurrenceRule.NONE -> "Sekali Jalan"
    RecurrenceRule.WEEKLY -> "Rutin Mingguan"
    RecurrenceRule.BIWEEKLY -> "Rutin 2 Mingguan"
    RecurrenceRule.MONTHLY -> "Rutin Bulanan"
}

internal fun RoadConditionTag.label(): String = when (this) {
    RoadConditionTag.SMOOTH -> "Aspal Mulus"
    RoadConditionTag.WET -> "Basah / Licin"
    RoadConditionTag.GRAVEL -> "Kerikil / Tanah"
    RoadConditionTag.POTHOLE -> "Berlubang"
    RoadConditionTag.HEAVY_TRAFFIC -> "Padat / Macet"
    RoadConditionTag.SCENIC -> "Pemandangan Indah"
}

internal fun RsvpStatus.label(): String = when (this) {
    RsvpStatus.GOING -> "Ikut (GOING)"
    RsvpStatus.CANCELLED -> "Batal"
}
