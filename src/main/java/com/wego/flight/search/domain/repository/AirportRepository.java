package com.wego.flight.search.domain.repository;

import com.wego.flight.search.domain.model.Airport;

import java.util.List;
import java.util.Optional;

public interface AirportRepository {

    Optional<Airport> findByIataCode(String iataCode);

    List<Airport> findAll();

    boolean existsByIataCode(String iataCode);
}
