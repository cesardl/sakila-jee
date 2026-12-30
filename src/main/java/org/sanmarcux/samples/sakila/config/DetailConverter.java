package org.sanmarcux.samples.sakila.config;

import org.sanmarcux.samples.sakila.dto.Detail;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/**
 * Reads {@code ?detail=full}. Spring's own enum converter would only accept {@code FULL}. Any other
 * value is a 400.
 */
@Component
public class DetailConverter implements Converter<String, Detail> {

    @Override
    public Detail convert(final String source) {
        return Detail.of(source);
    }
}
