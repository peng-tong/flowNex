package com.flownex.shared.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a controller method whose invocation must be written to the operation log.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Audited {

    String resource();

    String action();

    /**
     * Optional SpEL expression evaluated against method arguments and {@code #result}.
     */
    String resourceNo() default "";

    /**
     * Optional SpEL expression resolving the actor name when no session exists, e.g. a failed login.
     */
    String actor() default "";
}
