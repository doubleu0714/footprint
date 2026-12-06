package io.doubleu0714.footprint.domain.doodle

import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.LATER
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.NOW
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.OTHER
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.SEOUL
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.SEOUL_FUZZED
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.WRITER
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.createCommand
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.doodle
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.layer
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.mention
import io.doubleu0714.footprint.domain.doodle.DoodleFixtures.page
import io.doubleu0714.footprint.domain.doodle.event.DoodleEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DoodleCreateTest {
    @Test
    fun `생성하면 ACTIVE 상태이고 서버 시각과 생성 이벤트를 가진다`() {
        val doodle = Doodle.create(createCommand()).getOrThrow()

        assertEquals(Doodle.Status.ACTIVE, doodle.status)
        assertEquals(NOW, doodle.createdAt)
        assertEquals(SEOUL, doodle.displayLocation)
        assertTrue(doodle.events.single() is DoodleEvent.DoodleCreated)
    }

    @Test
    fun `Doodle 고유 아이디는 Command로 받은 값을 쓴다 (OI-C13)`() {
        val doodle = Doodle.create(createCommand(guid = "given-guid")).getOrThrow()

        assertEquals("given-guid", doodle.guid)
        assertTrue(Doodle.create(createCommand(guid = " ")).isFailure)
    }

    @Test
    fun `페이지 순서대로 index가 0부터 매겨진다`() {
        val doodle = Doodle.create(createCommand(pages = listOf(page(), page()))).getOrThrow()

        assertEquals(listOf(0, 1), doodle.pages.map { doodlePage -> doodlePage.index })
    }

    @Test
    fun `페이지가 없으면 실패한다`() {
        assertTrue(Doodle.create(createCommand(pages = emptyList())).isFailure)
    }

    @Test
    fun `페이지가 최대 개수를 넘으면 실패한다`() {
        val pages = List(DoodlePolicy.MAX_PAGES + 1) { page() }

        assertTrue(Doodle.create(createCommand(pages = pages)).isFailure)
    }

    @Test
    fun `텍스트 레이어가 하나도 없으면 실패한다`() {
        assertTrue(Doodle.create(createCommand(pages = listOf(page(*emptyArray())))).isFailure)
    }

    @Test
    fun `페이지당 텍스트 레이어 최대 개수를 넘으면 실패한다`() {
        val layers = Array(DoodlePolicy.MAX_LAYERS_PER_PAGE + 1) { layer() }

        assertTrue(Doodle.create(createCommand(pages = listOf(page(*layers)))).isFailure)
    }

    @Test
    fun `전체 텍스트 합계가 최대 길이를 넘으면 실패한다`() {
        val longText = "가".repeat(DoodlePolicy.MAX_LAYER_TEXT_LENGTH)
        val pages = List(DoodlePolicy.MAX_PAGES) { page(*Array(2) { layer(longText) }) }

        assertTrue(Doodle.create(createCommand(pages = pages)).isFailure)
    }

    @Test
    fun `위치 신뢰도가 REJECTED면 실패한다`() {
        assertTrue(Doodle.create(createCommand(locationTrust = LocationTrust.REJECTED)).isFailure)
    }

    @Test
    fun `웹에서는 작성할 수 없다 (INV-D08)`() {
        assertTrue(Doodle.create(createCommand(platform = Platform.WEB)).isFailure)
    }

    @Test
    fun `Android 앱에서 작성할 수 있다`() {
        assertTrue(Doodle.create(createCommand(platform = Platform.ANDROID)).isSuccess)
    }

    @Test
    fun `IANA 타임존이 아니면 실패한다`() {
        assertTrue(Doodle.create(createCommand(zoneId = "Mars/Olympus")).isFailure)
    }

    @Test
    fun `퍼징을 켜면 퍼징된 위치를 표시 위치로 쓴다`() {
        val doodle = Doodle.create(createCommand(fuzzed = true, fuzzedLocation = SEOUL_FUZZED)).getOrThrow()

        assertEquals(SEOUL_FUZZED, doodle.displayLocation)
        assertEquals(SEOUL, doodle.location)
    }

    @Test
    fun `퍼징을 켰는데 퍼징된 위치가 없으면 실패한다`() {
        assertTrue(Doodle.create(createCommand(fuzzed = true, fuzzedLocation = null)).isFailure)
    }

    @Test
    fun `RECIPIENTS인데 수신자가 없으면 실패한다`() {
        assertTrue(Doodle.create(createCommand(visibility = Doodle.Visibility.RECIPIENTS)).isFailure)
    }

    @Test
    fun `RECIPIENTS가 아닌데 수신자가 있으면 실패한다`() {
        assertTrue(Doodle.create(createCommand(recipientGuids = setOf(OTHER))).isFailure)
    }

    @Test
    fun `작성자 자신은 수신자가 될 수 없다`() {
        val command = createCommand(visibility = Doodle.Visibility.RECIPIENTS, recipientGuids = setOf(WRITER))

        assertTrue(Doodle.create(command).isFailure)
    }

    @Test
    fun `수신자를 지정하면 수신자 지정 이벤트가 발생한다`() {
        val command = createCommand(visibility = Doodle.Visibility.RECIPIENTS, recipientGuids = setOf(OTHER))

        val events = Doodle.create(command).getOrThrow().events

        val assigned = events.filterIsInstance<DoodleEvent.RecipientsAssigned>().single()
        assertEquals(setOf(OTHER), assigned.recipientGuids)
    }

    @Test
    fun `멘션은 중복을 제거하고 자기 자신은 이벤트를 만들지 않는다`() {
        val command = createCommand(mentions = listOf(mention(OTHER), mention(OTHER), mention(WRITER)))

        val doodle = Doodle.create(command).getOrThrow()

        assertEquals(listOf(OTHER, WRITER), doodle.mentions.map { mentioned -> mentioned.memberGuid })
        val mentionedEvents = doodle.events.filterIsInstance<DoodleEvent.Mentioned>()
        assertEquals(listOf(OTHER), mentionedEvents.map { event -> event.mentionedMemberGuid })
    }

    @Test
    fun `멘션이 최대 개수를 넘으면 실패한다`() {
        val mentions = List(DoodlePolicy.MAX_MENTIONS + 1) { index -> mention("m-$index") }

        assertTrue(Doodle.create(createCommand(mentions = mentions)).isFailure)
    }
}

class DoodleUpdateTextTest {
    private fun update(
        actor: String = WRITER,
        layers: Map<Int, List<TextLayer.CreateCommand>> = mapOf(0 to listOf(layer("수정된 낙서"))),
        mentions: List<Mention.CreateCommand> = emptyList(),
    ) = Doodle.UpdateTextLayersCommand(actorGuid = actor, layersByPage = layers, mentions = mentions, now = LATER)

    @Test
    fun `작성자는 텍스트 레이어를 바꿀 수 있다`() {
        val updated = doodle().updateTextLayers(update()).getOrThrow()

        assertEquals(
            "수정된 낙서",
            updated.pages[0]
                .textLayers
                .single()
                .text,
        )
        assertEquals(LATER, updated.updatedAt)
        assertTrue(updated.events.single() is DoodleEvent.DoodleTextUpdated)
    }

    @Test
    fun `작성자가 아니면 수정할 수 없다 (OI-B05)`() {
        assertTrue(doodle().updateTextLayers(update(actor = OTHER)).isFailure)
    }

    @Test
    fun `수정할 때도 전체 텍스트 길이를 검사한다 (OI-B01)`() {
        val longText = "가".repeat(DoodlePolicy.MAX_LAYER_TEXT_LENGTH)
        val start = Doodle.create(createCommand(pages = List(DoodlePolicy.MAX_PAGES) { page() })).getOrThrow()
        val layers = (0 until DoodlePolicy.MAX_PAGES).associateWith { List(2) { layer(longText) } }

        assertTrue(start.updateTextLayers(update(layers = layers)).isFailure)
    }

    @Test
    fun `없는 페이지를 지정하면 실패한다 (OI-B07)`() {
        assertTrue(doodle().updateTextLayers(update(layers = mapOf(3 to listOf(layer())))).isFailure)
    }

    @Test
    fun `모든 텍스트를 지우면 실패한다`() {
        assertTrue(doodle().updateTextLayers(update(layers = mapOf(0 to emptyList()))).isFailure)
    }

    @Test
    fun `새로 추가된 멘션에 대해서만 멘션 이벤트가 발생한다`() {
        val start =
            Doodle.create(createCommand(mentions = listOf(mention("a")))).getOrThrow().withoutEvents()

        val updated = start.updateTextLayers(update(mentions = listOf(mention("a"), mention("b")))).getOrThrow()

        val mentioned = updated.events.filterIsInstance<DoodleEvent.Mentioned>()
        assertEquals(listOf("b"), mentioned.map { event -> event.mentionedMemberGuid })
    }

    @Test
    fun `삭제된 Doodle은 수정할 수 없다`() {
        val deleted = doodle().delete(Doodle.DeleteCommand(actorGuid = WRITER, now = LATER)).getOrThrow()

        assertTrue(deleted.updateTextLayers(update()).isFailure)
    }

    @Test
    fun `숨겨진 Doodle은 수정할 수 없다`() {
        val hidden = doodle().hide(Doodle.ModerateCommand("action-1", LATER)).getOrThrow()

        assertTrue(hidden.updateTextLayers(update()).isFailure)
    }
}

class DoodleVisibilityTest {
    private fun change(
        visibility: Doodle.Visibility,
        recipients: Set<String> = emptySet(),
        actor: String = WRITER,
    ) = Doodle.ChangeVisibilityCommand(actor, visibility, recipients, LATER)

    @Test
    fun `공개 범위를 바꾸면 이벤트가 발생한다`() {
        val updated = doodle().changeVisibility(change(Doodle.Visibility.PRIVATE)).getOrThrow()

        assertEquals(Doodle.Visibility.PRIVATE, updated.visibility)
        val event = updated.events.single() as DoodleEvent.DoodleVisibilityChanged
        assertEquals(Doodle.Visibility.PUBLIC, event.previous)
    }

    @Test
    fun `같은 값으로 바꾸면 아무 일도 일어나지 않는다 (OI-B10)`() {
        val start = doodle()

        val updated = start.changeVisibility(change(Doodle.Visibility.PUBLIC)).getOrThrow()

        assertSame(start, updated)
    }

    @Test
    fun `추가된 수신자에게만 수신자 지정 이벤트가 발생한다`() {
        val start = doodle(Doodle.Visibility.RECIPIENTS, setOf("a"))

        val updated = start.changeVisibility(change(Doodle.Visibility.RECIPIENTS, setOf("a", "b"))).getOrThrow()

        val assigned = updated.events.filterIsInstance<DoodleEvent.RecipientsAssigned>().single()
        assertEquals(setOf("b"), assigned.recipientGuids)
    }

    @Test
    fun `수신자가 최대 수를 넘으면 실패한다`() {
        val recipients = (0..DoodlePolicy.MAX_RECIPIENTS).map { index -> "r-$index" }.toSet()

        assertTrue(doodle().changeVisibility(change(Doodle.Visibility.RECIPIENTS, recipients)).isFailure)
    }

    @Test
    fun `작성자가 아니면 바꿀 수 없다`() {
        assertTrue(doodle().changeVisibility(change(Doodle.Visibility.PRIVATE, actor = OTHER)).isFailure)
    }
}

class DoodleSettingsTest {
    @Test
    fun `퍼징을 켜면 표시 위치가 바뀌고 이벤트가 발생한다`() {
        val updated =
            doodle()
                .changeFuzzing(
                    Doodle.ChangeFuzzingCommand(WRITER, fuzzed = true, fuzzedLocation = SEOUL_FUZZED, now = LATER),
                ).getOrThrow()

        assertEquals(SEOUL_FUZZED, updated.displayLocation)
        assertTrue(updated.events.single() is DoodleEvent.DoodleDisplayLocationChanged)
    }

    @Test
    fun `퍼징을 끄면 실제 위치가 표시 위치가 된다`() {
        val fuzzed =
            Doodle.create(createCommand(fuzzed = true, fuzzedLocation = SEOUL_FUZZED)).getOrThrow().withoutEvents()

        val updated =
            fuzzed.changeFuzzing(
                Doodle.ChangeFuzzingCommand(WRITER, fuzzed = false, fuzzedLocation = null, now = LATER),
            )

        assertEquals(SEOUL, updated.getOrThrow().displayLocation)
    }

    @Test
    fun `장소를 태깅하고 해제할 수 있다`() {
        val tagged = doodle().changePlace(Doodle.ChangePlaceCommand(WRITER, "place-1", LATER)).getOrThrow()
        val untagged = tagged.changePlace(Doodle.ChangePlaceCommand(WRITER, null, LATER)).getOrThrow()

        assertEquals("place-1", tagged.placeGuid)
        assertEquals(null, untagged.placeGuid)
    }

    @Test
    fun `댓글 허용 여부를 바꿀 수 있다`() {
        val updated =
            doodle().setCommentsEnabled(Doodle.SetCommentsEnabledCommand(WRITER, enabled = false, now = LATER))

        assertEquals(false, updated.getOrThrow().commentsEnabled)
    }

    @Test
    fun `작성자가 아니면 설정을 바꿀 수 없다`() {
        assertTrue(doodle().changePlace(Doodle.ChangePlaceCommand(OTHER, "place-1", LATER)).isFailure)
        assertTrue(doodle().setCommentsEnabled(Doodle.SetCommentsEnabledCommand(OTHER, false, LATER)).isFailure)
    }
}

class DoodleLifecycleTest {
    @Test
    fun `작성자는 삭제할 수 있다`() {
        val deleted = doodle().delete(Doodle.DeleteCommand(actorGuid = WRITER, now = LATER)).getOrThrow()

        assertEquals(Doodle.Status.DELETED, deleted.status)
        val event = deleted.events.single() as DoodleEvent.DoodleDeleted
        assertEquals(false, event.byAdmin)
    }

    @Test
    fun `작성자가 아니면 삭제할 수 없다`() {
        assertTrue(doodle().delete(Doodle.DeleteCommand(actorGuid = OTHER, now = LATER)).isFailure)
    }

    @Test
    fun `관리자는 사유와 함께 삭제할 수 있다`() {
        val command = Doodle.DeleteCommand(actorGuid = "admin", byAdmin = true, reason = "불법 촬영물", now = LATER)

        assertTrue(doodle().delete(command).isSuccess)
    }

    @Test
    fun `관리자가 사유 없이 삭제하면 실패한다`() {
        val command = Doodle.DeleteCommand(actorGuid = "admin", byAdmin = true, reason = " ", now = LATER)

        assertTrue(doodle().delete(command).isFailure)
    }

    @Test
    fun `이미 삭제된 Doodle은 다시 삭제할 수 없다`() {
        val deleted = doodle().delete(Doodle.DeleteCommand(actorGuid = WRITER, now = LATER)).getOrThrow()

        assertTrue(deleted.delete(Doodle.DeleteCommand(actorGuid = WRITER, now = LATER)).isFailure)
    }

    @Test
    fun `숨겨진 Doodle도 작성자는 삭제할 수 있다`() {
        val hidden = doodle().hide(Doodle.ModerateCommand("action-1", LATER)).getOrThrow()

        assertTrue(hidden.delete(Doodle.DeleteCommand(actorGuid = WRITER, now = LATER)).isSuccess)
    }

    @Test
    fun `숨김과 복구`() {
        val hidden = doodle().hide(Doodle.ModerateCommand("action-1", LATER)).getOrThrow()
        val restored = hidden.withoutEvents().restore(Doodle.ModerateCommand("action-2", LATER)).getOrThrow()

        assertEquals(Doodle.Status.HIDDEN, hidden.status)
        assertEquals(Doodle.Status.ACTIVE, restored.status)
        assertTrue(restored.events.single() is DoodleEvent.DoodleRestored)
    }

    @Test
    fun `ACTIVE가 아니면 숨길 수 없고 HIDDEN이 아니면 복구할 수 없다`() {
        val hidden = doodle().hide(Doodle.ModerateCommand("action-1", LATER)).getOrThrow()

        assertTrue(hidden.hide(Doodle.ModerateCommand("action-2", LATER)).isFailure)
        assertTrue(doodle().restore(Doodle.ModerateCommand("action-2", LATER)).isFailure)
    }
}

class DoodleReconstituteTest {
    @Test
    fun `저장된 상태로 복원하면 이벤트 없이 같은 값을 가진다`() {
        val original = doodle()

        val restored = Doodle.reconstitute(original.toReconstituteCommand()).getOrThrow()

        assertEquals(original, restored)
        assertTrue(restored.events.isEmpty())
    }
}
