package io.doubleu0714.footprint.domain.comment

import io.doubleu0714.footprint.domain.comment.event.CommentEvent
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val DOODLE = "doodle-1"
private const val DOODLE_WRITER = "doodle-writer"
private const val WRITER = "comment-writer"
private const val OTHER = "other"
private val NOW: Instant = Instant.parse("2026-11-29T11:00:00Z")
private val LATER: Instant = NOW.plusSeconds(60)

private fun mention(memberGuid: String) =
    Mention.CreateCommand(memberGuid = memberGuid, handleAtWrite = "h-$memberGuid")

private const val COMMENT = "comment-1"

private fun createCommand(
    guid: String = COMMENT,
    message: String = "저도 어제 다녀왔어요",
    parent: Comment.ParentRef? = null,
    mentions: List<Mention.CreateCommand> = emptyList(),
    commentsEnabled: Boolean = true,
) = Comment.CreateCommand(
    guid = guid,
    doodleGuid = DOODLE,
    doodleWriterGuid = DOODLE_WRITER,
    commentsEnabled = commentsEnabled,
    parent = parent,
    writerGuid = WRITER,
    message = message,
    mentions = mentions,
    now = NOW,
)

private fun comment(): Comment = Comment.create(createCommand()).getOrThrow().withoutEvents()

class CommentCreateTest {
    @Test
    fun `댓글 고유 아이디는 Command로 받은 값을 쓴다 (OI-C13)`() {
        val comment = Comment.create(createCommand(guid = "given-guid")).getOrThrow()

        assertEquals("given-guid", comment.guid)
    }

    @Test
    fun `댓글 고유 아이디가 공백이면 실패한다`() {
        assertTrue(Comment.create(createCommand(guid = " ")).isFailure)
    }

    @Test
    fun `댓글은 작성자를 가지고 생성 이벤트를 발행한다 (OI-B03)`() {
        val comment = Comment.create(createCommand()).getOrThrow()

        assertEquals(WRITER, comment.writerGuid)
        assertNull(comment.parentGuid)
        assertEquals(NOW, comment.createdAt)
        val created = comment.events.single() as CommentEvent.CommentCreated
        assertEquals(DOODLE_WRITER, created.doodleWriterGuid)
    }

    @Test
    fun `최상위 댓글에 답글을 달 수 있다`() {
        val parent = Comment.ParentRef(guid = "parent-1", doodleGuid = DOODLE, writerGuid = OTHER, isTopLevel = true)

        val reply = Comment.create(createCommand(parent = parent)).getOrThrow()

        assertEquals("parent-1", reply.parentGuid)
        val created = reply.events.single() as CommentEvent.CommentCreated
        assertEquals(OTHER, created.parentWriterGuid)
    }

    @Test
    fun `답글에 답글을 달 수 없다`() {
        val parent = Comment.ParentRef(guid = "reply-1", doodleGuid = DOODLE, writerGuid = OTHER, isTopLevel = false)

        assertTrue(Comment.create(createCommand(parent = parent)).isFailure)
    }

    @Test
    fun `다른 Doodle의 댓글에는 답글을 달 수 없다`() {
        val parent =
            Comment.ParentRef(
                guid = "parent-1",
                doodleGuid = "doodle-2",
                writerGuid = OTHER,
                isTopLevel = true,
            )

        assertTrue(Comment.create(createCommand(parent = parent)).isFailure)
    }

    @Test
    fun `댓글이 막힌 Doodle에는 쓸 수 없다`() {
        assertTrue(Comment.create(createCommand(commentsEnabled = false)).isFailure)
    }

    @Test
    fun `공백 메시지는 실패한다`() {
        assertTrue(Comment.create(createCommand(message = "  ")).isFailure)
    }

    @Test
    fun `메시지가 최대 길이를 넘으면 실패한다 (OI-B04)`() {
        val message = "가".repeat(CommentPolicy.MAX_MESSAGE_LENGTH + 1)

        assertTrue(Comment.create(createCommand(message = message)).isFailure)
    }

    @Test
    fun `멘션은 중복을 제거하고 자기 자신에게는 이벤트를 만들지 않는다`() {
        val comment = Comment.create(createCommand(mentions = listOf(mention(OTHER), mention(OTHER), mention(WRITER))))

        val mentioned = comment.getOrThrow().events.filterIsInstance<CommentEvent.Mentioned>()
        assertEquals(listOf(OTHER), mentioned.map { event -> event.mentionedMemberGuid })
    }

    @Test
    fun `멘션이 최대 개수를 넘으면 실패한다`() {
        val mentions = List(CommentPolicy.MAX_MENTIONS + 1) { index -> mention("m-$index") }

        assertTrue(Comment.create(createCommand(mentions = mentions)).isFailure)
    }
}

class CommentEditTest {
    private fun edit(
        actor: String = WRITER,
        message: String = "수정했어요",
        mentions: List<Mention.CreateCommand> = emptyList(),
    ) = Comment.EditCommand(actorGuid = actor, message = message, mentions = mentions, now = LATER)

    @Test
    fun `작성자는 수정할 수 있다`() {
        val edited = comment().edit(edit()).getOrThrow()

        assertEquals("수정했어요", edited.message)
        assertTrue(edited.edited)
        assertEquals(LATER, edited.updatedAt)
        assertTrue(edited.events.single() is CommentEvent.CommentEdited)
    }

    @Test
    fun `작성자가 아니면 수정할 수 없다 (OI-B05)`() {
        assertTrue(comment().edit(edit(actor = OTHER)).isFailure)
    }

    @Test
    fun `수정할 때도 길이를 검사한다 (OI-B04)`() {
        val message = "가".repeat(CommentPolicy.MAX_MESSAGE_LENGTH + 1)

        assertTrue(comment().edit(edit(message = message)).isFailure)
    }

    @Test
    fun `내용이 같으면 아무 일도 일어나지 않는다`() {
        val start = comment()

        assertSame(start, start.edit(edit(message = start.message)).getOrThrow())
    }

    @Test
    fun `새로 추가된 멘션에만 이벤트가 발생한다`() {
        val start = Comment.create(createCommand(mentions = listOf(mention("a")))).getOrThrow().withoutEvents()

        val edited = start.edit(edit(mentions = listOf(mention("a"), mention("b")))).getOrThrow()

        val mentioned = edited.events.filterIsInstance<CommentEvent.Mentioned>()
        assertEquals(listOf("b"), mentioned.map { event -> event.mentionedMemberGuid })
    }

    @Test
    fun `삭제된 댓글은 수정할 수 없다`() {
        val deleted = comment().delete(Comment.DeleteCommand(WRITER, DOODLE_WRITER, isAdmin = false, now = LATER))

        assertTrue(deleted.getOrThrow().edit(edit()).isFailure)
    }
}

class CommentDeleteTest {
    private fun delete(
        actor: String,
        isAdmin: Boolean = false,
    ) = Comment.DeleteCommand(actorGuid = actor, doodleWriterGuid = DOODLE_WRITER, isAdmin = isAdmin, now = LATER)

    @Test
    fun `작성자가 삭제하면 WRITER로 기록된다`() {
        val deleted = comment().delete(delete(WRITER)).getOrThrow()

        assertEquals(Comment.Status.DELETED, deleted.status)
        assertEquals(Comment.DeletedBy.WRITER, deleted.deletedBy)
        assertTrue(deleted.events.single() is CommentEvent.CommentDeleted)
    }

    @Test
    fun `Doodle 작성자는 남의 댓글을 삭제할 수 있다`() {
        assertEquals(Comment.DeletedBy.DOODLE_OWNER, comment().delete(delete(DOODLE_WRITER)).getOrThrow().deletedBy)
    }

    @Test
    fun `관리자는 삭제할 수 있다`() {
        assertEquals(Comment.DeletedBy.ADMIN, comment().delete(delete("admin", isAdmin = true)).getOrThrow().deletedBy)
    }

    @Test
    fun `관계없는 회원은 삭제할 수 없다`() {
        assertTrue(comment().delete(delete(OTHER)).isFailure)
    }

    @Test
    fun `이미 삭제된 댓글은 다시 삭제할 수 없다`() {
        val deleted = comment().delete(delete(WRITER)).getOrThrow()

        assertTrue(deleted.delete(delete(WRITER)).isFailure)
    }

    @Test
    fun `숨겨진 댓글도 작성자는 삭제할 수 있다`() {
        val hidden = comment().hide(Comment.ModerateCommand("action-1", LATER)).getOrThrow()

        assertTrue(hidden.delete(delete(WRITER)).isSuccess)
    }
}

class CommentModerationTest {
    @Test
    fun `숨김과 복구`() {
        val hidden = comment().hide(Comment.ModerateCommand("action-1", LATER)).getOrThrow()
        val restored = hidden.restore(Comment.ModerateCommand("action-2", LATER)).getOrThrow()

        assertEquals(Comment.Status.HIDDEN, hidden.status)
        assertEquals(Comment.Status.ACTIVE, restored.status)
    }

    @Test
    fun `숨겨진 댓글은 수정할 수 없다`() {
        val hidden = comment().hide(Comment.ModerateCommand("action-1", LATER)).getOrThrow()

        assertTrue(hidden.edit(Comment.EditCommand(WRITER, "수정", emptyList(), LATER)).isFailure)
    }
}

class CommentReconstituteTest {
    @Test
    fun `저장된 상태로 복원하면 이벤트 없이 같은 값을 가진다`() {
        val original = comment()

        val restored = Comment.reconstitute(original.toReconstituteCommand()).getOrThrow()

        assertEquals(original, restored)
    }
}
