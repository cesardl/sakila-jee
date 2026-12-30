package org.sanmarcux.samples.sakila.business;

import org.sanmarcux.samples.sakila.dto.CategoryFilmsDTO;

import java.util.List;
import java.util.stream.Stream;

/**
 * Reads the text that the view {@code actor_info} builds for each actor:
 * {@code "Horror: LADY STAGE, RULES HUMAN; Music: WIZARD COLDBLOODED"}.
 */
// ponytail: a title that contains "; ", ": " or ", " would be split. None of the 1,000 sample films
// has one, and films added through the API have no category, so the view leaves them out. MySQL also
// cuts the text at group_concat_max_len (1,024; the longest is 830). If either happens, raise that
// variable on the connection, or read film_category instead of the view.
public final class FilmInfoParser {

    private FilmInfoParser() {
    }

    public static List<CategoryFilmsDTO> parse(final String filmInfo) {
        if (filmInfo == null) {
            return List.of();
        }
        return Stream.of(filmInfo.split("; ")).map(FilmInfoParser::parseCategory).toList();
    }

    private static CategoryFilmsDTO parseCategory(final String text) {
        String[] parts = text.split(": ", 2);
        // Only a text cut in the middle of a category name has no titles.
        return new CategoryFilmsDTO(parts[0], parts.length == 1 ? List.of() : List.of(parts[1].split(", ")));
    }
}
