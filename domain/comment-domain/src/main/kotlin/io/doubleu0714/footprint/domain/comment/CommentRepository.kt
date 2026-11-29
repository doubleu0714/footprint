package io.doubleu0714.footprint.domain.comment

/**
 * 커서 기반 페이지 결과. [nextCursor]가 null이면 마지막 페이지다.
 */
data class Slice<T>(
    val items: List<T>,
    val nextCursor: String?,
)

/**
 * CommentRepository Port (Hexagonal Architecture의 Secondary Port)
 * 삭제는 상태 전이로 처리하므로 delete 메서드가 없다.
 */
interface CommentRepository {
    /** version이 저장된 값과 다르면 낙관적 락 예외를 던진다. */
    suspend fun save(comment: Comment): Comment

    suspend fun findByGuid(guid: String): Comment?

    /** 최상위 댓글을 오래된 순으로 조회한다. */
    suspend fun findTopLevel(
        doodleGuid: String,
        cursor: String?,
        size: Int,
    ): Slice<Comment>

    /** 답글을 오래된 순으로 조회한다. */
    suspend fun findReplies(
        parentGuid: String,
        cursor: String?,
        size: Int,
    ): Slice<Comment>

    suspend fun countReplies(parentGuids: Collection<String>): Map<String, Int>
}
