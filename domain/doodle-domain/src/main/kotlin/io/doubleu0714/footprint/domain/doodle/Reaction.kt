package io.doubleu0714.footprint.domain.doodle

import java.time.Instant
import kotlin.ConsistentCopyVisibility

/**
 * Reaction Aggregate Root
 * Doodle에 대한 회원의 반응. 개수 제한이 없고 동시에 쓰이므로 Doodle과 분리한다.
 * (doodleGuid, memberGuid, type)의 유일성은 저장소의 유니크 제약으로 강제한다.
 *
 * 이벤트(ReactionAdded, ReactionRemoved)는 애플리케이션 서비스가 만든다. 엔터티는 새 상태만 돌려준다.
 */
@ConsistentCopyVisibility
data class Reaction private constructor(
    val guid: String,
    val doodleGuid: String,
    val memberGuid: String,
    val type: Type,
    val createdAt: Instant,
) {
    enum class Type { LIKE, VISITED }

    /**
     * [guid]는 애플리케이션 서비스가 만들어 넘긴다.
     * [onSite]는 DoodleAccessPolicy가 ON_SITE로 허용했는지 여부다.
     */
    data class CreateCommand(
        val guid: String,
        val doodleGuid: String,
        val memberGuid: String,
        val type: Type,
        val onSite: Boolean,
        val locationTrust: LocationTrust?,
        val platform: Platform,
        val now: Instant,
    )

    data class RemoveCommand(
        val actorGuid: String,
        val now: Instant,
    )

    /** 반응은 하드 삭제한다. 본인인지 검사한 뒤 지울 반응을 그대로 돌려주고, 애플리케이션 서비스가 행을 지운다. */
    fun remove(command: RemoveCommand): Result<Reaction> =
        runCatching {
            require(command.actorGuid == memberGuid) { "본인의 반응만 취소할 수 있습니다." }

            this
        }

    companion object {
        fun create(command: CreateCommand): Result<Reaction> =
            runCatching {
                require(command.guid.isNotBlank()) { "반응 고유 아이디는 공백일 수 없습니다." }
                require(command.doodleGuid.isNotBlank()) { "Doodle 고유 아이디는 공백일 수 없습니다." }
                require(command.memberGuid.isNotBlank()) { "회원 고유 아이디는 공백일 수 없습니다." }
                if (command.type == Type.VISITED) {
                    require(command.platform.isApp) { "다녀감은 앱에서만 남길 수 있습니다." }
                    require(command.onSite) { "다녀감은 현장에서만 남길 수 있습니다." }
                    require(command.locationTrust == LocationTrust.TRUSTED) { "신뢰할 수 있는 위치에서만 다녀감을 남길 수 있습니다." }
                }

                Reaction(
                    guid = command.guid,
                    doodleGuid = command.doodleGuid,
                    memberGuid = command.memberGuid,
                    type = command.type,
                    createdAt = command.now,
                )
            }
    }
}
