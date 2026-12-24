package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "match_history")
data class MatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val division: String,
    val chungName: String,
    val hongName: String,
    val winnerCorner: String, // "CHUNG" or "HONG"
    val winnerName: String,
    val winMethodCode: String, // PTF, PTG, PUN, SUP, RSC
    val chungRoundWins: Int,
    val hongRoundWins: Int,
    val totalChungPoints: Int = 0,
    val totalHongPoints: Int = 0,
    val roundSummaries: String, // e.g. "R1: 12-8 (PTF) | R2: 15-0 (PTG)"
    val totalChungGamJeoms: Int,
    val totalHongGamJeoms: Int,
    val totalTwoPointPenalties: Int = 0,
    val eventLogSerialized: String, // newline-delimited formatted events
    val ruleSummary: String,
)
