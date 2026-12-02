package com.ecopulse.user;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a controller parameter of type {@link User} that should receive the profile
 * for the request's X-Device-Id header (created on first sight).
 *
 * Put it FIRST in the parameter list: Spring resolves arguments in order, so a missing
 * or invalid header is reported before any request-body validation runs.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentUser {
}
