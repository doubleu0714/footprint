package io.doubleu0714.footprint.domain.comment

import kotlin.ConsistentCopyVisibility

/**
 * Mention Value Object
 * doodle-domain의 Mention과 같은 구조지만, 컨텍스트 간 결합을 피하려고 따로 둔다 (spec/open-issues.md D-10).
 */
@ConsistentCopyVisibility
data class Mention private constructor(
    val memberGuid: String,
    val handleAtWrite: String,
) {
    data class CreateCommand(
        val memberGuid: String,
        val handleAtWrite: String,
    )

    companion object {
        fun create(command: CreateCommand): Result<Mention> =
            runCatching {
                require(command.memberGuid.isNotBlank()) { "멘션된 회원 고유 아이디는 공백일 수 없습니다." }
                require(command.handleAtWrite.isNotBlank()) { "멘션 핸들은 공백일 수 없습니다." }
                require(command.handleAtWrite.length <= 20) { "멘션 핸들은 20자를 초과할 수 없습니다." }

                Mention(memberGuid = command.memberGuid, handleAtWrite = command.handleAtWrite)
            }
    }
}
