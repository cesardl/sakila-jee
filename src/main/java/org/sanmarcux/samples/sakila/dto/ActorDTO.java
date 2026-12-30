package org.sanmarcux.samples.sakila.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import org.springframework.hateoas.server.core.Relation;

import java.util.List;

/**
 * Created on 21/04/2018.
 *
 * @author Cesardl
 */
@Relation(collectionRelation = "actors", itemRelation = "actor")
public class ActorDTO {

    private Integer actorId;

    @NotNull
    private String firstName;

    @NotNull
    private String lastName;

    // Only with detail=full. Read-only: a client may send the whole actor back and it is ignored.
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<CategoryFilmsDTO> filmsByCategory;

    public Integer getActorId() {
        return actorId;
    }

    public void setActorId(Integer actorId) {
        this.actorId = actorId;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public List<CategoryFilmsDTO> getFilmsByCategory() {
        return filmsByCategory;
    }

    public void setFilmsByCategory(List<CategoryFilmsDTO> filmsByCategory) {
        this.filmsByCategory = filmsByCategory;
    }
}
