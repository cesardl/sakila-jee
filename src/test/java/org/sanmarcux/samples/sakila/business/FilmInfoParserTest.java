package org.sanmarcux.samples.sakila.business;

import org.junit.jupiter.api.Test;
import org.sanmarcux.samples.sakila.dto.CategoryFilmsDTO;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FilmInfoParserTest {

    @Test
    void readsOneCategory() {
        assertEquals(List.of(new CategoryFilmsDTO("Horror", List.of("ELEPHANT TROJAN", "LADY STAGE"))),
                FilmInfoParser.parse("Horror: ELEPHANT TROJAN, LADY STAGE"));
    }

    @Test
    void readsSeveralCategoriesInOrder() {
        assertEquals(List.of(
                        new CategoryFilmsDTO("Animation", List.of("ANACONDA CONFESSIONS")),
                        new CategoryFilmsDTO("New", List.of("ANGELS LIFE", "OKLAHOMA JUMANJI")),
                        new CategoryFilmsDTO("Sci-Fi", List.of("CHEAPER CLYDE"))),
                FilmInfoParser.parse("Animation: ANACONDA CONFESSIONS; New: ANGELS LIFE, OKLAHOMA JUMANJI; "
                        + "Sci-Fi: CHEAPER CLYDE"));
    }

    @Test
    void anActorWithoutFilmsHasNoCategories() {
        assertEquals(List.of(), FilmInfoParser.parse(null));
    }

    @Test
    void aTextCutInsideACategoryNameIsStillRead() {
        assertEquals(List.of(
                        new CategoryFilmsDTO("Music", List.of("WIZARD COLDBLOODED")),
                        new CategoryFilmsDTO("Spo", List.of())),
                FilmInfoParser.parse("Music: WIZARD COLDBLOODED; Spo"));
    }
}
