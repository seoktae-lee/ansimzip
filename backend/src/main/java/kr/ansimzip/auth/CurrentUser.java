package kr.ansimzip.auth;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 파라미터에 붙이면 로그인한 사용자 id({@code Long})가 들어온다.
 *
 * <pre>{@code
 * @GetMapping("/contracts/current")
 * public ContractResponse current(@CurrentUser Long userId) { ... }          // 로그인 필수 → 없으면 401 AUTH_REQUIRED
 *
 * @GetMapping("/timeline")
 * public TimelineResponse timeline(@CurrentUser(required = false) Long userId) { ... }  // 비로그인이면 null
 * }</pre>
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentUser {

    boolean required() default true;
}
