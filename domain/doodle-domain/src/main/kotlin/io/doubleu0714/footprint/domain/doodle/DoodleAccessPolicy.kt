package io.doubleu0714.footprint.domain.doodle

/**
 * DoodleAccessPolicy Domain Service
 * Doodle 상세를 열 수 있는지 판정한다 (spec/doodle-domain.md §6.1).
 * 관계·방문·근접 정보는 다른 컨텍스트에서 모아 넘기고, 이 정책은 순수 함수로 판정만 한다.
 */
object DoodleAccessPolicy {
    /** 열람자와 작성자의 관계. 비회원은 [memberGuid]가 null이다. */
    data class Viewer(
        val memberGuid: String?,
        val blockedEitherWay: Boolean = false,
        val followsWriter: Boolean = false,
        val hasVisited: Boolean = false,
    )

    /** location 컨텍스트가 계산한 근접 판정. [distanceMeters]는 정확도 보정을 마친 거리다. */
    data class Proximity(
        val trust: LocationTrust,
        val distanceMeters: Double,
    )

    enum class Mode { OWNER, ON_SITE, REVISIT }

    enum class DenyReason { NOT_FOUND, FORBIDDEN, LOCATION_REQUIRED, LOCATION_UNTRUSTED, OUT_OF_VIEW_RADIUS }

    sealed interface AccessDecision {
        data class Allow(
            val mode: Mode,
        ) : AccessDecision

        data class Deny(
            val reason: DenyReason,
        ) : AccessDecision
    }

    fun canViewDetail(
        doodle: Doodle,
        viewer: Viewer,
        proximity: Proximity?,
    ): AccessDecision {
        if (doodle.status != Doodle.Status.ACTIVE) return AccessDecision.Deny(DenyReason.NOT_FOUND)
        if (viewer.memberGuid == doodle.writerGuid) return AccessDecision.Allow(Mode.OWNER)
        if (viewer.blockedEitherWay) return AccessDecision.Deny(DenyReason.NOT_FOUND)
        audienceDenial(doodle, viewer)?.let { reason -> return AccessDecision.Deny(reason) }
        if (viewer.memberGuid != null && viewer.hasVisited) return AccessDecision.Allow(Mode.REVISIT)

        return onSiteDecision(proximity)
    }

    private fun audienceDenial(
        doodle: Doodle,
        viewer: Viewer,
    ): DenyReason? =
        when (doodle.visibility) {
            Doodle.Visibility.PUBLIC -> null
            Doodle.Visibility.PRIVATE -> DenyReason.NOT_FOUND
            Doodle.Visibility.FOLLOWERS -> DenyReason.FORBIDDEN.takeUnless { viewer.followsWriter }
            Doodle.Visibility.RECIPIENTS ->
                DenyReason.NOT_FOUND.takeUnless {
                    viewer.memberGuid in doodle.recipientGuids
                }
        }

    private fun onSiteDecision(proximity: Proximity?): AccessDecision =
        when {
            proximity == null -> AccessDecision.Deny(DenyReason.LOCATION_REQUIRED)
            proximity.trust == LocationTrust.REJECTED -> AccessDecision.Deny(DenyReason.LOCATION_UNTRUSTED)
            proximity.distanceMeters > DoodlePolicy.VIEW_RADIUS_METERS ->
                AccessDecision.Deny(
                    DenyReason.OUT_OF_VIEW_RADIUS,
                )
            else -> AccessDecision.Allow(Mode.ON_SITE)
        }
}
