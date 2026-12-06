package io.doubleu0714.footprint.domain.doodle

import io.doubleu0714.footprint.domain.doodle.event.ReactionEvent
import java.time.Instant
import java.util.UUID
import kotlin.ConsistentCopyVisibility

/**
 * Reaction Aggregate Root
 * Doodle에 대한 회원의 반응. 개수 제한이 없고 동시에 쓰이므로 Doodle과 분리한다.
 * (doodleGuid, memberGuid, type)의 유일성은 저장소의 유니크 제약으로 강제한다.
 */
@ConsistentCopyVisibility
data class Reaction private constructor(
    val guid: String,
    val doodleGuid: String,
    val memberGuid: String,
    val type: Type,
    val createdAt: Instant,
    val events: List<ReactionEvent>,
) {
    enum class Type { LIKE, VISITED }

    /** [onSite]는 DoodleAccessPolicy가 ON_SITE로 허용했는지 여부다. */
    data class CreateCommand(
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

    /** 반응은 하드 삭제한다. 저장소에서 지운 뒤 돌려받은 이벤트를 발행한다. */
    fun remove(command: RemoveCommand): Result<ReactionEvent.ReactionRemoved> =
        runCatching {
            require(command.actorGuid == memberGuid) { "본인의 반응만 취소할 수 있습니다." }

            ReactionEvent.ReactionRemoved(guid, doodleGuid, memberGuid, type, command.now)
        }

    fun withoutEvents(): Reaction = copy(events = emptyList())

    companion object {
        fun create(command: CreateCommand): Result<Reaction> =
            runCatching {
                require(command.doodleGuid.isNotBlank()) { "Doodle 고유 아이디는 공백일 수 없습니다." }
                require(command.memberGuid.isNotBlank()) { "회원 고유 아이디는 공백일 수 없습니다." }
                if (command.type == Type.VISITED) {
                    require(command.platform.isApp) { "다녀감은 앱에서만 남길 수 있습니다." }
                    require(command.onSite) { "다녀감은 현장에서만 남길 수 있습니다." }
                    require(command.locationTrust == LocationTrust.TRUSTED) { "신뢰할 수 있는 위치에서만 다녀감을 남길 수 있습니다." }
                }

                val guid = UUID.randomUUID().toString()
                Reaction(
                    guid = guid,
                    doodleGuid = command.doodleGuid,
                    memberGuid = command.memberGuid,
                    type = command.type,
                    createdAt = command.now,
                    events =
                        listOf(
                            ReactionEvent.ReactionAdded(
                                guid,
                                command.doodleGuid,
                                command.memberGuid,
                                command.type,
                                command.now,
                            ),
                        ),
                )
            }
    }
}
