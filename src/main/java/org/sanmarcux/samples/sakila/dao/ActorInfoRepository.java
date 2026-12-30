package org.sanmarcux.samples.sakila.dao;

import org.sanmarcux.samples.sakila.dao.model.ActorInfo;
import org.springframework.data.repository.Repository;

import java.util.Optional;

/**
 * One actor at a time, on purpose: the view cannot be written to, and reading all of it is slow
 * because it builds the text of every actor.
 */
public interface ActorInfoRepository extends Repository<ActorInfo, Integer> {

    Optional<ActorInfo> findById(Integer actorId);
}
