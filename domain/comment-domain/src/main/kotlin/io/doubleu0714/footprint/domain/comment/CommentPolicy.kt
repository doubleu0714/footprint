package io.doubleu0714.footprint.domain.comment

/**
 * Comment 정책 수치 (spec/prd.md §8)
 */
object CommentPolicy {
    /** POL-CMT-01 */
    const val MAX_MESSAGE_LENGTH = 500

    /** POL-DOODLE-06 */
    const val MAX_MENTIONS = 10
}
