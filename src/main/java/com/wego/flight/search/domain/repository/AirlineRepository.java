package com.wego.flight.search.domain.repository;

import com.wego.flight.search.domain.model.Airline;

import java.util.List;
import java.util.Optional;

public interface AirlineRepository {

    Optional<Airline> findByIataCode(String iataCode);

    List<Airline> findAll();

    boolean existsByIataCode(String iataCode);
}
