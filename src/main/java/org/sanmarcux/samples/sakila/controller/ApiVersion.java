package org.sanmarcux.samples.sakila.controller;

/**
 * Where each version of the API starts. Every controller mapping begins with one of these, and
 * the links in the responses are built from the mappings, so they follow by themselves.
 * <p>
 * A V2 only needs new controllers for the resources whose contract changes. The rest, and the
 * business layer, stay shared.
 */
public final class ApiVersion {

    public static final String V1 = "/api/v1";

    private ApiVersion() {
    }
}
