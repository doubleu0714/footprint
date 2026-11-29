package io.doubleu0714.footprint.domain.doodle

/**
 * Doodle 정책 수치 (spec/prd.md §8)
 * 운영 중 설정으로 바꿀 수 있게 하는 것은 애플리케이션 계층의 과제로 남긴다.
 */
object DoodlePolicy {
    /** POL-DOODLE-01 */
    const val MAX_PAGES = 5

    /** POL-DOODLE-02 */
    const val MAX_LAYER_TEXT_LENGTH = 200

    /** POL-DOODLE-03 */
    const val MAX_LAYERS_PER_PAGE = 10

    /** POL-DOODLE-04 */
    const val MAX_TOTAL_TEXT_LENGTH = 1_000

    /** POL-DOODLE-05 */
    const val MAX_RECIPIENTS = 20

    /** POL-DOODLE-06 */
    const val MAX_MENTIONS = 10

    /** POL-MEDIA-01 */
    const val MAX_IMAGE_BYTES = 10L * 1024 * 1024

    /** POL-MEDIA-02 */
    const val MAX_VIDEO_BYTES = 50L * 1024 * 1024

    /** POL-MEDIA-02 */
    const val MAX_VIDEO_DURATION_MS = 30_000L

    /** POL-GEO-02 */
    const val VIEW_RADIUS_METERS = 100.0
}
