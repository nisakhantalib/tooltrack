package com.nisakhantalib.tooltrack.security;

import com.nisakhantalib.tooltrack.model.Role;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Which roles may call a controller method. Without it: any signed-in role may read (GET),
 * and only technicians and supervisors may change data (POST).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Allowed {
    Role[] value();
}
