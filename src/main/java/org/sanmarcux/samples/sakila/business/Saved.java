package org.sanmarcux.samples.sakila.business;

import org.springframework.hateoas.EntityModel;

/**
 * Result of a write that may be repeated: {@code created} tells the first request (201) from a
 * retry that found the work already done (200).
 */
public record Saved<T>(EntityModel<T> model, boolean created) {
}
