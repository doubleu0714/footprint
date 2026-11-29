package io.doubleu0714.footprint.domain.doodle

import kotlin.ConsistentCopyVisibility

/**
 * Mention Value Object
 * 텍스트의 `@핸들`을 회원 guid로 확정한 값. 핸들 해석은 애플리케이션 서비스가 한다.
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
