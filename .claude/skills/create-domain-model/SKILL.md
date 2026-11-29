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
- **인터페이스 표준**:
    - 도메인 엔터티의 모든 비즈니스 메소드와 Factory Method는 `Result<T>`를 리턴한다.
    - 메소드 파라미터는 `~~Command` 접미사를 붙인 nested data class를 사용한다. (단, 파라미터가 1개이고 의미가 명확한 경우 원시 타입 허용을 검토할 수 있음)
    - 특정 도메인 모델에 종속적인 `enum` 클래스틑 nested 방식으로 사용한다.
- **도메인 검증**:
    - `runCatching` 블록 내부에서 `require()` 또는 `check()`를 사용하여 도메인 제약 조건을 검증하고, 실패 시 예외를 던져 `Failure` 결과로 래핑한다.

# References
```kotlin
import java.util.UUID

@ConsistentCopyVisibility
data class DomainEntity private constructor(
    val guid: String,
    val propertyName: String,
    val type: Type,
) {
    // 도메인 행위를 위한 입력 모델
    data class CreateCommand(val propertyName: String)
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
                require(command.propertyName.length >= 2) { "이름은 2자 이상이어야 합니다." }
                
                DomainEntity(
                    guid = UUID.randomUUID().toString(), 
                    propertyName = command.propertyName
                ) 
            } 
    }
}
