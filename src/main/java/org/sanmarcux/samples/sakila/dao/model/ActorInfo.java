package org.sanmarcux.samples.sakila.dao.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/**
 * The view {@code actor_info}: one row per actor, with every film title grouped by category in a
 * single string. {@code filmInfo} is null for an actor with no films.
 */
@Entity
@Immutable
@Table(name = "actor_info", catalog = "sakila")
public class ActorInfo {

    @Id
    @Column(name = "actor_id")
    private Integer actorId;

    @Column(name = "film_info")
    private String filmInfo;

    public Integer getActorId() {
        return actorId;
    }

    public String getFilmInfo() {
        return filmInfo;
    }
}
