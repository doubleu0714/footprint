package io.doubleu0714.footprint.domain.doodle.event

import io.doubleu0714.footprint.domain.doodle.Doodle
import io.doubleu0714.footprint.domain.doodle.GeoPoint
import java.time.Instant

/**
 * DoodleEvent
 * Doodle 애그리거트가 발행하는 도메인 이벤트 (spec/doodle-domain.md §7)
 * 텍스트 내용은 싣지 않는다. 이벤트는 여러 구독자에게 퍼지고 오래 남기 때문이다.
 */
sealed class DoodleEvent {
    abstract val doodleGuid: String
    abstract val occurredAt: Instant

    data class DoodleCreated(
        override val doodleGuid: String,
        val writerGuid: String,
        val visibility: Doodle.Visibility,
        val displayLocation: GeoPoint,
        val placeGuid: String?,
        override val occurredAt: Instant,
    ) : DoodleEvent()

    data class DoodleTextUpdated(
        override val doodleGuid: String,
        val writerGuid: String,
        override val occurredAt: Instant,
    ) : DoodleEvent()

    data class DoodleVisibilityChanged(
        override val doodleGuid: String,
        val previous: Doodle.Visibility,
        val current: Doodle.Visibility,
        override val occurredAt: Instant,
    ) : DoodleEvent()

    data class DoodleDisplayLocationChanged(
        override val doodleGuid: String,
        val displayLocation: GeoPoint,
        override val occurredAt: Instant,
    ) : DoodleEvent()

    /** 새로 지정된 수신자만 담는다. */
    data class RecipientsAssigned(
        override val doodleGuid: String,
        val writerGuid: String,
        val recipientGuids: Set<String>,
        val displayLocation: GeoPoint,
        override val occurredAt: Instant,
    ) : DoodleEvent()

    /** 새로 멘션된 회원 한 명마다 하나씩 발행한다. 자기 자신은 제외한다. */
    data class Mentioned(
        override val doodleGuid: String,
        val mentionedByGuid: String,
        val mentionedMemberGuid: String,
        override val occurredAt: Instant,
    ) : DoodleEvent()

    data class DoodleDeleted(
        override val doodleGuid: String,
        val writerGuid: String,
        val byAdmin: Boolean,
        override val occurredAt: Instant,
    ) : DoodleEvent()

    data class DoodleHidden(
        override val doodleGuid: String,
        val moderationActionGuid: String,
        override val occurredAt: Instant,
    ) : DoodleEvent()

    data class DoodleRestored(
        override val doodleGuid: String,
        val moderationActionGuid: String,
        override val occurredAt: Instant,
    ) : DoodleEvent()
}
