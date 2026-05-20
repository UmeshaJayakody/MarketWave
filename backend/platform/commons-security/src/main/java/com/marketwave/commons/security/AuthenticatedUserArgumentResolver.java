package com.marketwave.commons.security;

import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.Optional;

/**
 * Lets controllers take the caller as a plain parameter:
 * {@code AuthenticatedUser user} (401 when anonymous) or
 * {@code Optional<AuthenticatedUser> viewer} (empty when anonymous).
 */
public class AuthenticatedUserArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == AuthenticatedUser.class || isOptionalUser(parameter);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        return isOptionalUser(parameter) ? CurrentUsers.current() : CurrentUsers.require();
    }

    private static boolean isOptionalUser(MethodParameter parameter) {
        if (parameter.getParameterType() != Optional.class) {
            return false;
        }
        ResolvableType type = ResolvableType.forMethodParameter(parameter);
        return type.getGeneric(0).resolve() == AuthenticatedUser.class;
    }
}
