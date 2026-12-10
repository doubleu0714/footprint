package io.doubleu0714.footprint.domain.doodle

import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.NOW
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.OTHER
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReactionTest {
    private fun command(
        type: Reaction.Type,
        onSite: Boolean = false,
        trust: LocationTrust? = null,
        platform: Platform = Platform.ANDROID,
        guid: String = "reaction-1",
    ) = Reaction.CreateCommand(
        guid = guid,
        doodleGuid = "doodle-1",
        memberGuid = OTHER,
        type = type,
        onSite = onSite,
        locationTrust = trust,
        platform = platform,
        now = NOW,
    )

    @Test
    fun `좋아요는 위치와 관계없이 남길 수 있다`() {
        val reaction = Reaction.create(command(Reaction.Type.LIKE)).getOrThrow()

        assertEquals(Reaction.Type.LIKE, reaction.type)
    }

    @Test
    fun `반응 고유 아이디는 Command로 받은 값을 쓴다 (OI-C13)`() {
        val reaction = Reaction.create(command(Reaction.Type.LIKE, guid = "given-guid")).getOrThrow()

        assertEquals("given-guid", reaction.guid)
        assertTrue(Reaction.create(command(Reaction.Type.LIKE, guid = " ")).isFailure)
    }

    @Test
    fun `다녀감은 현장에서 신뢰할 수 있는 위치일 때만 남길 수 있다`() {
        assertTrue(Reaction.create(command(Reaction.Type.VISITED, onSite = true, LocationTrust.TRUSTED)).isSuccess)
    }

    @Test
    fun `원격 재열람 상태에서는 다녀감을 남길 수 없다`() {
        assertTrue(Reaction.create(command(Reaction.Type.VISITED, onSite = false, LocationTrust.TRUSTED)).isFailure)
    }

    @Test
    fun `위치가 의심스러우면 다녀감을 남길 수 없다`() {
        assertTrue(Reaction.create(command(Reaction.Type.VISITED, onSite = true, LocationTrust.SUSPICIOUS)).isFailure)
    }

    @Test
    fun `웹에서는 다녀감을 남길 수 없다 (INV-D08)`() {
        val command = command(Reaction.Type.VISITED, onSite = true, LocationTrust.TRUSTED, platform = Platform.WEB)

        assertTrue(Reaction.create(command).isFailure)
    }

    @Test
    fun `웹에서도 좋아요는 남길 수 있다`() {
        assertTrue(Reaction.create(command(Reaction.Type.LIKE, platform = Platform.WEB)).isSuccess)
    }

    @Test
    fun `본인만 반응을 취소할 수 있다`() {
        val reaction = Reaction.create(command(Reaction.Type.LIKE)).getOrThrow()

        val removed = reaction.remove(Reaction.RemoveCommand(actorGuid = OTHER, now = NOW)).getOrThrow()

        assertEquals(reaction, removed)
        assertTrue(reaction.remove(Reaction.RemoveCommand(actorGuid = "someone", now = NOW)).isFailure)
    }
}
