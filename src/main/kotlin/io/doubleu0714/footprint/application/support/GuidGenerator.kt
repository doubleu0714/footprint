package io.doubleu0714.footprint.application.support

import java.util.UUID

/**
 * 애그리거트 고유 아이디를 만든다. 도메인 계층은 ID를 생성하지 않고 Command로 받으므로,
 * 애플리케이션 서비스가 이 생성기를 주입받아 호출한다(.claude/rules/kotlin-code.md "액션 / 계산 분리").
 */
fun interface GuidGenerator {
    fun next(): String
}

/** D-12: 당분간 UUID v4를 쓴다. v7 라이브러리를 들이면 이 구현만 바꾼다. */
object UuidV4GuidGenerator : GuidGenerator {
    override fun next(): String = UUID.randomUUID().toString()
}
