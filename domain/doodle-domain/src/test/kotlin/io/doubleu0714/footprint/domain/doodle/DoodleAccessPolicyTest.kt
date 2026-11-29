package io.doubleu0714.footprint.domain.doodle

import io.doubleu0714.footprint.domain.doodle.DoodleAccessPolicy.AccessDecision
import io.doubleu0714.footprint.domain.doodle.DoodleAccessPolicy.DenyReason
import io.doubleu0714.footprint.domain.doodle.DoodleAccessPolicy.Mode
import io.doubleu0714.footprint.domain.doodle.DoodleAccessPolicy.Proximity
import io.doubleu0714.footprint.domain.doodle.DoodleAccessPolicy.Viewer
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.LATER
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.OTHER
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.WRITER
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.doodle
import kotlin.test.Test
import kotlin.test.assertEquals

class DoodleAccessPolicyTest {
    private val near = Proximity(LocationTrust.TRUSTED, distanceMeters = 30.0)
    private val far = Proximity(LocationTrust.TRUSTED, distanceMeters = DoodlePolicy.VIEW_RADIUS_METERS + 1)
    private val member = Viewer(memberGuid = OTHER)

    private fun decide(
        target: Doodle = doodle(),
        viewer: Viewer = member,
        proximity: Proximity? = near,
    ) = DoodleAccessPolicy.canViewDetail(target, viewer, proximity)

    @Test
    fun `작성자는 위치와 관계없이 열 수 있다`() {
        assertEquals(AccessDecision.Allow(Mode.OWNER), decide(viewer = Viewer(memberGuid = WRITER), proximity = null))
    }

    @Test
    fun `열람 반경 안이면 현장 열람으로 허용한다`() {
        assertEquals(AccessDecision.Allow(Mode.ON_SITE), decide())
    }

    @Test
    fun `비회원도 현장에서는 PUBLIC을 열 수 있다`() {
        assertEquals(AccessDecision.Allow(Mode.ON_SITE), decide(viewer = Viewer(memberGuid = null)))
    }

    @Test
    fun `열람 반경 밖이면 거부한다`() {
        assertEquals(AccessDecision.Deny(DenyReason.OUT_OF_VIEW_RADIUS), decide(proximity = far))
    }

    @Test
    fun `위치가 없으면 위치를 요구한다`() {
        assertEquals(AccessDecision.Deny(DenyReason.LOCATION_REQUIRED), decide(proximity = null))
    }

    @Test
    fun `위치 신뢰도가 REJECTED면 거부한다`() {
        val rejected = Proximity(LocationTrust.REJECTED, distanceMeters = 0.0)

        assertEquals(AccessDecision.Deny(DenyReason.LOCATION_UNTRUSTED), decide(proximity = rejected))
    }

    @Test
    fun `방문한 적이 있으면 원격으로 다시 열 수 있다`() {
        val visitor = member.copy(hasVisited = true)

        assertEquals(AccessDecision.Allow(Mode.REVISIT), decide(viewer = visitor, proximity = far))
    }

    @Test
    fun `차단 관계면 존재를 감춘다`() {
        val blocked = member.copy(blockedEitherWay = true)

        assertEquals(AccessDecision.Deny(DenyReason.NOT_FOUND), decide(viewer = blocked))
    }

    @Test
    fun `PRIVATE는 작성자 외에는 존재를 감춘다`() {
        val private = doodle(Doodle.Visibility.PRIVATE)

        assertEquals(AccessDecision.Deny(DenyReason.NOT_FOUND), decide(target = private))
    }

    @Test
    fun `FOLLOWERS는 팔로워가 아니면 금지한다`() {
        val followersOnly = doodle(Doodle.Visibility.FOLLOWERS)

        assertEquals(AccessDecision.Deny(DenyReason.FORBIDDEN), decide(target = followersOnly))
        assertEquals(
            AccessDecision.Allow(Mode.ON_SITE),
            decide(target = followersOnly, viewer = member.copy(followsWriter = true)),
        )
    }

    @Test
    fun `RECIPIENTS는 수신자가 아니면 존재를 감춘다`() {
        val toSomeoneElse = doodle(Doodle.Visibility.RECIPIENTS, setOf("someone"))
        val toMe = doodle(Doodle.Visibility.RECIPIENTS, setOf(OTHER))

        assertEquals(AccessDecision.Deny(DenyReason.NOT_FOUND), decide(target = toSomeoneElse))
        assertEquals(AccessDecision.Allow(Mode.ON_SITE), decide(target = toMe))
    }

    @Test
    fun `숨겨지거나 삭제된 Doodle은 존재를 감춘다`() {
        val hidden = doodle().hide(Doodle.ModerateCommand("action-1", LATER)).getOrThrow()

        assertEquals(AccessDecision.Deny(DenyReason.NOT_FOUND), decide(target = hidden))
        assertEquals(
            AccessDecision.Deny(DenyReason.NOT_FOUND),
            decide(target = hidden, viewer = Viewer(memberGuid = WRITER)),
        )
    }

    @Test
    fun `공개 범위 판정이 방문 기록보다 우선한다`() {
        val private = doodle(Doodle.Visibility.PRIVATE)

        assertEquals(
            AccessDecision.Deny(DenyReason.NOT_FOUND),
            decide(target = private, viewer = member.copy(hasVisited = true)),
        )
    }
}
