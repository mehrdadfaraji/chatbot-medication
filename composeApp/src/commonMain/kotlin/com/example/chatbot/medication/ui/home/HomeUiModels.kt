package com.example.chatbot.medication.ui.home

/**
 * Data shapes the Home screen renders. Deliberately decoupled from
 * [com.example.chatbot.medication.domain.model.MedicationAlarm] and
 * [com.example.chatbot.medication.domain.model.DoseStatus] — Phase 3's
 * ViewModel will translate the domain models into these UI models so
 * that:
 *  - every field is already formatted (times → "8:00 AM", progress →
 *    "Day 3 of 7") and the composable never does string work,
 *  - the UI enum carries *only* the variants the home list renders
 *    (we collapse DUE_NOW/UPCOMING/LATER into NEXT/LATER here),
 *  - tests and previews can feed the screen static fixtures without
 *    any domain objects in scope.
 */

enum class TimelineStatus { TAKEN, NEXT, LATER, MISSED }

data class TimelineItemUiModel(
    val id: String,
    val name: String,
    val dosage: String,
    val time: String,
    val dayProgress: String,
    val status: TimelineStatus,
) {
    companion object {
        /** Static fixture used by [com.example.chatbot.medication.ui.home.HomeScreen]
         *  previews and Phase 2's static nav graph. */
        fun previewList(): List<TimelineItemUiModel> = listOf(
            TimelineItemUiModel(
                id = "p-1",
                name = "Amoxicillin",
                dosage = "500mg",
                time = "8:00 AM",
                dayProgress = "Day 3 of 7",
                status = TimelineStatus.TAKEN,
            ),
            TimelineItemUiModel(
                id = "p-2",
                name = "Metformin",
                dosage = "850mg",
                time = "12:30 PM",
                dayProgress = "Day 14 of 30",
                status = TimelineStatus.NEXT,
            ),
            TimelineItemUiModel(
                id = "p-3",
                name = "Vitamin D",
                dosage = "1000 IU",
                time = "6:00 PM",
                dayProgress = "Ongoing",
                status = TimelineStatus.LATER,
            ),
            TimelineItemUiModel(
                id = "p-4",
                name = "Ibuprofen",
                dosage = "400mg",
                time = "10:00 PM",
                dayProgress = "Day 2 of 5",
                status = TimelineStatus.LATER,
            ),
        )
    }
}

data class SummaryUiModel(
    val takenCount: Int,
    val totalCount: Int,
    val nextDoseTime: String?,
    val remainingCount: Int,
) {
    companion object {
        fun preview(): SummaryUiModel = SummaryUiModel(
            takenCount = 1,
            totalCount = 4,
            nextDoseTime = "12:30 PM",
            remainingCount = 3,
        )
    }
}
