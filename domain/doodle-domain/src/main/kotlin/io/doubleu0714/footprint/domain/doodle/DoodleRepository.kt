package io.doubleu0714.footprint.domain.doodle

/**
 * 커서 기반 페이지 결과. [nextCursor]가 null이면 마지막 페이지다.
 */
data class Slice<T>(
    val items: List<T>,
    val nextCursor: String?,
)

/**
 * DoodleRepository Port (Hexagonal Architecture의 Secondary Port)
 * 근처 탐색 같은 목록 조회는 읽기 모델(Query Port)이 맡으므로 여기에 두지 않는다.
 * 삭제는 상태 전이로 처리하므로 delete 메서드가 없다. 영구 삭제는 별도 배치가 한다.
 */
interface DoodleRepository {
    /**
     * Doodle을 저장한다. version이 저장된 값과 다르면 낙관적 락 예외를 던진다.
     * @return version이 갱신된 Doodle
     */
    suspend fun save(doodle: Doodle): Doodle

    suspend fun findByGuid(guid: String): Doodle?

    /**
     * 작성자의 Doodle을 최신순으로 조회한다. 삭제된 Doodle은 제외한다.
     * @param visibility null이면 모든 공개 범위
     */
    suspend fun findByWriter(
        writerGuid: String,
        visibility: Doodle.Visibility?,
        cursor: String?,
        size: Int,
    ): Slice<Doodle>
}

/**
 * ReactionRepository Port
 * (doodleGuid, memberGuid, type) 유니크 제약을 보장해야 한다.
 */
interface ReactionRepository {
    suspend fun save(reaction: Reaction): Reaction

    suspend fun find(
        doodleGuid: String,
        memberGuid: String,
        type: Reaction.Type,
    ): Reaction?

    suspend fun delete(guid: String)
}
