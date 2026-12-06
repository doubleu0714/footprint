package io.doubleu0714.footprint.application.reaction

import io.doubleu0714.footprint.application.support.DomainEventOutbox
import io.doubleu0714.footprint.application.support.GuidGenerator
import io.doubleu0714.footprint.domain.doodle.LocationTrust
import io.doubleu0714.footprint.domain.doodle.Platform
import io.doubleu0714.footprint.domain.doodle.Reaction
import io.doubleu0714.footprint.domain.doodle.ReactionRepository
import io.doubleu0714.footprint.domain.doodle.event.ReactionEvent
import java.time.Clock
import java.time.Instant

/**
 * 반응 유스케이스. 흐름은 로드 → 도메인 메서드 호출 → 저장 → 이벤트 기록이다.
 *
 * - 고유 아이디와 현재 시각은 여기서 만들어 도메인 Command로 넘긴다(OI-C13).
 * - 이벤트는 엔터티가 아니라 이 서비스가 만든다(OI-C12). 이벤트 타입은 도메인 모듈의 [ReactionEvent]다.
 * - 트랜잭션 경계는 이 서비스의 메서드다. 인프라 계층을 만들 때 저장과 이벤트 기록을 한 트랜잭션으로 묶는다.
 */
class ReactionService(
    private val reactionRepository: ReactionRepository,
    private val eventOutbox: DomainEventOutbox,
    private val guidGenerator: GuidGenerator,
    private val clock: Clock,
) {
    /** [onSite]는 호출하는 쪽이 DoodleAccessPolicy로 판정한 결과다(location 컨텍스트가 생기면 이 서비스로 옮긴다). */
    data class AddCommand(
        val doodleGuid: String,
        val memberGuid: String,
        val type: Reaction.Type,
        val onSite: Boolean,
        val locationTrust: LocationTrust?,
        val platform: Platform,
    )

    data class RemoveCommand(
        val doodleGuid: String,
        val memberGuid: String,
        val type: Reaction.Type,
    )

    suspend fun add(command: AddCommand): Reaction {
        val now = Instant.now(clock)
        val reaction =
            Reaction
                .create(
                    Reaction.CreateCommand(
                        guid = guidGenerator.next(),
                        doodleGuid = command.doodleGuid,
                        memberGuid = command.memberGuid,
                        type = command.type,
                        onSite = command.onSite,
                        locationTrust = command.locationTrust,
                        platform = command.platform,
                        now = now,
                    ),
                ).getOrThrow()

        val saved = reactionRepository.save(reaction)
        eventOutbox.append(listOf(added(saved, now)))

        return saved
    }

    /** 반응이 없으면 아무 일도 하지 않는다(취소 요청은 멱등하다). */
    suspend fun remove(command: RemoveCommand) {
        val reaction = reactionRepository.find(command.doodleGuid, command.memberGuid, command.type) ?: return
        val now = Instant.now(clock)
        val removed = reaction.remove(Reaction.RemoveCommand(actorGuid = command.memberGuid, now = now)).getOrThrow()

        reactionRepository.delete(removed.guid)
        eventOutbox.append(listOf(removed(removed, now)))
    }

    private fun added(
        reaction: Reaction,
        now: Instant,
    ): ReactionEvent.ReactionAdded =
        ReactionEvent.ReactionAdded(reaction.guid, reaction.doodleGuid, reaction.memberGuid, reaction.type, now)

    private fun removed(
        reaction: Reaction,
        now: Instant,
    ): ReactionEvent.ReactionRemoved =
        ReactionEvent.ReactionRemoved(reaction.guid, reaction.doodleGuid, reaction.memberGuid, reaction.type, now)
}
