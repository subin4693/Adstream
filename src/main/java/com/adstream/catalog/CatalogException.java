package com.adstream.catalog;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class CatalogException extends ResponseStatusException {
    private CatalogException(HttpStatus status, String reason) {
        super(status, reason);
    }

    static CatalogException missing(String resource) {
        return new CatalogException(HttpStatus.NOT_FOUND, resource + " was not found.");
    }

    static CatalogException conflict(String reason) {
        return new CatalogException(HttpStatus.CONFLICT, reason);
    }
}
