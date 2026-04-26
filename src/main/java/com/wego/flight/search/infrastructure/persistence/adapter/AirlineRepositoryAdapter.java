package com.wego.flight.search.infrastructure.persistence.adapter;

import com.wego.flight.search.domain.model.Airline;
import com.wego.flight.search.domain.repository.AirlineRepository;
import com.wego.flight.search.infrastructure.persistence.repository.SpringDataAirlineRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class AirlineRepositoryAdapter implements AirlineRepository {

    private final SpringDataAirlineRepository jpaRepository;

    @Override
    public Optional<Airline> findByIataCode(String iataCode) {
        return jpaRepository.findById(iataCode)
                .map(entity -> new Airline(entity.getIataCode(), entity.getName()));
    }

    @Override
    public List<Airline> findAll() {
        return jpaRepository.findAll().stream()
                .map(entity -> new Airline(entity.getIataCode(), entity.getName()))
                .toList();
    }

    @Override
    public boolean existsByIataCode(String iataCode) {
        return jpaRepository.existsById(iataCode);
    }
}
