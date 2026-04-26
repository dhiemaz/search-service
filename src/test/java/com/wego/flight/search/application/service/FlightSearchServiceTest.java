package com.wego.flight.search.application.service;

import com.wego.flight.search.application.dto.FlightSearchCommand;
import com.wego.flight.search.application.port.output.FlightSearchProviderPort;
import com.wego.flight.search.domain.model.*;
import com.wego.flight.search.domain.repository.AirportRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FlightSearchServiceTest {

    @Mock
    private FlightSearchProviderPort provider1;

    @Mock
    private FlightSearchProviderPort provider2;

    @Mock
    private AirportRepository airportRepository;

    private FlightSearchService service;

    @BeforeEach
    void setUp() {
        service = new FlightSearchService(List.of(provider1, provider2), airportRepository);
    }

    private FlightSearchCommand defaultCommand() {
        return FlightSearchCommand.builder()
                .origin("JFK")
                .destination("LAX")
                .departureDate(LocalDate.of(2026, 6, 15))
                .tripType(TripType.ONE_WAY)
                .adults(1)
                .children(0)
                .infants(0)
                .cabinClass(CabinClass.ECONOMY)
                .directOnly(false)
                .maxResults(20)
                .build();
    }

    private FlightOption buildOption(String carrier, BigDecimal price, int durationMinutes, int segments) {
        List<FlightSegment> segList = new java.util.ArrayList<>();
        for (int i = 0; i < segments; i++) {
            segList.add(FlightSegment.builder()
                    .carrier(carrier)
                    .flightNumber(carrier + "100")
                    .departureAirport("JFK")
                    .arrivalAirport("LAX")
                    .departureTime(LocalDateTime.of(2026, 6, 15, 8, 0))
                    .arrivalTime(LocalDateTime.of(2026, 6, 15, 8, 0).plusMinutes(durationMinutes))
                    .duration(Duration.ofMinutes(durationMinutes))
                    .aircraftType("Boeing 737")
                    .build());
        }

        PricingInfo pricing = PricingInfo.builder()
                .totalPrice(price)
                .currency("USD")
                .passengerBreakdown(List.of(new PassengerPricing("ADULT", 1, price)))
                .taxes(BigDecimal.TEN)
                .fees(BigDecimal.valueOf(5))
                .build();

        return FlightOption.builder()
                .segments(segList)
                .pricing(pricing)
                .providers(List.of("test-provider"))
                .build();
    }

    @Test
    void search_shouldAggregateResultsFromAllProviders() {
        when(airportRepository.existsByIataCode("JFK")).thenReturn(true);
        when(airportRepository.existsByIataCode("LAX")).thenReturn(true);
        when(provider1.getProviderName()).thenReturn("provider1");
        when(provider2.getProviderName()).thenReturn("provider2");
        when(provider1.search(any())).thenReturn(List.of(buildOption("UA", BigDecimal.valueOf(500), 300, 1)));
        when(provider2.search(any())).thenReturn(List.of(buildOption("DL", BigDecimal.valueOf(450), 320, 1)));

        SearchResult result = service.search(defaultCommand());

        assertThat(result.getResults()).hasSize(2);
        assertThat(result.getSearchId()).isNotBlank();
        assertThat(result.getMetadata().getProvidersQueried()).containsExactly("provider1", "provider2");
        assertThat(result.getMetadata().getProvidersResponded()).containsExactly("provider1", "provider2");
    }

    @Test
    void search_shouldThrowWhenOriginAirportUnknown() {
        when(airportRepository.existsByIataCode("XXX")).thenReturn(false);

        FlightSearchCommand command = FlightSearchCommand.builder()
                .origin("XXX")
                .destination("LAX")
                .departureDate(LocalDate.of(2026, 6, 15))
                .tripType(TripType.ONE_WAY)
                .adults(1)
                .cabinClass(CabinClass.ECONOMY)
                .build();

        assertThatThrownBy(() -> service.search(command))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown origin airport");
    }

    @Test
    void search_shouldThrowWhenDestinationAirportUnknown() {
        when(airportRepository.existsByIataCode("JFK")).thenReturn(true);
        when(airportRepository.existsByIataCode("XXX")).thenReturn(false);

        FlightSearchCommand command = FlightSearchCommand.builder()
                .origin("JFK")
                .destination("XXX")
                .departureDate(LocalDate.of(2026, 6, 15))
                .tripType(TripType.ONE_WAY)
                .adults(1)
                .cabinClass(CabinClass.ECONOMY)
                .build();

        assertThatThrownBy(() -> service.search(command))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown destination airport");
    }

    @Test
    void search_shouldThrowWhenOriginAndDestinationAreSame() {
        when(airportRepository.existsByIataCode("JFK")).thenReturn(true);

        FlightSearchCommand command = FlightSearchCommand.builder()
                .origin("JFK")
                .destination("JFK")
                .departureDate(LocalDate.of(2026, 6, 15))
                .tripType(TripType.ONE_WAY)
                .adults(1)
                .cabinClass(CabinClass.ECONOMY)
                .build();

        assertThatThrownBy(() -> service.search(command))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Origin and destination must be different");
    }

    @Test
    void search_shouldFilterDirectOnlyFlights() {
        when(airportRepository.existsByIataCode("JFK")).thenReturn(true);
        when(airportRepository.existsByIataCode("LAX")).thenReturn(true);
        when(provider1.getProviderName()).thenReturn("p1");
        when(provider2.getProviderName()).thenReturn("p2");

        FlightOption direct = buildOption("UA", BigDecimal.valueOf(500), 300, 1);
        FlightOption oneStop = buildOption("DL", BigDecimal.valueOf(350), 200, 2);

        when(provider1.search(any())).thenReturn(List.of(direct));
        when(provider2.search(any())).thenReturn(List.of(oneStop));

        FlightSearchCommand command = FlightSearchCommand.builder()
                .origin("JFK")
                .destination("LAX")
                .departureDate(LocalDate.of(2026, 6, 15))
                .tripType(TripType.ONE_WAY)
                .adults(1)
                .cabinClass(CabinClass.ECONOMY)
                .directOnly(true)
                .maxResults(20)
                .build();

        SearchResult result = service.search(command);

        assertThat(result.getResults()).hasSize(1);
        assertThat(result.getResults().get(0).getSegments()).hasSize(1);
    }

    @Test
    void search_shouldFilterByMaxStops() {
        when(airportRepository.existsByIataCode("JFK")).thenReturn(true);
        when(airportRepository.existsByIataCode("LAX")).thenReturn(true);
        when(provider1.getProviderName()).thenReturn("p1");
        when(provider2.getProviderName()).thenReturn("p2");

        FlightOption direct = buildOption("UA", BigDecimal.valueOf(500), 300, 1);
        FlightOption twoStops = buildOption("DL", BigDecimal.valueOf(250), 150, 3);

        when(provider1.search(any())).thenReturn(List.of(direct));
        when(provider2.search(any())).thenReturn(List.of(twoStops));

        FlightSearchCommand command = FlightSearchCommand.builder()
                .origin("JFK")
                .destination("LAX")
                .departureDate(LocalDate.of(2026, 6, 15))
                .tripType(TripType.ONE_WAY)
                .adults(1)
                .cabinClass(CabinClass.ECONOMY)
                .maxStops(1)
                .maxResults(20)
                .build();

        SearchResult result = service.search(command);

        assertThat(result.getResults()).hasSize(1);
        assertThat(result.getResults().get(0).getSegments()).hasSize(1);
    }

    @Test
    void search_shouldFilterByPreferredAirlines() {
        when(airportRepository.existsByIataCode("JFK")).thenReturn(true);
        when(airportRepository.existsByIataCode("LAX")).thenReturn(true);
        when(provider1.getProviderName()).thenReturn("p1");
        when(provider2.getProviderName()).thenReturn("p2");

        FlightOption uaFlight = buildOption("UA", BigDecimal.valueOf(500), 300, 1);
        FlightOption dlFlight = buildOption("DL", BigDecimal.valueOf(450), 320, 1);

        when(provider1.search(any())).thenReturn(List.of(uaFlight));
        when(provider2.search(any())).thenReturn(List.of(dlFlight));

        FlightSearchCommand command = FlightSearchCommand.builder()
                .origin("JFK")
                .destination("LAX")
                .departureDate(LocalDate.of(2026, 6, 15))
                .tripType(TripType.ONE_WAY)
                .adults(1)
                .cabinClass(CabinClass.ECONOMY)
                .preferredAirlines(List.of("UA"))
                .maxResults(20)
                .build();

        SearchResult result = service.search(command);

        assertThat(result.getResults()).hasSize(1);
        assertThat(result.getResults().get(0).getSegments().get(0).getCarrier()).isEqualTo("UA");
    }

    @Test
    void search_shouldLimitResultsByMaxResults() {
        when(airportRepository.existsByIataCode("JFK")).thenReturn(true);
        when(airportRepository.existsByIataCode("LAX")).thenReturn(true);
        when(provider1.getProviderName()).thenReturn("p1");
        when(provider2.getProviderName()).thenReturn("p2");

        when(provider1.search(any())).thenReturn(List.of(
                buildOption("UA", BigDecimal.valueOf(500), 300, 1),
                buildOption("DL", BigDecimal.valueOf(450), 320, 1)
        ));
        when(provider2.search(any())).thenReturn(List.of(
                buildOption("AA", BigDecimal.valueOf(400), 310, 1)
        ));

        FlightSearchCommand command = FlightSearchCommand.builder()
                .origin("JFK")
                .destination("LAX")
                .departureDate(LocalDate.of(2026, 6, 15))
                .tripType(TripType.ONE_WAY)
                .adults(1)
                .cabinClass(CabinClass.ECONOMY)
                .maxResults(2)
                .build();

        SearchResult result = service.search(command);

        assertThat(result.getResults()).hasSize(2);
    }

    @Test
    void search_shouldCalculateRankingScores() {
        when(airportRepository.existsByIataCode("JFK")).thenReturn(true);
        when(airportRepository.existsByIataCode("LAX")).thenReturn(true);
        when(provider1.getProviderName()).thenReturn("p1");
        when(provider2.getProviderName()).thenReturn("p2");

        when(provider1.search(any())).thenReturn(List.of(
                buildOption("UA", BigDecimal.valueOf(500), 300, 1),
                buildOption("DL", BigDecimal.valueOf(300), 400, 1)
        ));
        when(provider2.search(any())).thenReturn(List.of());

        SearchResult result = service.search(defaultCommand());

        assertThat(result.getResults()).allSatisfy(option ->
                assertThat(option.getRankingScore()).isBetween(0.0, 1.0)
        );
        // Results should be sorted by ranking score descending
        assertThat(result.getResults().get(0).getRankingScore())
                .isGreaterThanOrEqualTo(result.getResults().get(1).getRankingScore());
    }

    @Test
    void search_shouldHandleProviderFailureGracefully() {
        when(airportRepository.existsByIataCode("JFK")).thenReturn(true);
        when(airportRepository.existsByIataCode("LAX")).thenReturn(true);
        when(provider1.getProviderName()).thenReturn("p1");
        when(provider2.getProviderName()).thenReturn("p2");

        when(provider1.search(any())).thenReturn(List.of(buildOption("UA", BigDecimal.valueOf(500), 300, 1)));
        when(provider2.search(any())).thenThrow(new RuntimeException("Provider down"));

        SearchResult result = service.search(defaultCommand());

        assertThat(result.getResults()).hasSize(1);
        assertThat(result.getMetadata().getProvidersResponded()).containsExactly("p1");
        assertThat(result.getMetadata().getWarnings()).hasSize(1);
    }

    @Test
    void search_shouldRecordExecutionTime() {
        when(airportRepository.existsByIataCode("JFK")).thenReturn(true);
        when(airportRepository.existsByIataCode("LAX")).thenReturn(true);
        when(provider1.getProviderName()).thenReturn("p1");
        when(provider2.getProviderName()).thenReturn("p2");
        when(provider1.search(any())).thenReturn(List.of());
        when(provider2.search(any())).thenReturn(List.of());

        SearchResult result = service.search(defaultCommand());

        assertThat(result.getMetadata().getSearchExecutionTimeMs()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void search_shouldThrowWhenRoundTripWithoutReturnDate() {
        when(airportRepository.existsByIataCode("JFK")).thenReturn(true);
        when(airportRepository.existsByIataCode("LAX")).thenReturn(true);

        FlightSearchCommand command = FlightSearchCommand.builder()
                .origin("JFK")
                .destination("LAX")
                .departureDate(LocalDate.of(2026, 6, 15))
                .returnDate(null)
                .tripType(TripType.ROUND_TRIP)
                .adults(1)
                .cabinClass(CabinClass.ECONOMY)
                .build();

        assertThatThrownBy(() -> service.search(command))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Return date is required for round-trip");
    }

    @Test
    void search_shouldThrowWhenReturnDateBeforeDepartureDate() {
        when(airportRepository.existsByIataCode("JFK")).thenReturn(true);
        when(airportRepository.existsByIataCode("LAX")).thenReturn(true);

        FlightSearchCommand command = FlightSearchCommand.builder()
                .origin("JFK")
                .destination("LAX")
                .departureDate(LocalDate.of(2026, 6, 15))
                .returnDate(LocalDate.of(2026, 6, 10))
                .tripType(TripType.ROUND_TRIP)
                .adults(1)
                .cabinClass(CabinClass.ECONOMY)
                .build();

        assertThatThrownBy(() -> service.search(command))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Return date must be on or after departure date");
    }
}