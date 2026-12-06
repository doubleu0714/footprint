---
name: refactoring
description: 기존 코드를 정리·재구성할 때, 코드 리뷰에서 구조 문제를 지적할 때, 기능 추가 전에 코드가 변경하기 어려워 보일 때, "리팩터링", "코드 냄새", "정리", "중복 제거", "함수 분리" 요청 시 사용. 마틴 파울러 『리팩터링 2판』 기반.
---

# Refactoring (『리팩터링 2판』)

**리팩터링 = 겉보기 동작은 그대로 두고 내부 구조를 바꾸는 것.** 동작이 바뀌면 리팩터링이 아니다.

## 1. 절차 (반드시 지킨다)

1. **테스트 먼저 확인**: 대상 코드를 덮는 테스트가 없으면 리팩터링 전에 특성 테스트(현재 동작을 고정하는 테스트)부터 작성한다. 테스트 없이 구조를 바꾸지 않는다.
2. **두 개의 모자**: 기능 추가와 리팩터링을 한 단계에서 섞지 않는다. 커밋도 분리한다 (`refactor:` / `feat:`).
3. **작은 단계**: 한 번에 기법 하나를 적용하고 `./gradlew test`를 돌린다. 실패하면 직전 단계로 되돌린다. 디버깅하며 밀고 나가지 않는다.
4. **준비를 위한 리팩터링**: "기능을 쉽게 넣을 수 있는 구조로 먼저 바꾸고, 그다음 쉽게 기능을 넣는다."
5. **멈출 때**: 지금 손댈 일이 없는 코드, 다시 작성하는 편이 더 쉬운 코드는 리팩터링하지 않는다.

## 2. 냄새 → 기법 빠른 참조

| 냄새 | 신호 | 1차 기법 |
|------|------|----------|
| 기이한 이름 | 이름만으로 역할을 모름 | 함수 선언 바꾸기, 변수 이름 바꾸기 (glossary.md 용어 사용) |
| 중복 코드 | 같은 흐름이 두 곳 이상 | 함수 추출하기, 문장 슬라이드하기 |
| 긴 함수 | 주석으로 단락을 설명함, 15라인 초과 | 함수 추출하기, 임시 변수를 질의 함수로 바꾸기, 조건문 분해하기 |
| 긴 매개변수 목록 | 4개 이상, 항상 같이 다니는 인자 | 매개변수 객체 만들기(→ `~Command`), 객체 통째로 넘기기, 플래그 인수 제거하기 |
| 전역 데이터 / 가변 데이터 | `var`, 가변 컬렉션 공유 | 변수 캡슐화하기, 변수 쪼개기, 질의 함수와 변경 함수 분리하기 |
| 뒤엉킨 변경 | 한 클래스가 서로 다른 이유로 수정됨 | 단계 쪼개기, 클래스 추출하기 |
| 산탄총 수술 | 한 변경에 여러 파일 수정 | 함수 옮기기, 필드 옮기기, 함수들을 클래스로 묶기 |
| 기능 편애 | 다른 객체의 getter를 연달아 호출 | 함수 옮기기 (로직을 데이터가 있는 애그리거트로) |
| 데이터 뭉치 | 같은 필드 묶음이 반복 | 클래스 추출하기 → 값 객체 |
| 기본형 집착 | 좌표·ID·금액을 `Double`/`String`으로 | 기본형을 객체로 바꾸기 (`@JvmInline value class`) |
| 반복되는 switch | 같은 `when`이 여러 곳 | 조건부 로직을 다형성으로 바꾸기 (`sealed interface`) |
| 반복문 | 누적 변수가 있는 `for` | 반복문을 파이프라인으로 바꾸기 (`map`/`filter`/`fold`) |
| 추측성 일반화 | "나중에 쓸" 추상화, 구현체 1개뿐인 인터페이스 | 함수/클래스 인라인하기, 죽은 코드 제거하기 |
| 메시지 체인 / 중개자 | `a.b().c().d()` / 위임만 하는 클래스 | 위임 숨기기 ↔ 중개자 제거하기 |
| 데이터 클래스 | 외부 서비스가 필드를 꺼내 계산함 (빈약한 도메인) | 함수 옮기기로 행위를 엔터티 안으로 |
| 주석 | 무엇을 하는지 설명하는 주석 | 함수 추출하기로 주석을 이름으로 바꾸기. **왜**를 설명하는 주석만 남긴다 |

## 3. 프로젝트 적용 시 주의

- 냄새 "데이터 클래스"는 Kotlin `data class` 자체를 뜻하지 않는다. 이 프로젝트의 도메인 엔터티는 `data class`이면서 행위를 가진다(domain-entity-rule). 문제는 **행위 없는 레코드를 서비스가 조작하는 것**이다.
- 도메인 엔터티의 public 시그니처(`Result<T>` 반환, `~Command` 파라미터)를 리팩터링 중에 바꾸지 않는다. 바꿔야 하면 별도 단계로 분리한다.
- 리액티브 코드(`Mono`/`Flux`, `suspend`)에서 함수를 추출할 때 구독 시점이 바뀌지 않는지 확인한다. `Mono.just(action())`처럼 즉시 평가로 바뀌면 동작이 바뀐 것이다 (`Mono.fromCallable`/`defer` 유지).

## 4. 예시: 긴 함수 → 단계 쪼개기 + 함수 추출

```kotlin
// Before: 검증·계산·저장이 한 함수에 섞여 있음
suspend fun createDoodle(req: CreateDoodleRequest): DoodleResponse {
    if (req.content.isBlank()) throw IllegalArgumentException("내용 필수")
    val lat = BigDecimal(req.lat).setScale(3, RoundingMode.HALF_UP).toDouble() // 퍼징
    val lng = BigDecimal(req.lng).setScale(3, RoundingMode.HALF_UP).toDouble()
    val saved = doodleRepository.save(DoodleEntity(content = req.content, lat = lat, lng = lng))
    return DoodleResponse(saved.id, saved.content)
}

// After: 계산(퍼징·검증)은 도메인으로 옮기고, 서비스는 조율만 한다
suspend fun createDoodle(req: CreateDoodleRequest): DoodleResponse {
    val doodle = Doodle.create(req.toCommand()).getOrThrow()   // 검증 + 퍼징은 도메인 계산
    return DoodleResponse.from(doodleRepository.save(doodle))  // 액션은 경계에서만
}
```

## 5. 흔한 실수

- 테스트 없이 "단순한 이름 변경이라서" 진행함 → Spring 빈 이름, Jackson 직렬화 필드명, R2DBC 컬럼 매핑처럼 리플렉션 경로는 컴파일러가 잡지 못한다.
- 리팩터링 커밋에 버그 수정을 끼워 넣음 → 리뷰어가 동작 변경을 구분하지 못한다.
- 성능을 이유로 구조를 망가뜨림 → 먼저 깔끔하게 만들고, 측정(Actuator/Prometheus)한 뒤 병목만 최적화한다.
