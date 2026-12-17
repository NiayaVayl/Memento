package com.memento.domain.usecase

import com.memento.domain.FakeNoteRepository
import com.memento.domain.model.HistorySection
import com.memento.domain.model.Note
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ObserveHistoryUseCaseTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 17)
    private val clock = Clock.fixed(today.atTime(LocalTime.NOON).atZone(zone).toInstant(), zone)
    private val useCase = ObserveHistoryUseCase(FakeNoteRepository(), clock)

    private fun at(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun note(id: Long, createdAt: Long, title: String = "n$id") = Note(
        id = id,
        title = title,
        content = "content",
        createdAt = createdAt,
        updatedAt = createdAt,
        durationMs = 1_000L,
    )

    @Test
    fun groupsByLocalCreationDate_intoTodayYesterdayEarlier() {
        val todayMorning = note(1, at(today, 8))
        val todayNoon = note(2, at(today, 11), title = "noon")
        val yesterday = note(3, at(today.minusDays(1), 23, 59))
        val earlier = note(4, at(today.minusDays(2), 0, 1))

        val groups = useCase.group(listOf(earlier, todayMorning, yesterday, todayNoon))
        assertEquals(listOf(HistorySection.TODAY, HistorySection.YESTERDAY, HistorySection.EARLIER), groups.map { it.section })
        assertEquals(listOf(2L, 1L), groups[0].notes.map { it.id })
        assertEquals(listOf(3L), groups[1].notes.map { it.id })
        assertEquals(listOf(4L), groups[2].notes.map { it.id })
    }

    @Test
    fun emptySectionsAreOmitted() {
        val groups = useCase.group(listOf(note(1, at(today, 9)), note(2, at(today.minusDays(3), 9))))
        assertEquals(listOf(HistorySection.TODAY, HistorySection.EARLIER), groups.map { it.section })
    }

    @Test
    fun emptyInputProducesNoGroups() {
        assertEquals(emptyList<HistorySection>(), useCase.group(emptyList()).map { it.section })
    }

    @Test
    fun flowMapsRepositoryNotesAndSortsWithinSections() = runBlocking {
        val repository = FakeNoteRepository()
        val flowUseCase = ObserveHistoryUseCase(repository, clock)
        repository.insertNote(note(0, at(today, 8), title = "早上"))
        repository.insertNote(note(0, at(today, 10), title = "上午"))
        repository.insertNote(note(0, at(today.minusDays(1), 10), title = "昨天"))

        val groups = flowUseCase().first()
        assertEquals(listOf(HistorySection.TODAY, HistorySection.YESTERDAY), groups.map { it.section })
        assertEquals(listOf("上午", "早上"), groups[0].notes.map { it.title })
        assertEquals(listOf("昨天"), groups[1].notes.map { it.title })
    }

    @Test
    fun twoNotesAtSameInstant_preserveNewestIdFirst() {
        val instant = at(today, 9)
        val groups = useCase.group(listOf(note(1, instant), note(2, instant)))
        assertEquals(listOf(2L, 1L), groups.single().notes.map { it.id })
    }

    @Test
    fun crossingUtcDayBoundary_usesConfiguredLocalZone() {
        // 2026-12-16T23:30Z is 2026-12-17 07:30 in Asia/Shanghai → TODAY locally.
        val instantNearUtcMidnight = Instant.parse("2026-12-16T23:30:00Z").toEpochMilli()
        val groups = useCase.group(listOf(note(1, instantNearUtcMidnight)))
        assertEquals(HistorySection.TODAY, groups.single().section)
    }
}
