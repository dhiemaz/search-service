package com.wego.flight.search.infrastructure.persistence.adapter;

import com.wego.flight.search.domain.model.Airport;
import com.wego.flight.search.infrastructure.persistence.entity.AirportEntity;
import com.wego.flight.search.infrastructure.persistence.repository.SpringDataAirportRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AirportRepositoryAdapterTest {

    @Mock
    private SpringDataAirportRepository jpaRepository;

    private AirportRepositoryAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new AirportRepositoryAdapter(jpaRepository);
    }

    @Test
    void findByIataCode_shouldReturnAirportWhenFound() {
        AirportEntity entity = new AirportEntity("JFK", "John F. Kennedy International Airport");
        when(jpaRepository.findById("JFK")).thenReturn(Optional.of(entity));

        Optional<Airport> result = adapter.findByIataCode("JFK");

        assertThat(result).isPresent();
        assertThat(result.get().getIataCode()).isEqualTo("JFK");
        assertThat(result.get().getName()).isEqualTo("John F. Kennedy International Airport");
    }

    @Test
    void findByIataCode_shouldReturnEmptyWhenNotFound() {
        when(jpaRepository.findById("XXX")).thenReturn(Optional.empty());

        Optional<Airport> result = adapter.findByIataCode("XXX");

        assertThat(result).isEmpty();
    }

    @Test
    void findAll_shouldReturnAllAirports() {
        List<AirportEntity> entities = List.of(
                new AirportEntity("JFK", "John F. Kennedy International Airport"),
                new AirportEntity("LAX", "Los Angeles International Airport")
        );
        when(jpaRepository.findAll()).thenReturn(entities);

        List<Airport> result = adapter.findAll();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getIataCode()).isEqualTo("JFK");
        assertThat(result.get(1).getIataCode()).isEqualTo("LAX");
    }

    @Test
    void findAll_shouldReturnEmptyListWhenNoneExist() {
        when(jpaRepository.findAll()).thenReturn(List.of());

        List<Airport> result = adapter.findAll();

        assertThat(result).isEmpty();
    }

    @Test
    void existsByIataCode_shouldReturnTrueWhenExists() {
        when(jpaRepository.existsById("JFK")).thenReturn(true);

        assertThat(adapter.existsByIataCode("JFK")).isTrue();
    }

    @Test
    void existsByIataCode_shouldReturnFalseWhenNotExists() {
        when(jpaRepository.existsById("XXX")).thenReturn(false);

        assertThat(adapter.existsByIataCode("XXX")).isFalse();
    }
}