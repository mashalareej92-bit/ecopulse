package com.ecopulse.config;

import com.ecopulse.user.CurrentUser;
import com.ecopulse.user.CurrentUserResolver;
import com.ecopulse.user.User;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Fills every {@code @CurrentUser User} controller parameter from the X-Device-Id header.
 * Validation, normalisation and find-or-create stay in {@link CurrentUserResolver};
 * this class only connects that logic to Spring MVC so controllers never read the header themselves.
 */
@Component
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    public static final String DEVICE_HEADER = "X-Device-Id";

    private final CurrentUserResolver currentUserResolver;

    public CurrentUserArgumentResolver(CurrentUserResolver currentUserResolver) {
        this.currentUserResolver = currentUserResolver;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUser.class)
                && User.class.equals(parameter.getParameterType());
    }

    @Override
    public User resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        // Throws DeviceIdException (400 MISSING_/INVALID_DEVICE_ID) when the header is bad.
        return currentUserResolver.resolve(webRequest.getHeader(DEVICE_HEADER));
    }
}
