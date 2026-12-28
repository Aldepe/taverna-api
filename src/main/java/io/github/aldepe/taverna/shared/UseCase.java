package io.github.aldepe.taverna.shared;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Something a person or the server can ask for, such as creating a campaign.
 *
 * <p>The class is created automatically, and each call is one transaction: everything it changes is saved, or nothing
 * is.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface UseCase {}
