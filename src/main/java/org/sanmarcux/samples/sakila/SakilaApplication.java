package org.sanmarcux.samples.sakila;

import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.sanmarcux.samples.sakila.dao.model.Film;
import org.sanmarcux.samples.sakila.dao.model.Language;
import org.sanmarcux.samples.sakila.dao.model.Rental;
import org.sanmarcux.samples.sakila.dto.FilmDTO;
import org.sanmarcux.samples.sakila.dto.LanguageDTO;
import org.sanmarcux.samples.sakila.dto.RentalDTO;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Clock;

@SpringBootApplication
public class SakilaApplication {

    public static void main(String[] args) {
        SpringApplication.run(SakilaApplication.class, args);
    }

    @Bean
    public ModelMapper modelMapper() {
        ModelMapper modelMapper = new ModelMapper();
        modelMapper.getConfiguration()
                .setSkipNullEnabled(true)
                .setMatchingStrategy(MatchingStrategies.STRICT);

        // Film.languageByLanguageId -> FilmDTO.language and Language.languageId ->
        // LanguageDTO.id are both invisible to STRICT matching, so every Film -> FilmDTO
        // mapping silently produced a null language. Only the /films list hid it, by
        // hand-building the LanguageDTO; /films/{id}, /actors/{id}/films and
        // /actors/{id}/films/{filmId} all returned a film with no language at all.
        modelMapper.typeMap(Language.class, LanguageDTO.class)
                .addMapping(Language::getLanguageId, LanguageDTO::setId);
        modelMapper.typeMap(Film.class, FilmDTO.class)
                .addMapping(Film::getLanguageByLanguageId, FilmDTO::setLanguage);

        // RentalDTO is flat, and STRICT does not reach into nested sources on its own.
        modelMapper.typeMap(Rental.class, RentalDTO.class)
                .addMapping(r -> r.getInventory().getInventoryId(), RentalDTO::setInventoryId)
                .addMapping(r -> r.getInventory().getFilm().getFilmId(), RentalDTO::setFilmId)
                .addMapping(r -> r.getInventory().getFilm().getTitle(), RentalDTO::setFilmTitle)
                .addMapping(r -> r.getCustomer().getCustomerId(), RentalDTO::setCustomerId)
                .addMapping(r -> r.getCustomer().getFirstName(), RentalDTO::setCustomerFirstName)
                .addMapping(r -> r.getCustomer().getLastName(), RentalDTO::setCustomerLastName)
                .addMapping(r -> r.getCustomer().getAddress().getPhone(), RentalDTO::setCustomerPhone);

        return modelMapper;
    }

    // Business code reads the time from this bean, never from a bare now(). It has to be the
    // JVM's zone: the JDBC driver converts LocalDateTime through that zone, so a clock in any
    // other zone would save shifted times. Set the zone with TZ, as compose.yaml does.
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    // CORS now lives in WebSecurityConfiguration#corsConfigurationSource. A hand-rolled
    // FilterRegistrationBean sits outside the security chain, so its ordering relative to
    // AuthorizationFilter is not guaranteed and it stamps CORS headers onto 401s too.
}
