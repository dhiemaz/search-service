package com.wego.flight.search.infrastructure.persistence.adapter;

import com.wego.flight.search.domain.model.Airline;
import com.wego.flight.search.infrastructure.persistence.entity.AirlineEntity;
import com.wego.flight.search.infrastructure.persistence.repository.SpringDataAirlineRepository;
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
class AirlineRepositoryAdapterTest {

    @Mock
    private SpringDataAirlineRepository jpaRepository;

    private AirlineRepositoryAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new AirlineRepositoryAdapter(jpaRepository);
    }

    @Test
    void findByIataCode_shouldReturnAirlineWhenFound() {
        AirlineEntity entity = new AirlineEntity("UA", "United Airlines");
        when(jpaRepository.findById("UA")).thenReturn(Optional.of(entity));

        Optional<Airline> result = adapter.findByIataCode("UA");

        assertThat(result).isPresent();
        assertThat(result.get().getIataCode()).isEqualTo("UA");
        assertThat(result.get().getName()).isEqualTo("United Airlines");
    }

    @Test
    void findByIataCode_shouldReturnEmptyWhenNotFound() {
        when(jpaRepository.findById("XX")).thenReturn(Optional.empty());

        Optional<Airline> result = adapter.findByIataCode("XX");

        assertThat(result).isEmpty();
    }

    @Test
    void findAll_shouldReturnAllAirlines() {
        List<AirlineEntity> entities = List.of(
                new AirlineEntity("UA", "United Airlines"),
                new AirlineEntity("DL", "Delta Air Lines")
        );
        when(jpaRepository.findAll()).thenReturn(entities);

        List<Airline> result = adapter.findAll();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getIataCode()).isEqualTo("UA");
        assertThat(result.get(1).getIataCode()).isEqualTo("DL");
    }

    @Test
    void findAll_shouldReturnEmptyListWhenNoneExist() {
        when(jpaRepository.findAll()).thenReturn(List.of());

        List<Airline> result = adapter.findAll();

        assertThat(result).isEmpty();
    }

    @Test
    void existsByIataCode_shouldReturnTrueWhenExists() {
        when(jpaRepository.existsById("UA")).thenReturn(true);

        assertThat(adapter.existsByIataCode("UA")).isTrue();
    }

    @Test
    void existsByIataCode_shouldReturnFalseWhenNotExists() {
        when(jpaRepository.existsById("XX")).thenReturn(false);

        assertThat(adapter.existsByIataCode("XX")).isFalse();
    }
}