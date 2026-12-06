package io.doubleu0714.footprint.domain.doodle

import io.doubleu0714.footprint.domain.doodle.DoodleAccessPolicy.AccessDecision
import io.doubleu0714.footprint.domain.doodle.DoodleAccessPolicy.Mode

/**
 * DoodleCapabilityPolicy Domain Service
 * 열람이 허용된 Doodle에서 열람자가 지금 할 수 있는 행위를 판정한다 (spec/doodle-domain.md §6.2).
 * API는 이 결과를 그대로 HATEOAS 링크로 바꾼다. 링크와 실제 허용 여부가 어긋나지 않도록 판정은 여기 한 곳에만 둔다.
 */
object DoodleCapabilityPolicy {
    enum class Capability {
        EDIT,
        DELETE,
        COMMENT,
        LIKE,
        UNLIKE,
        MARK_VISITED,
        UNMARK_VISITED,
        OPEN_IN_APP,
        SHARE,
        REPORT,
        VIEW_REACTIONS,
    }

    /**
     * 열람자 정보. 비회원은 [memberGuid]가 null이다.
     * @param locationTrust 이번 요청의 위치 신뢰도. 위치를 보내지 않았으면 null
     * @param myReactions 열람자가 이 Doodle에 이미 남긴 반응
     */
    data class Viewer(
        val memberGuid: String?,
        val locked: Boolean,
        val platform: Platform,
        val locationTrust: LocationTrust?,
        val myReactions: Set<Reaction.Type>,
    )

    /** [access]는 DoodleAccessPolicy가 허용한 결과다. 허용되지 않은 Doodle에는 호출하지 않는다. */
    fun capabilities(
        doodle: Doodle,
        viewer: Viewer,
        access: AccessDecision.Allow,
    ): Set<Capability> {
        val isMember = viewer.memberGuid != null
        val isWriter = viewer.memberGuid == doodle.writerGuid
        val canWrite = isMember && !viewer.locked

        return buildSet {
            if (canWrite && isWriter) addAll(writerCapabilities(doodle))
            if (canWrite && doodle.commentsEnabled) add(Capability.COMMENT)
            if (canWrite) add(likeCapability(viewer))
            if (canWrite && !isWriter) visitedCapability(viewer, access)?.let(::add)
            if (doodle.visibility == Doodle.Visibility.PUBLIC) add(Capability.SHARE)
            if (isMember && !isWriter) add(Capability.REPORT)
        }
    }

    private fun writerCapabilities(doodle: Doodle): Set<Capability> =
        buildSet {
            if (doodle.status == Doodle.Status.ACTIVE) add(Capability.EDIT)
            if (doodle.status != Doodle.Status.DELETED) add(Capability.DELETE)
            add(Capability.VIEW_REACTIONS)
        }

    private fun likeCapability(viewer: Viewer): Capability =
        if (Reaction.Type.LIKE in viewer.myReactions) Capability.UNLIKE else Capability.LIKE

    private fun visitedCapability(
        viewer: Viewer,
        access: AccessDecision.Allow,
    ): Capability? {
        if (Reaction.Type.VISITED in viewer.myReactions) return Capability.UNMARK_VISITED
        val canMarkHere = access.mode == Mode.ON_SITE && viewer.locationTrust == LocationTrust.TRUSTED
        if (!canMarkHere) return null

        return if (viewer.platform.isApp) Capability.MARK_VISITED else Capability.OPEN_IN_APP
    }
}
