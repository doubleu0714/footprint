---
name: code-rule
description: Kotlin + Spring Framework 환경에 대한 전반적인 코딩 컨벤션
---

# Rules

## 1. 변수 및 함수 네이밍
- **의도 명확화**: `it` 사용을 최소화하고, 문맥이 복잡한 경우 람다 파라미터 이름을 명시한다.
- **부정어 피하기**: `isNotEnabled` 대신 `isEnabled`를 사용하고 부정 연산자(`!`)를 조합한다.

## 2. Kotlin 언어 활용 (Idiomatic Kotlin)
- **불변성**: 모든 변수는 `val`을 기본으로 하며, 컬렉션은 `listOf`, `mapOf` 등 읽기 전용을 우선 사용한다.
- **Null 안전성**: `!!` (Not-null assertion) 사용을 엄격히 금지하며, `?.`, `?:`, `checkNotNull()`을 활용한다.
- **간결성**: 로직이 단순한 경우 단일 표현식 함수(Expression body) `fun some() = ...`를 권장한다.
- **스코프 함수**: `let`, `run`, `apply`, `also`, `with`는 중첩해서 3단계 이상 사용하지 않는다.

## 3. Spring Framework 표준
- **의존성 주입**: 필드 주입(`@Autowired`)을 금지하고, 반드시 **생성자 주입**을 사용한다.
- **계층 간 데이터 전달**: Controller와 Service 사이에는 반드시 DTO를 사용하며, 도메인 엔터티를 외부로 직접 노출하지 않는다.

## 4. 함수 설계
- **단일 책임(SRP)**: 함수는 하나의 일만 해야 하며, Kotlin 기준 15라인이 넘어갈 경우 분리를 검토한다.
- **사전 조건 검증**: 함수의 시작 부분에서 `require()`, `check()`를 통해 입력값을 검증한다.

# Reference

```kotlin
// 좋음: 생성자 주입, 불변성, 명확한 네이밍, 사전 검증
@Service
class UserService(
    private val userRepository: UserRepository
) {
    fun getUserInfo(userId: String): UserResponse {
        require(userId.isNotBlank()) { "유저 ID는 필수입니다." }
        
        val user = userRepository.findByIdOrNull(userId) 
            ?: throw NoSuchElementException("유저를 찾을 수 없습니다: $userId")
            
        return UserResponse.from(user)
    }
}

// 나쁨: var 사용, 필드 주입, !! 사용, 불명확한 네이밍
@Service
class BadService {
    @Autowired
    lateinit var repo: UserRepository // 필드 주입 및 var 사용

    fun logic(s: String?) {
        val res = repo.findById(s!!).get() // !! 사용 및 명확하지 않은 변수명
        println(res)
    }
}
