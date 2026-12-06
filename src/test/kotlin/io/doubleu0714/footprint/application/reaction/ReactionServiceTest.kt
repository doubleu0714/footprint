package io.doubleu0714.footprint.application.reaction

import io.doubleu0714.footprint.application.support.DomainEventOutbox
import io.doubleu0714.footprint.domain.doodle.LocationTrust
import io.doubleu0714.footprint.domain.doodle.Platform
import io.doubleu0714.footprint.domain.doodle.Reaction
import io.doubleu0714.footprint.domain.doodle.ReactionRepository
import io.doubleu0714.footprint.domain.doodle.event.ReactionEvent
import kotlinx.coroutines.test.runTest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private val NOW: Instant = Instant.parse("2026-12-06T10:00:00Z")

private class FakeReactionRepository : ReactionRepository {
    val rows = mutableMapOf<String, Reaction>()

    override suspend fun save(reaction: Reaction): Reaction = reaction.also { rows[reaction.guid] = it }

    override suspend fun find(
        doodleGuid: String,
        memberGuid: String,
        type: Reaction.Type,
    ): Reaction? =
        rows.values.firstOrNull { reaction ->
            reaction.doodleGuid == doodleGuid && reaction.memberGuid == memberGuid && reaction.type == type
        }

    override suspend fun delete(guid: String) {
        rows.remove(guid)
    }
}

private class RecordingOutbox : DomainEventOutbox {
    val events = mutableListOf<Any>()

    override suspend fun append(events: List<Any>) {
        this.events.addAll(events)
    }
}

class ReactionServiceTest {
    private val repository = FakeReactionRepository()
    private val outbox = RecordingOutbox()
    private val service =
        ReactionService(
            reactionRepository = repository,
            eventOutbox = outbox,
            guidGenerator = { "reaction-1" },
            clock = Clock.fixed(NOW, ZoneOffset.UTC),
        )

    private fun addCommand(
        type: Reaction.Type = Reaction.Type.LIKE,
        onSite: Boolean = false,
    ) = ReactionService.AddCommand(
        doodleGuid = "doodle-1",
        memberGuid = "member-1",
        type = type,
        onSite = onSite,
        locationTrust = LocationTrust.TRUSTED,
        platform = Platform.IOS,
    )

    @Test
    fun `반응을 남기면 생성기의 아이디와 시계의 시각으로 저장하고 ReactionAdded를 기록한다`() =
        runTest {
            val reaction = service.add(addCommand())

            assertEquals("reaction-1", reaction.guid)
            assertEquals(NOW, reaction.createdAt)
            assertEquals(reaction, repository.rows["reaction-1"])
            assertEquals(
                listOf<Any>(ReactionEvent.ReactionAdded("reaction-1", "doodle-1", "member-1", Reaction.Type.LIKE, NOW)),
                outbox.events,
            )
        }

    @Test
    fun `도메인 검증에 실패하면 저장하지 않고 이벤트도 기록하지 않는다`() =
        runTest {
            assertFailsWith<IllegalArgumentException> { service.add(addCommand(Reaction.Type.VISITED, onSite = false)) }

            assertTrue(repository.rows.isEmpty())
            assertTrue(outbox.events.isEmpty())
        }

    @Test
    fun `반응을 취소하면 행을 지우고 ReactionRemoved를 기록한다`() =
        runTest {
            service.add(addCommand())
            outbox.events.clear()

            service.remove(ReactionService.RemoveCommand("doodle-1", "member-1", Reaction.Type.LIKE))

            assertTrue(repository.rows.isEmpty())
            assertEquals(
                listOf<Any>(
                    ReactionEvent.ReactionRemoved("reaction-1", "doodle-1", "member-1", Reaction.Type.LIKE, NOW),
                ),
                outbox.events,
            )
        }

    @Test
    fun `없는 반응을 취소하면 아무 이벤트도 기록하지 않는다`() =
        runTest {
            service.remove(ReactionService.RemoveCommand("doodle-1", "member-1", Reaction.Type.LIKE))

            assertTrue(outbox.events.isEmpty())
        }
}
