package io.doubleu0714.footprint.domain.content

/**
 * ContentRepository Port
 * 도메인 레이어의 persistence abstraction (Hexagonal Architecture의 Secondary Port)
 * 프레임워크에 의존하지 않는 순수 Kotlin interface
 */
interface ContentRepository {
    /**
     * Content를 저장하거나 갱신한다.
     * @param content 저장할 Content Aggregate
     * @return 저장된 Content Aggregate
     */
    suspend fun save(content: Content): Content

    /**
     * guid로 Content를 조회한다.
     * @param guid Content의 고유 아이디
     * @return 조회된 Content Aggregate, 존재하지 않으면 null
     */
    suspend fun findByGuid(guid: String): Content?

    /**
     * 작성자 guid로 Content 목록을 페이지 단위로 조회한다.
     * @param writerGuid 작성자의 고유 아이디
     * @param page 페이지 번호 (0부터 시작)
     * @param size 페이지 당 항목 수
     * @return Content 목록
     */
    suspend fun findByWriterGuid(writerGuid: String, page: Int, size: Int): List<Content>

    /**
     * 특정 위치 반경 내의 공개(PUBLIC) Content 목록을 페이지 단위로 조회한다.
     * @param latitude 중심 위치의 위도
     * @param longitude 중심 위치의 경도
     * @param radiusMeters 검색 반경 (미터 단위)
     * @param page 페이지 번호 (0부터 시작)
     * @param size 페이지 당 항목 수
     * @return 반경 내 공개 Content 목록
     */
    suspend fun findNearby(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
        page: Int,
        size: Int,
    ): List<Content>

    /**
     * guid로 Content를 삭제한다.
     * @param guid 삭제할 Content의 고유 아이디
     */
    suspend fun delete(guid: String)
}
