---
name: effective-kotlin
description: Kotlin 코드를 작성·리뷰할 때 안전성, 가독성, 재사용성, 추상화 설계, 효율성 판단이 필요할 때 사용. 가변성, null 처리, 예외 vs Result, 타입 설계, 팩토리 함수, value class, sealed 계층, 컬렉션 처리, inline, Sequence 관련 결정 시. 마르친 모스카와 『이펙티브 코틀린』 기반. 기본 컨벤션은 code-rule 스킬을 따른다.
---

# Effective Kotlin (『이펙티브 코틀린』)

code-rule(네이밍, `val`, `!!` 금지, 생성자 주입, `require`/`check`)은 이미 전제한다. 이 스킬은 그 위의 **판단 기준**을 다룬다.

## 1. 안전성

| 규칙 | 적용 기준 |
|------|-----------|
| 가변성 제한 | `val` + 읽기 전용 컬렉션을 넘어, **가변 컬렉션을 외부로 노출하지 않는다**. 내부에서 `MutableList`를 써야 하면 `toList()`로 복사해 반환한다. `var` + 읽기 전용 컬렉션 vs `val` + 가변 컬렉션 중에서는 전자를 선택한다 |
| 변수 스코프 최소화 | 변수는 사용하는 블록 안에서, 선언과 동시에 초기화한다 |
| 플랫폼 타입 즉시 제거 | Java API 반환값(`String!`)은 받는 즉시 nullable/non-null 타입을 명시한다. R2DBC `Row.get(...)`의 반환은 nullable로 받는다 |
| 추론 타입 노출 금지 | public 함수·프로퍼티는 반환 타입을 명시한다. 특히 인터페이스 대신 구현 타입이 추론되는 경우 |
| 인자·상태 기대치 명시 | 인자 검증은 `require`, 상태 검증은 `check`, 불가능한 분기는 `error()`. 메시지는 람다로 넘긴다 |
| 표준 예외 우선 | `IllegalArgumentException`, `IllegalStateException`, `NoSuchElementException`, `UnsupportedOperationException`을 먼저 고려한다. 커스텀 예외는 호출 측이 구분해 처리해야 할 때만 만든다 |
| 결과 부족은 null 또는 Result | **예상 가능한 실패**(조회 결과 없음, 도메인 규칙 위반)는 `null`/`Result`로, **프로그래머 오류**는 예외로. 도메인 계층은 `Result<T>`를 쓴다(domain-entity-rule) |
| null 적절히 처리 | `?.`, `?:`, 스마트 캐스트 순서로 고려한다. `lateinit`은 프레임워크 주입 외에는 쓰지 않는다 |

### 코루틴과 `runCatching` 주의

`runCatching`은 `CancellationException`까지 잡는다. `suspend` 함수 안에서 `runCatching`을 쓰면 취소가 전파되지 않는다.
- 도메인 엔터티 메서드는 `suspend`가 아니므로 `runCatching`을 써도 된다.
- 애플리케이션 서비스(`suspend`)에서는 `runCatching`을 쓰지 않는다. 필요하면 `CancellationException`을 다시 던진다.

## 2. 가독성

- **연산자는 의미에 맞게**: `plus`는 더하기 의미일 때만 오버로드한다.
- **타입이 불명확하면 명시**: `val result = calculate()`처럼 타입이 읽히지 않으면 타입을 적는다.
- **이름 있는 인자**: 같은 타입의 인자가 여러 개이거나, `Boolean`/숫자 리터럴을 넘길 때는 이름 있는 인자를 쓴다. `create(true, 3)` 같은 호출은 금지한다.
- **수신 객체 명시**: 중첩 스코프 함수 안에서 `this`가 모호하면 레이블(`this@apply`)이나 `also`/`let`으로 명시한다.
- **프로퍼티는 상태, 함수는 행위**: 계산 비용이 크거나 부수 효과가 있으면 프로퍼티가 아니라 함수로 만든다.

## 3. 타입과 추상화 설계

| 상황 | 선택 |
|------|------|
| 의미 있는 기본형(ID, 좌표, 반경) | `@JvmInline value class DoodleId(val value: String)`로 감싼다. 섞여 들어가는 실수를 컴파일러가 막는다 |
| 닫힌 상태 집합 + 상태별 데이터가 다름 | `sealed interface`. 상태별 데이터가 같고 이름만 다르면 `enum` |
| 생성 로직, 검증, 캐싱 필요 | 생성자 대신 팩토리 함수(`companion object`의 `create`/`from`/`of`) |
| 선택적 인자가 많음 | 빌더 대신 기본 인자 + 이름 있는 인자 |
| 핵심이 아닌 편의 기능 | 멤버 대신 확장 함수. 단, **멤버 확장 함수(클래스 안의 확장)는 피한다** |
| `equals`/`hashCode` | 엔터티는 식별자 기반 동등성, 값 객체는 전체 값 기반. `data class` 엔터티는 기본 `equals`가 전체 필드 비교이므로, 식별자 비교가 필요한 곳은 `id`로 비교한다 |
| 가시성 | 기본은 가장 좁게. 모듈 밖에 노출할 필요가 없으면 `internal` |

## 4. 효율성 (측정 후 적용)

- 불필요한 객체 생성 피하기: 반복 호출되는 경로에서 `Regex`, 포매터는 최상위 상수로 둔다.
- 함수 타입 파라미터를 받는 작은 유틸 함수는 `inline`을 고려한다.
- **처리 단계가 여러 개인 큰 컬렉션**은 `asSequence()`를 고려한다. 작은 컬렉션이나 단계가 하나뿐이면 `List`가 더 빠르다.
- 연산 수를 줄인다: `filter { }.map { }` → `mapNotNull`, `filter { }.first()` → `first { }`, `map { }.sum()` → `sumOf { }`.
- 리액티브 스트림(`Flux`)과 `Sequence`를 혼동하지 않는다. I/O가 끼면 `Flow`/`Flux`다.

## 5. 예시

```kotlin
// 나쁨: 기본형 집착, 위치 인자, 가변 컬렉션 노출, 추론 타입 노출
class Visit(val memberId: String, val placeId: String) {
    val stamps = mutableListOf<Instant>()
}
fun visit(m: String, p: String, notify: Boolean) = Visit(m, p)
visit("p-1", "m-1", true)                 // 인자 순서가 바뀌어도 컴파일된다

// 좋음
@JvmInline value class MemberId(val value: String)
@JvmInline value class PlaceId(val value: String)

class Visit(val memberId: MemberId, val placeId: PlaceId, private val _stamps: List<Instant>) {
    val stamps: List<Instant> get() = _stamps
}
fun visit(memberId: MemberId, placeId: PlaceId, notify: Boolean): Visit = TODO()
visit(memberId = MemberId("m-1"), placeId = PlaceId("p-1"), notify = true)
```

## 6. 흔한 실수

- `data class`에 `var` 프로퍼티를 둠 → `HashSet`/`HashMap` 키로 쓸 때 해시가 바뀐다.
- 모든 실패를 `Result`로 감쌈 → 프로그래머 오류(잘못된 설정, 불가능한 분기)까지 숨긴다. 이런 경우는 예외로 즉시 실패시킨다.
- `Sequence`를 "항상 더 빠르다"고 보고 일괄 적용함 → 작은 컬렉션에서는 오히려 느리다.
