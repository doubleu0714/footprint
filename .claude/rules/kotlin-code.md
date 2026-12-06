---
paths:
  - "**/src/**/*.kt"
---

# Kotlin 코드 공통 규칙

상세 근거와 예시는 각 스킬을 불러와 확인한다: `code-rule`, `effective-kotlin`, `functional-design`, `refactoring`.

## 작성
- public 함수·프로퍼티는 반환 타입을 명시한다. 가변 컬렉션을 외부로 노출하지 않는다.
- 같은 타입 인자가 여러 개이거나 `Boolean`/숫자 리터럴을 넘기면 이름 있는 인자를 쓴다.
- 의미 있는 기본형(ID, 좌표, 반경 등)은 `@JvmInline value class`로 감싼다.
- `suspend` 함수 안에서 `runCatching`을 쓰지 않는다 (`CancellationException`까지 삼킨다).
- 요청 경로에서 블로킹 API를 호출하지 않는다.

## 액션 / 계산 분리
- `Instant.now()`, `UUID.randomUUID()`, `Random`, DB·외부 호출은 액션이다. 도메인 계층에서 호출하지 않고 애플리케이션 서비스에서 호출해 인자로 넘긴다 (`Clock`, ID 생성기를 주입받는다).
- 읽기 → 계산 → 쓰기 흐름이 공유 자원(카운터, 같은 행)을 다루면 원자적 갱신 또는 낙관적 잠금을 쓴다.

## 변경 방식
- 리팩터링과 기능 변경을 같은 커밋에 섞지 않는다.
- 테스트로 덮이지 않은 코드는 구조를 바꾸기 전에 현재 동작을 고정하는 테스트부터 작성한다.
