package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarEmoji: String = "🦊",
    val avatarColorHex: Long = 0xFF6366F1L,
    val studyingActive: Boolean = false,
    val activeSubjectTag: String = "",
    val activeMode: String = "",
    val sessionStartedEpochMs: Long = 0L,
    val dailyDayKey: String = "",
    val dailyMinutes: Long = 0L,
    val weeklyWeekKey: String = "",
    val weeklyMinutes: Long = 0L,
    val joinedGroupIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyGroupDoc(
    @DocumentId val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val memberCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupMemberDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val groupId: String = "",
    val displayName: String = "",
    val avatarEmoji: String = "🦊",
    val avatarColorHex: Long = 0xFF6366F1L,
    val studyingActive: Boolean = false,
    val activeSubjectTag: String = "",
    val activeMode: String = "",
    val sessionStartedEpochMs: Long = 0L,
    val dailyDayKey: String = "",
    val dailyMinutes: Long = 0L,
    val weeklyWeekKey: String = "",
    val weeklyMinutes: Long = 0L,
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveDailyMinutes(todayKey: String = DateKeys.todayKey()): Int =
        if (dailyDayKey == todayKey) dailyMinutes.toInt().coerceAtLeast(0) else 0

    fun effectiveWeeklyMinutes(weekKey: String = DateKeys.currentWeekKey()): Int =
        if (weeklyWeekKey == weekKey) weeklyMinutes.toInt().coerceAtLeast(0) else 0
}

object DateKeys {
    fun todayKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun currentWeekKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMillis
        }
        val weekYear = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            cal.weekYear
        } else {
            cal.get(Calendar.YEAR)
        }
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d-W%02d", weekYear, week)
    }
}

val AvatarEmojiOptions = listOf(
    "🦊", "🦉", "🚀", "⚡", "🧠", "🎯", "🌿", "🎧", "🔥", "🪐", "🐺", "💎"
)

val AvatarColorOptions = listOf(
    0xFF6366F1L, // Electric Indigo
    0xFF2DD4BFL, // Soft Teal
    0xFFF59E0BL, // Warm Amber
    0xFFEC4899L, // Neon Rose
    0xFF38BDF8L, // Sky Cyan
    0xFFA78BFAL  // Violet
)
