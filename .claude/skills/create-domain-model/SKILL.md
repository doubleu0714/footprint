---
name: domain-entity-rule
description: DDD 도메인 엔터티(Aggregate Root) 작성 표준
---

# Rules
- **모듈 구조**: domain layer는 `domain` 패키지 하위에 바운디드 컨텍스트(Bounded Context) 단위의 모듈로 관리한다.
- **의존성 제약**: domain layer는 프레임워크나 외부 라이브러리에 의존하지 않는 순수 **POKO(Plain Old Kotlin Object)**여야 한다. (단, 도메인 로직을 위한 표준 라이브러리는 허용)
- **불변성 유지**:
    - 모든 프로퍼티는 `val`로 선언하여 불변성을 유지한다.
    - 클래스는 `data class`로 작성하되, 생성자는 `private`으로 제한한다.
    - `@ConsistentCopyVisibility` 어노테이션을 사용하여 `copy()` 메소드의 가시성이 생성자와 동일하게 유지되도록 한다. (Kotlin 2.0+ 필수)
- **객체 생성 및 변경**:
    - 생성자 직접 호출 대신 `companion object`의 **Factory Method**(예: `create`, `from`)를 사용한다.
    - 모든 상태 변경은 새로운 객체를 반환하는 방식(Persistent Data Structure)으로 처리한다.
    - 식별자(ID), 현재 시각, 랜덤 값은 Factory Method·비즈니스 메소드 안에서 생성하지 않고 `~~Command`로 전달받는다. (`UUID.randomUUID()`, `Instant.now()` 호출 금지 — 같은 입력에 같은 결과를 내는 계산으로 유지한다. functional-design 스킬 참조)
- **도메인 이벤트**:
    - 엔터티는 도메인 이벤트를 생성하거나 보관하지 않는다. 비즈니스 메소드는 새 상태만 반환한다.
    - 이벤트는 애플리케이션 서비스가 유스케이스의 상태 변화(호출한 메소드와 변경 전후 상태)를 보고 생성한다. 이벤트 타입(과거형 이름의 data class)은 도메인 모듈에 둔다. (ddd-tactical 스킬 참조)
- **인터페이스 표준**:
    - 도메인 엔터티의 모든 비즈니스 메소드와 Factory Method는 `Result<T>`를 리턴한다.
    - 메소드 파라미터는 `~~Command` 접미사를 붙인 nested data class를 사용한다. (단, 파라미터가 1개이고 의미가 명확한 경우 원시 타입 허용을 검토할 수 있음)
    - 특정 도메인 모델에 종속적인 `enum` 클래스틑 nested 방식으로 사용한다.
- **도메인 검증**:
    - `runCatching` 블록 내부에서 `require()` 또는 `check()`를 사용하여 도메인 제약 조건을 검증하고, 실패 시 예외를 던져 `Failure` 결과로 래핑한다.

# References
```kotlin
@ConsistentCopyVisibility
data class DomainEntity private constructor(
    val guid: String,
    val propertyName: String,
    val type: Type,
) {
    // 도메인 행위를 위한 입력 모델
    // guid는 애플리케이션 서비스가 생성해 전달한다 (도메인은 액션을 호출하지 않는다)
    data class CreateCommand(val guid: String, val propertyName: String, val type: Type)
    data class UpdateNameCommand(val newName: String)
    enum class Type { DOMAIN, AGGREGATE }

    fun updateName(command: UpdateNameCommand): Result<DomainEntity> = 
        runCatching { 
            // 도메인 제약 조건 검증
            require(command.newName.isNotBlank()) { "이름은 공백일 수 없습니다." }
            
            copy(propertyName = command.newName)
        }

    companion object { 
        fun create(command: CreateCommand): Result<DomainEntity> = 
            runCatching { 
                require(command.guid.isNotBlank()) { "식별자는 필수입니다." }
                require(command.propertyName.length >= 2) { "이름은 2자 이상이어야 합니다." }
                
                DomainEntity(
                    guid = command.guid, 
                    propertyName = command.propertyName,
                    type = command.type,
                ) 
            } 
    }
}
