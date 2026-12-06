package io.doubleu0714.footprint.domain.doodle

import io.doubleu0714.footprint.domain.doodle.DoodleAccessPolicy.AccessDecision
import io.doubleu0714.footprint.domain.doodle.DoodleAccessPolicy.Mode
import io.doubleu0714.footprint.domain.doodle.DoodleCapabilityPolicy.Capability
import io.doubleu0714.footprint.domain.doodle.DoodleCapabilityPolicy.Viewer
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.LATER
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.OTHER
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.WRITER
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.doodle
import kotlin.test.Test
import kotlin.test.assertEquals

class DoodleCapabilityPolicyTest {
    private val onSite = AccessDecision.Allow(Mode.ON_SITE)
    private val member =
        Viewer(
            memberGuid = OTHER,
            locked = false,
            platform = Platform.IOS,
            locationTrust = LocationTrust.TRUSTED,
            myReactions = emptySet(),
        )

    private fun capabilities(
        target: Doodle = doodle(),
        viewer: Viewer = member,
        access: AccessDecision.Allow = onSite,
    ): Set<Capability> = DoodleCapabilityPolicy.capabilities(target, viewer, access)

    @Test
    fun `작성자는 수정 삭제 반응 목록을 볼 수 있고 신고와 다녀감은 할 수 없다`() {
        val writer = member.copy(memberGuid = WRITER)

        assertEquals(
            setOf(
                Capability.EDIT,
                Capability.DELETE,
                Capability.COMMENT,
                Capability.LIKE,
                Capability.SHARE,
                Capability.VIEW_REACTIONS,
            ),
            capabilities(viewer = writer, access = AccessDecision.Allow(Mode.OWNER)),
        )
    }

    @Test
    fun `앱으로 현장에서 연 회원은 다녀감을 남길 수 있다`() {
        assertEquals(
            setOf(Capability.COMMENT, Capability.LIKE, Capability.MARK_VISITED, Capability.SHARE, Capability.REPORT),
            capabilities(),
        )
    }

    @Test
    fun `웹으로 현장에서 연 회원에게는 다녀감 대신 앱 열기를 준다 (FR-PLAT-02)`() {
        val result = capabilities(viewer = member.copy(platform = Platform.WEB))

        assertEquals(true, Capability.OPEN_IN_APP in result)
        assertEquals(false, Capability.MARK_VISITED in result)
    }

    @Test
    fun `원격 재열람에서는 다녀감도 앱 열기도 주지 않는다`() {
        val result = capabilities(access = AccessDecision.Allow(Mode.REVISIT))

        assertEquals(false, Capability.MARK_VISITED in result)
        assertEquals(false, Capability.OPEN_IN_APP in result)
    }

    @Test
    fun `위치가 의심스러우면 다녀감을 주지 않는다`() {
        val result = capabilities(viewer = member.copy(locationTrust = LocationTrust.SUSPICIOUS))

        assertEquals(false, Capability.MARK_VISITED in result)
    }

    @Test
    fun `이미 반응했으면 취소 행위를 준다`() {
        val reacted = member.copy(myReactions = setOf(Reaction.Type.LIKE, Reaction.Type.VISITED))

        val result = capabilities(viewer = reacted)

        assertEquals(true, Capability.UNLIKE in result && Capability.UNMARK_VISITED in result)
        assertEquals(false, Capability.LIKE in result || Capability.MARK_VISITED in result)
    }

    @Test
    fun `웹에서도 이미 남긴 다녀감은 취소할 수 있다`() {
        val reacted = member.copy(platform = Platform.WEB, myReactions = setOf(Reaction.Type.VISITED))

        val result = capabilities(viewer = reacted, access = AccessDecision.Allow(Mode.REVISIT))

        assertEquals(true, Capability.UNMARK_VISITED in result)
    }

    @Test
    fun `비회원은 공유만 할 수 있다`() {
        val guest = member.copy(memberGuid = null)

        assertEquals(setOf(Capability.SHARE), capabilities(viewer = guest))
    }

    @Test
    fun `잠긴 회원은 쓰기 행위를 할 수 없고 신고와 공유만 할 수 있다`() {
        val locked = member.copy(locked = true)

        assertEquals(setOf(Capability.SHARE, Capability.REPORT), capabilities(viewer = locked))
    }

    @Test
    fun `댓글이 막힌 Doodle에는 댓글 행위를 주지 않는다`() {
        val closed =
            doodle().setCommentsEnabled(Doodle.SetCommentsEnabledCommand(WRITER, enabled = false, now = LATER))

        assertEquals(false, Capability.COMMENT in capabilities(target = closed.getOrThrow()))
    }

    @Test
    fun `PUBLIC이 아니면 공유를 주지 않는다`() {
        val followersOnly = doodle(Doodle.Visibility.FOLLOWERS)

        assertEquals(false, Capability.SHARE in capabilities(target = followersOnly))
    }
}
