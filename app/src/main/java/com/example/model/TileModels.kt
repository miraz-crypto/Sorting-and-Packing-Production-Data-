package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

enum class UserRole(
    val displayName: String,
    val shortDescription: String
) {
    OPERATOR(
        displayName = "Operator",
        shortDescription = "Can add, edit & delete daily production data. View reports."
    ),
    MANAGER(
        displayName = "Manager",
        shortDescription = "Can view all reports, charts & export CSV. Read-only data."
    ),
    ADMIN(
        displayName = "Admin",
        shortDescription = "Full access: data entry, CSV export & team role management."
    );

    val canEnterData: Boolean
        get() = this == OPERATOR || this == ADMIN

    val canExportData: Boolean
        get() = this == MANAGER || this == ADMIN

    val canManageRoles: Boolean
        get() = this == ADMIN

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPERATOR
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = UserRole.OPERATOR.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val userRole: UserRole
        get() = UserRole.fromRaw(role)
}

data class TileSizePreset(
    val label: String,
    val sqmPerBox: Double
)

object TileCatalog {
    val PLANTS = listOf("Plant 1", "Plant 2", "Plant 3")

    val PRESET_SIZES = listOf(
        TileSizePreset("60*60", 1.44),
        TileSizePreset("30*60 GP", 1.44),
        TileSizePreset("30*60 RB", 1.44),
        TileSizePreset("40*40", 1.6),
        TileSizePreset("30*30", 1.44),
        TileSizePreset("30*50.5", 1.515),
        TileSizePreset("20*30", 1.32),
        TileSizePreset("25*40", 1.5)
    )

    fun sqmForSize(sizeLabel: String): Double? {
        val normalized = sizeLabel.trim()
        return PRESET_SIZES.firstOrNull { it.label.equals(normalized, ignoreCase = true) }?.sqmPerBox
    }
}

@Keep
@IgnoreExtraProperties
data class ProductionEntry(
    @DocumentId val id: String = "",
    val createdBy: String = "",
    val createdByLabel: String = "",
    val date: String = "",
    val plant: String = "Plant 1",
    val size: String = "",
    val sqmPerBox: Double = 1.44,
    val model: String = "",
    val aGradeBoxes: Long = 0L,
    val bGradeBoxes: Long = 0L,
    val rejectionBoxes: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalBoxes: Long
        get() = aGradeBoxes + bGradeBoxes + rejectionBoxes

    val aGradeSqm: Double
        get() = aGradeBoxes * sqmPerBox

    val bGradeSqm: Double
        get() = bGradeBoxes * sqmPerBox

    val rejectionSqm: Double
        get() = rejectionBoxes * sqmPerBox

    val totalSqm: Double
        get() = totalBoxes * sqmPerBox

    val aGradePercent: Double
        get() = if (totalSqm > 0.0) (aGradeSqm / totalSqm) * 100.0 else 0.0

    val bGradePercent: Double
        get() = if (totalSqm > 0.0) (bGradeSqm / totalSqm) * 100.0 else 0.0

    val rejectionPercent: Double
        get() = if (totalSqm > 0.0) (rejectionSqm / totalSqm) * 100.0 else 0.0
}

data class GradeSummary(
    val aBoxes: Long = 0L,
    val bBoxes: Long = 0L,
    val rejectionBoxes: Long = 0L,
    val aSqm: Double = 0.0,
    val bSqm: Double = 0.0,
    val rejectionSqm: Double = 0.0
) {
    val totalBoxes: Long get() = aBoxes + bBoxes + rejectionBoxes
    val totalSqm: Double get() = aSqm + bSqm + rejectionSqm
    val aPercent: Double get() = if (totalSqm > 0.0) (aSqm / totalSqm) * 100.0 else 0.0
    val bPercent: Double get() = if (totalSqm > 0.0) (bSqm / totalSqm) * 100.0 else 0.0
    val rejectionPercent: Double get() = if (totalSqm > 0.0) (rejectionSqm / totalSqm) * 100.0 else 0.0

    companion object {
        fun fromEntries(entries: List<ProductionEntry>): GradeSummary = GradeSummary(
            aBoxes = entries.sumOf { it.aGradeBoxes },
            bBoxes = entries.sumOf { it.bGradeBoxes },
            rejectionBoxes = entries.sumOf { it.rejectionBoxes },
            aSqm = entries.sumOf { it.aGradeSqm },
            bSqm = entries.sumOf { it.bGradeSqm },
            rejectionSqm = entries.sumOf { it.rejectionSqm }
        )
    }
}

data class StockItem(
    val key: String,
    val plant: String,
    val size: String,
    val model: String,
    val sqmPerBox: Double,
    val summary: GradeSummary,
    val entryCount: Int,
    val lastDate: String
)

data class SizeTotal(
    val size: String,
    val sqmPerBox: Double,
    val summary: GradeSummary,
    val modelCount: Int
)

data class DailyTrendPoint(
    val date: String,
    val summary: GradeSummary
)

data class PlantBreakdown(
    val plant: String,
    val summary: GradeSummary,
    val entryCount: Int
)

enum class AppDestination {
    DASHBOARD,
    STOCK,
    LOGS
}

enum class DashboardRange(val label: String, val days: Int?) {
    DAYS_7("7D", 7),
    DAYS_14("14D", 14),
    DAYS_30("30D", 30),
    ALL("All", null)
}

enum class StockSort(val label: String) {
    TOTAL_SQM("Top m²"),
    A_GRADE_PCT("Best A%"),
    MODEL_NAME("Model A–Z")
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object Formatters {
    fun sqm(value: Double): String = String.format(Locale.US, "%,.2f", value)

    fun sqmCompact(value: Double): String = when {
        value >= 1000.0 -> String.format(Locale.US, "%.1fk", value / 1000.0)
        value >= 100.0 -> String.format(Locale.US, "%.0f", value)
        else -> String.format(Locale.US, "%.1f", value)
    }

    fun sqmPerBox(value: Double): String = when {
        value == 1.515 -> "1.515"
        value % 1.0 == 0.0 -> String.format(Locale.US, "%.0f", value)
        else -> String.format(Locale.US, "%.3f", value).trimEnd('0').trimEnd('.')
    }

    fun pct(value: Double): String = String.format(Locale.US, "%.1f%%", value)

    fun boxes(value: Long): String = String.format(Locale.US, "%,d", value)

    fun shortDate(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        val monthNames = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        val m = parts[1].toIntOrNull()?.minus(1) ?: return isoDate
        val d = parts[2].toIntOrNull() ?: return isoDate
        return if (m in 0..11) "${monthNames[m]} $d" else isoDate
    }

    fun axisDate(isoDate: String): String {
        val parts = isoDate.split("-")
        return if (parts.size == 3) "${parts[1]}/${parts[2]}" else isoDate
    }
}
