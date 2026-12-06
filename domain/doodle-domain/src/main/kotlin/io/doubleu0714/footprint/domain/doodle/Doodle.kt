package io.doubleu0714.footprint.domain.doodle

import io.doubleu0714.footprint.domain.doodle.event.DoodleEvent
import java.time.Instant
import java.time.ZoneId
import kotlin.ConsistentCopyVisibility

/**
 * Doodle Aggregate Root
 * 회원이 특정 위치에서 배경 미디어 위에 텍스트를 써서 남기는 낙서 (spec/doodle-domain.md)
 *
 * 행위로 생긴 도메인 이벤트는 [events]에 쌓인다. 애플리케이션 서비스는 저장 후 이벤트를 발행하고
 * [withoutEvents]로 비운다.
 */
@ConsistentCopyVisibility
data class Doodle private constructor(
    val guid: String,
    val writerGuid: String,
    val pages: List<DoodlePage>,
    val location: GeoPoint,
    val fuzzed: Boolean,
    val displayLocation: GeoPoint,
    val locationTrust: LocationTrust,
    val zoneId: String,
    val visibility: Visibility,
    val recipientGuids: Set<String>,
    val placeGuid: String?,
    val commentsEnabled: Boolean,
    val mentions: List<Mention>,
    val status: Status,
    val createdAt: Instant,
    val updatedAt: Instant,
    val clientCapturedAt: Instant?,
    val version: Long,
    val events: List<DoodleEvent>,
) {
    enum class Visibility { PUBLIC, FOLLOWERS, RECIPIENTS, PRIVATE }

    enum class Status { ACTIVE, HIDDEN, DELETED }

    /** [guid]는 애플리케이션 서비스가 만들어 넘긴다(도메인은 ID를 생성하지 않는다). */
    data class CreateCommand(
        val guid: String,
        val writerGuid: String,
        val platform: Platform,
        val pages: List<DoodlePage.CreateCommand>,
        val location: GeoPoint,
        val locationTrust: LocationTrust,
        val zoneId: String,
        val fuzzed: Boolean,
        val fuzzedLocation: GeoPoint?,
        val visibility: Visibility,
        val recipientGuids: Set<String>,
        val placeGuid: String?,
        val mentions: List<Mention.CreateCommand>,
        val clientCapturedAt: Instant?,
        val now: Instant,
    )

    /** [layersByPage]에 있는 페이지만 텍스트 레이어를 통째로 바꾼다. [mentions]는 바뀐 뒤의 전체 멘션이다. */
    data class UpdateTextLayersCommand(
        val actorGuid: String,
        val layersByPage: Map<Int, List<TextLayer.CreateCommand>>,
        val mentions: List<Mention.CreateCommand>,
        val now: Instant,
    )

    data class ChangeVisibilityCommand(
        val actorGuid: String,
        val visibility: Visibility,
        val recipientGuids: Set<String>,
        val now: Instant,
    )

    /** [fuzzedLocation]은 location 컨텍스트의 LocationFuzzer가 계산한 값이다. */
    data class ChangeFuzzingCommand(
        val actorGuid: String,
        val fuzzed: Boolean,
        val fuzzedLocation: GeoPoint?,
        val now: Instant,
    )

    /** [placeGuid]가 null이면 태그를 해제한다. 거리 검증은 애플리케이션 서비스가 한다. */
    data class ChangePlaceCommand(
        val actorGuid: String,
        val placeGuid: String?,
        val now: Instant,
    )

    data class SetCommentsEnabledCommand(
        val actorGuid: String,
        val enabled: Boolean,
        val now: Instant,
    )

    /** [byAdmin]은 애플리케이션 계층이 권한을 확인한 뒤에만 true로 넘긴다. */
    data class DeleteCommand(
        val actorGuid: String,
        val byAdmin: Boolean = false,
        val reason: String? = null,
        val now: Instant,
    )

    data class ModerateCommand(
        val moderationActionGuid: String,
        val now: Instant,
    )

    data class ReconstituteCommand(
        val guid: String,
        val writerGuid: String,
        val pages: List<DoodlePage>,
        val location: GeoPoint,
        val fuzzed: Boolean,
        val displayLocation: GeoPoint,
        val locationTrust: LocationTrust,
        val zoneId: String,
        val visibility: Visibility,
        val recipientGuids: Set<String>,
        val placeGuid: String?,
        val commentsEnabled: Boolean,
        val mentions: List<Mention>,
        val status: Status,
        val createdAt: Instant,
        val updatedAt: Instant,
        val clientCapturedAt: Instant?,
        val version: Long,
    )

    fun updateTextLayers(command: UpdateTextLayersCommand): Result<Doodle> =
        runCatching {
            requireEditableBy(command.actorGuid)
            val pageIndexes = pages.map { page -> page.index }.toSet()
            require(pageIndexes.containsAll(command.layersByPage.keys)) { "존재하지 않는 페이지입니다." }

            val updatedPages =
                pages.map { page ->
                    command.layersByPage[page.index]?.let { layers -> page.replaceTextLayers(layers).getOrThrow() }
                        ?: page
                }
            val updatedMentions = createMentions(command.mentions)
            validateContent(updatedPages, updatedMentions)

            val addedMentions =
                updatedMentions.filterNot { mention ->
                    mentions.any { existing ->
                        existing.memberGuid ==
                            mention.memberGuid
                    }
                }
            val newEvents =
                listOf(DoodleEvent.DoodleTextUpdated(guid, writerGuid, command.now)) +
                    mentionedEvents(guid, writerGuid, addedMentions, command.now)

            copy(pages = updatedPages, mentions = updatedMentions, updatedAt = command.now, events = events + newEvents)
        }

    fun changeVisibility(command: ChangeVisibilityCommand): Result<Doodle> =
        runCatching {
            requireEditableBy(command.actorGuid)
            if (command.visibility == visibility && command.recipientGuids == recipientGuids) return@runCatching this
            validateAudience(command.visibility, command.recipientGuids, writerGuid)

            val addedRecipients = command.recipientGuids - recipientGuids
            val newEvents =
                listOfNotNull(
                    DoodleEvent
                        .DoodleVisibilityChanged(guid, visibility, command.visibility, command.now)
                        .takeIf { command.visibility != visibility },
                    DoodleEvent
                        .RecipientsAssigned(guid, writerGuid, addedRecipients, displayLocation, command.now)
                        .takeIf { addedRecipients.isNotEmpty() },
                )

            copy(
                visibility = command.visibility,
                recipientGuids = command.recipientGuids,
                updatedAt = command.now,
                events = events + newEvents,
            )
        }

    fun changeFuzzing(command: ChangeFuzzingCommand): Result<Doodle> =
        runCatching {
            requireEditableBy(command.actorGuid)
            val newDisplayLocation = resolveDisplayLocation(command.fuzzed, command.fuzzedLocation, location)
            if (command.fuzzed == fuzzed && newDisplayLocation == displayLocation) return@runCatching this

            copy(
                fuzzed = command.fuzzed,
                displayLocation = newDisplayLocation,
                updatedAt = command.now,
                events = events + DoodleEvent.DoodleDisplayLocationChanged(guid, newDisplayLocation, command.now),
            )
        }

    fun changePlace(command: ChangePlaceCommand): Result<Doodle> =
        runCatching {
            requireEditableBy(command.actorGuid)
            require(command.placeGuid == null || command.placeGuid.isNotBlank()) { "장소 고유 아이디는 공백일 수 없습니다." }
            if (command.placeGuid == placeGuid) return@runCatching this

            copy(placeGuid = command.placeGuid, updatedAt = command.now)
        }

    fun setCommentsEnabled(command: SetCommentsEnabledCommand): Result<Doodle> =
        runCatching {
            requireEditableBy(command.actorGuid)
            if (command.enabled == commentsEnabled) return@runCatching this

            copy(commentsEnabled = command.enabled, updatedAt = command.now)
        }

    fun delete(command: DeleteCommand): Result<Doodle> =
        runCatching {
            check(status != Status.DELETED) { "이미 삭제된 Doodle입니다." }
            if (command.byAdmin) {
                require(!command.reason.isNullOrBlank()) { "관리자 삭제에는 사유가 필요합니다." }
            } else {
                requireWriter(command.actorGuid)
            }

            copy(
                status = Status.DELETED,
                updatedAt = command.now,
                events = events + DoodleEvent.DoodleDeleted(guid, writerGuid, command.byAdmin, command.now),
            )
        }

    fun hide(command: ModerateCommand): Result<Doodle> =
        runCatching {
            check(status == Status.ACTIVE) { "활성 상태의 Doodle만 숨길 수 있습니다." }

            copy(
                status = Status.HIDDEN,
                updatedAt = command.now,
                events = events + DoodleEvent.DoodleHidden(guid, command.moderationActionGuid, command.now),
            )
        }

    fun restore(command: ModerateCommand): Result<Doodle> =
        runCatching {
            check(status == Status.HIDDEN) { "숨겨진 Doodle만 복구할 수 있습니다." }

            copy(
                status = Status.ACTIVE,
                updatedAt = command.now,
                events = events + DoodleEvent.DoodleRestored(guid, command.moderationActionGuid, command.now),
            )
        }

    /** 발행을 마친 이벤트를 비운 사본을 돌려준다. */
    fun withoutEvents(): Doodle = copy(events = emptyList())

    fun toReconstituteCommand(): ReconstituteCommand =
        ReconstituteCommand(
            guid = guid,
            writerGuid = writerGuid,
            pages = pages,
            location = location,
            fuzzed = fuzzed,
            displayLocation = displayLocation,
            locationTrust = locationTrust,
            zoneId = zoneId,
            visibility = visibility,
            recipientGuids = recipientGuids,
            placeGuid = placeGuid,
            commentsEnabled = commentsEnabled,
            mentions = mentions,
            status = status,
            createdAt = createdAt,
            updatedAt = updatedAt,
            clientCapturedAt = clientCapturedAt,
            version = version,
        )

    private fun requireWriter(actorGuid: String) {
        require(actorGuid == writerGuid) { "작성자만 할 수 있는 작업입니다." }
    }

    private fun requireEditableBy(actorGuid: String) {
        requireWriter(actorGuid)
        check(status == Status.ACTIVE) { "활성 상태의 Doodle만 수정할 수 있습니다." }
    }

    companion object {
        fun create(command: CreateCommand): Result<Doodle> =
            runCatching {
                require(command.guid.isNotBlank()) { "Doodle 고유 아이디는 공백일 수 없습니다." }
                require(command.writerGuid.isNotBlank()) { "작성자 고유 아이디는 공백일 수 없습니다." }
                require(command.platform.isApp) { "Doodle은 앱에서만 작성할 수 있습니다." }
                require(command.locationTrust != LocationTrust.REJECTED) { "신뢰할 수 없는 위치에서는 작성할 수 없습니다." }
                requireZoneId(command.zoneId)
                require(command.pages.size in 1..DoodlePolicy.MAX_PAGES) {
                    "페이지는 1개 이상 ${DoodlePolicy.MAX_PAGES}개 이하여야 합니다."
                }

                val pages = command.pages.mapIndexed { index, page -> DoodlePage.create(index, page).getOrThrow() }
                val mentions = createMentions(command.mentions)
                validateContent(pages, mentions)
                validateAudience(command.visibility, command.recipientGuids, command.writerGuid)

                newDoodle(command, pages, mentions)
            }

        fun reconstitute(command: ReconstituteCommand): Result<Doodle> =
            runCatching {
                requireZoneId(command.zoneId)
                validateContent(command.pages, command.mentions)
                validateAudience(command.visibility, command.recipientGuids, command.writerGuid)

                with(command) {
                    Doodle(
                        guid,
                        writerGuid,
                        pages,
                        location,
                        fuzzed,
                        displayLocation,
                        locationTrust,
                        zoneId,
                        visibility,
                        recipientGuids,
                        placeGuid,
                        commentsEnabled,
                        mentions,
                        status,
                        createdAt,
                        updatedAt,
                        clientCapturedAt,
                        version,
                        events = emptyList(),
                    )
                }
            }

        private fun newDoodle(
            command: CreateCommand,
            pages: List<DoodlePage>,
            mentions: List<Mention>,
        ): Doodle {
            val guid = command.guid
            val displayLocation = resolveDisplayLocation(command.fuzzed, command.fuzzedLocation, command.location)

            return Doodle(
                guid = guid,
                writerGuid = command.writerGuid,
                pages = pages,
                location = command.location,
                fuzzed = command.fuzzed,
                displayLocation = displayLocation,
                locationTrust = command.locationTrust,
                zoneId = command.zoneId,
                visibility = command.visibility,
                recipientGuids = command.recipientGuids,
                placeGuid = command.placeGuid,
                commentsEnabled = true,
                mentions = mentions,
                status = Status.ACTIVE,
                createdAt = command.now,
                updatedAt = command.now,
                clientCapturedAt = command.clientCapturedAt,
                version = 0,
                events = creationEvents(guid, command, displayLocation, mentions),
            )
        }

        private fun creationEvents(
            guid: String,
            command: CreateCommand,
            displayLocation: GeoPoint,
            mentions: List<Mention>,
        ): List<DoodleEvent> {
            val created =
                DoodleEvent.DoodleCreated(
                    guid,
                    command.writerGuid,
                    command.visibility,
                    displayLocation,
                    command.placeGuid,
                    command.now,
                )
            val assigned =
                DoodleEvent
                    .RecipientsAssigned(guid, command.writerGuid, command.recipientGuids, displayLocation, command.now)
                    .takeIf { command.recipientGuids.isNotEmpty() }

            return listOfNotNull(created, assigned) + mentionedEvents(guid, command.writerGuid, mentions, command.now)
        }

        private fun mentionedEvents(
            doodleGuid: String,
            writerGuid: String,
            mentions: List<Mention>,
            now: Instant,
        ): List<DoodleEvent> =
            mentions
                .filterNot { mention -> mention.memberGuid == writerGuid }
                .map { mention -> DoodleEvent.Mentioned(doodleGuid, writerGuid, mention.memberGuid, now) }

        private fun createMentions(commands: List<Mention.CreateCommand>): List<Mention> =
            commands
                .map { mention -> Mention.create(mention).getOrThrow() }
                .distinctBy { mention -> mention.memberGuid }

        private fun validateContent(
            pages: List<DoodlePage>,
            mentions: List<Mention>,
        ) {
            require(pages.size in 1..DoodlePolicy.MAX_PAGES) { "페이지는 1개 이상 ${DoodlePolicy.MAX_PAGES}개 이하여야 합니다." }
            require(pages.sumOf { page -> page.textLayers.size } >= 1) { "텍스트 레이어가 1개 이상 있어야 합니다." }
            require(pages.sumOf { page -> page.textLength } <= DoodlePolicy.MAX_TOTAL_TEXT_LENGTH) {
                "전체 텍스트는 ${DoodlePolicy.MAX_TOTAL_TEXT_LENGTH}자를 초과할 수 없습니다."
            }
            require(mentions.size <= DoodlePolicy.MAX_MENTIONS) { "멘션은 최대 ${DoodlePolicy.MAX_MENTIONS}명입니다." }
        }

        private fun validateAudience(
            visibility: Visibility,
            recipientGuids: Set<String>,
            writerGuid: String,
        ) {
            if (visibility != Visibility.RECIPIENTS) {
                require(recipientGuids.isEmpty()) { "수신자는 RECIPIENTS 공개 범위에서만 지정할 수 있습니다." }
                return
            }
            require(recipientGuids.size in 1..DoodlePolicy.MAX_RECIPIENTS) {
                "수신자는 1명 이상 ${DoodlePolicy.MAX_RECIPIENTS}명 이하여야 합니다."
            }
            require(recipientGuids.none { recipient -> recipient.isBlank() }) { "수신자 고유 아이디는 공백일 수 없습니다." }
            require(writerGuid !in recipientGuids) { "작성자는 수신자가 될 수 없습니다." }
        }

        private fun resolveDisplayLocation(
            fuzzed: Boolean,
            fuzzedLocation: GeoPoint?,
            location: GeoPoint,
        ): GeoPoint {
            if (!fuzzed) {
                require(fuzzedLocation == null) { "퍼징을 끈 상태에서는 퍼징 위치를 지정할 수 없습니다." }
                return location
            }

            return requireNotNull(fuzzedLocation) { "퍼징을 켜면 퍼징된 위치가 필요합니다." }
        }

        private fun requireZoneId(zoneId: String) {
            require(zoneId in ZoneId.getAvailableZoneIds()) { "IANA 타임존이 아닙니다: $zoneId" }
        }
    }
}
