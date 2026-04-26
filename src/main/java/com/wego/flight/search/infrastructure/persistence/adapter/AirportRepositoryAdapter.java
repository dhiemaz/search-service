package com.wego.flight.search.infrastructure.persistence.adapter;

import com.wego.flight.search.domain.model.Airport;
import com.wego.flight.search.domain.repository.AirportRepository;
import com.wego.flight.search.infrastructure.persistence.repository.SpringDataAirportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class AirportRepositoryAdapter implements AirportRepository {

    private final SpringDataAirportRepository jpaRepository;

    @Override
    public Optional<Airport> findByIataCode(String iataCode) {
        return jpaRepository.findById(iataCode)
                .map(entity -> new Airport(entity.getIataCode(), entity.getName()));
    }

    @Override
    public List<Airport> findAll() {
        return jpaRepository.findAll().stream()
                .map(entity -> new Airport(entity.getIataCode(), entity.getName()))
                .toList();
    }

    @Override
    public boolean existsByIataCode(String iataCode) {
        return jpaRepository.existsById(iataCode);
    }
}
