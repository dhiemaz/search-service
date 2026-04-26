package com.wego.flight.search.presentation.mapper;

import com.wego.flight.search.application.dto.FlightSearchCommand;
import com.wego.flight.search.domain.model.*;
import com.wego.flight.search.presentation.request.FilterRequest;
import com.wego.flight.search.presentation.request.FlightSearchRequest;
import com.wego.flight.search.presentation.request.PassengerRequest;
import com.wego.flight.search.presentation.response.FlightSearchResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FlightSearchMapperTest {

    private FlightSearchMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new FlightSearchMapper();
    }

    @Test
    void toCommand_shouldMapAllFieldsCorrectly() {
        PassengerRequest passengers = new PassengerRequest(2, 1, 1);
        FilterRequest filters = new FilterRequest(true, 2, List.of("UA", "DL"), 10);
        FlightSearchRequest request = new FlightSearchRequest(
                "jfk", "lax",
                LocalDate.of(2026, 6, 15), LocalDate.of(2026, 6, 22),
                "round_trip", passengers, "business", filters
        );

        FlightSearchCommand command = mapper.toCommand(request);

        assertThat(command.getOrigin()).isEqualTo("JFK");
        assertThat(command.getDestination()).isEqualTo("LAX");
        assertThat(command.getDepartureDate()).isEqualTo(LocalDate.of(2026, 6, 15));
        assertThat(command.getReturnDate()).isEqualTo(LocalDate.of(2026, 6, 22));
        assertThat(command.getTripType()).isEqualTo(TripType.ROUND_TRIP);
        assertThat(command.getAdults()).isEqualTo(2);
        assertThat(command.getChildren()).isEqualTo(1);
        assertThat(command.getInfants()).isEqualTo(1);
        assertThat(command.getCabinClass()).isEqualTo(CabinClass.BUSINESS);
        assertThat(command.isDirectOnly()).isTrue();
        assertThat(command.getMaxStops()).isEqualTo(2);
        assertThat(command.getPreferredAirlines()).containsExactly("UA", "DL");
        assertThat(command.getMaxResults()).isEqualTo(10);
    }

    @Test
    void toCommand_shouldHandleNullFilters() {
        PassengerRequest passengers = new PassengerRequest(1, 0, 0);
        FlightSearchRequest request = new FlightSearchRequest(
                "JFK", "LAX",
                LocalDate.of(2026, 6, 15), null,
                "ONE_WAY", passengers, "ECONOMY", null
        );

        FlightSearchCommand command = mapper.toCommand(request);

        assertThat(command.isDirectOnly()).isFalse();
        assertThat(command.getMaxStops()).isNull();
        assertThat(command.getPreferredAirlines()).isNull();
        assertThat(command.getMaxResults()).isEqualTo(20);
    }

    @Test
    void toCommand_shouldUpperCaseOriginAndDestination() {
        PassengerRequest passengers = new PassengerRequest(1, 0, 0);
        FlightSearchRequest request = new FlightSearchRequest(
                "jfk", "lax",
                LocalDate.of(2026, 6, 15), null,
                "ONE_WAY", passengers, "ECONOMY", null
        );

        FlightSearchCommand command = mapper.toCommand(request);

        assertThat(command.getOrigin()).isEqualTo("JFK");
        assertThat(command.getDestination()).isEqualTo("LAX");
    }

    @Test
    void toResponse_shouldMapAllFieldsCorrectly() {
        FlightSegment segment = FlightSegment.builder()
                .carrier("UA")
                .flightNumber("UA100")
                .departureAirport("JFK")
                .arrivalAirport("LAX")
                .departureTime(LocalDateTime.of(2026, 6, 15, 8, 0))
                .arrivalTime(LocalDateTime.of(2026, 6, 15, 11, 30))
                .duration(Duration.ofMinutes(330))
                .aircraftType("Boeing 787")
                .build();

        PricingInfo pricing = PricingInfo.builder()
                .totalPrice(BigDecimal.valueOf(500))
                .currency("USD")
                .passengerBreakdown(List.of(new PassengerPricing("ADULT", 1, BigDecimal.valueOf(450))))
                .taxes(BigDecimal.valueOf(30))
                .fees(BigDecimal.valueOf(20))
                .build();

        FlightOption option = FlightOption.builder()
                .segments(List.of(segment))
                .pricing(pricing)
                .providers(List.of("sabre"))
                .rankingScore(0.92)
                .build();

        SearchMetadata metadata = SearchMetadata.builder()
                .providersQueried(List.of("sabre", "amadeus"))
                .providersResponded(List.of("sabre"))
                .searchExecutionTimeMs(150)
                .warnings(List.of("Provider 'amadeus' failed"))
                .build();

        SearchResult result = SearchResult.builder()
                .searchId("test-id-123")
                .results(List.of(option))
                .metadata(metadata)
                .build();

        FlightSearchResponse response = mapper.toResponse(result);

        assertThat(response.getSearchId()).isEqualTo("test-id-123");
        assertThat(response.getResults()).hasSize(1);

        var optionResponse = response.getResults().get(0);
        assertThat(optionResponse.getSegments()).hasSize(1);
        assertThat(optionResponse.getSegments().get(0).getCarrier()).isEqualTo("UA");
        assertThat(optionResponse.getSegments().get(0).getFlightNumber()).isEqualTo("UA100");
        assertThat(optionResponse.getSegments().get(0).getDuration()).isEqualTo("PT5H30M");
        assertThat(optionResponse.getPricing().getTotalPrice()).isEqualByComparingTo(BigDecimal.valueOf(500));
        assertThat(optionResponse.getPricing().getCurrency()).isEqualTo("USD");
        assertThat(optionResponse.getPricing().getPassengerBreakdown()).hasSize(1);
        assertThat(optionResponse.getProviders()).containsExactly("sabre");
        assertThat(optionResponse.getRankingScore()).isEqualTo(0.92);

        assertThat(response.getMetadata().getProvidersQueried()).containsExactly("sabre", "amadeus");
        assertThat(response.getMetadata().getProvidersResponded()).containsExactly("sabre");
        assertThat(response.getMetadata().getSearchExecutionTimeMs()).isEqualTo(150);
        assertThat(response.getMetadata().getWarnings()).containsExactly("Provider 'amadeus' failed");
    }

    @Test
    void toCommand_shouldThrowOnInvalidTripType() {
        PassengerRequest passengers = new PassengerRequest(1, 0, 0);
        FlightSearchRequest request = new FlightSearchRequest(
                "JFK", "LAX",
                LocalDate.of(2026, 6, 15), null,
                "INVALID_TYPE", passengers, "ECONOMY", null
        );

        assertThatThrownBy(() -> mapper.toCommand(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid tripType")
                .hasMessageContaining("ONE_WAY")
                .hasMessageContaining("ROUND_TRIP");
    }

    @Test
    void toCommand_shouldThrowOnInvalidCabinClass() {
        PassengerRequest passengers = new PassengerRequest(1, 0, 0);
        FlightSearchRequest request = new FlightSearchRequest(
                "JFK", "LAX",
                LocalDate.of(2026, 6, 15), null,
                "ONE_WAY", passengers, "SUPER_FIRST", null
        );

        assertThatThrownBy(() -> mapper.toCommand(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid cabinClass")
                .hasMessageContaining("ECONOMY")
                .hasMessageContaining("BUSINESS");
    }
}