package kr.ansimzip.auth;

import jakarta.servlet.http.HttpServletRequest;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * {@link CurrentUser} 처리. Spring Security 를 쓰지 않고 이것 하나로 로그인 여부를 가른다 — 필요한 건 "세션에 사용자 id 가 있는가"
 * 뿐이고, CSRF 는 SameSite=Lax 쿠키와 JSON 본문으로 막는다.
 */
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUser.class)
                && Long.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory) {
        Long userId = SessionUser.get(webRequest.getNativeRequest(HttpServletRequest.class));
        CurrentUser annotation = parameter.getParameterAnnotation(CurrentUser.class);
        if (userId == null && annotation != null && annotation.required()) {
            throw new ApiException(ErrorCode.AUTH_REQUIRED);
        }
        return userId;
    }
}
