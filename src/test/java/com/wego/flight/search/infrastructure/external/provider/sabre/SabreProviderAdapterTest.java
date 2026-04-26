package com.wego.flight.search.infrastructure.external.provider.sabre;

import com.wego.flight.search.domain.model.*;
import com.wego.flight.search.infrastructure.external.provider.sabre.dto.SabreFlightResponse;
import com.wego.flight.search.infrastructure.external.provider.sabre.dto.SabreFlightResponse.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SabreProviderAdapterTest {

    @Mock
    private SabreClient sabreClient;

    private SabreProviderAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new SabreProviderAdapter(sabreClient);
    }

    private SearchCriteria defaultCriteria() {
        return SearchCriteria.builder()
                .origin("JFK")
                .destination("LAX")
                .departureDate(LocalDate.of(2026, 6, 15))
                .tripType(TripType.ONE_WAY)
                .adults(1)
                .cabinClass(CabinClass.ECONOMY)
                .build();
    }

    private SabreFlightResponse singleItineraryResponse() {
        SabreSchedule schedule = SabreSchedule.builder()
                .carrier("UA")
                .flightNumber("UA456")
                .departure(SabreEndpoint.builder().airport("JFK").dateTime(LocalDateTime.of(2026, 6, 15, 9, 0)).build())
                .arrival(SabreEndpoint.builder().airport("LAX").dateTime(LocalDateTime.of(2026, 6, 15, 12, 0)).build())
                .elapsedTime("PT5H")
                .equipment(SabreEquipment.builder().code("781").name("Boeing 787-10").build())
                .build();

        SabreLeg leg = SabreLeg.builder()
                .elapsedTime("PT5H")
                .schedules(List.of(schedule))
                .build();

        SabreItinerary itinerary = SabreItinerary.builder()
                .id("1")
                .legs(List.of(leg))
                .pricingInformation(SabrePricingInformation.builder()
                        .fare(SabreFare.builder()
                                .currencyCode("USD")
                                .baseFare(BigDecimal.valueOf(450))
                                .totalTax(BigDecimal.valueOf(54))
                                .totalFees(BigDecimal.valueOf(18))
                                .totalFare(BigDecimal.valueOf(522))
                                .passengerFares(List.of(SabrePassengerFare.builder()
                                        .passengerType("ADT")
                                        .passengerCount(1)
                                        .farePerPassenger(BigDecimal.valueOf(450))
                                        .build()))
                                .build())
                        .build())
                .build();

        return SabreFlightResponse.builder()
                .groupedItineraryResponse(List.of(itinerary))
                .build();
    }

    @Test
    void getProviderName_shouldReturnSabre() {
        assertThat(adapter.getProviderName()).isEqualTo("sabre");
    }

    @Test
    void search_shouldMapSegmentsCorrectly() {
        when(sabreClient.searchFlights(any())).thenReturn(singleItineraryResponse());

        List<FlightOption> results = adapter.search(defaultCriteria());

        assertThat(results).hasSize(1);
        FlightSegment seg = results.get(0).getSegments().get(0);
        assertThat(seg.getCarrier()).isEqualTo("UA");
        assertThat(seg.getFlightNumber()).isEqualTo("UA456");
        assertThat(seg.getDepartureAirport()).isEqualTo("JFK");
        assertThat(seg.getArrivalAirport()).isEqualTo("LAX");
        assertThat(seg.getDuration()).hasHours(5);
        assertThat(seg.getAircraftType()).isEqualTo("Boeing 787-10");
    }

    @Test
    void search_shouldMapPricingCorrectly() {
        when(sabreClient.searchFlights(any())).thenReturn(singleItineraryResponse());

        List<FlightOption> results = adapter.search(defaultCriteria());

        PricingInfo pricing = results.get(0).getPricing();
        assertThat(pricing.getTotalPrice()).isEqualByComparingTo(BigDecimal.valueOf(522));
        assertThat(pricing.getCurrency()).isEqualTo("USD");
        assertThat(pricing.getTaxes()).isEqualByComparingTo(BigDecimal.valueOf(54));
        assertThat(pricing.getFees()).isEqualByComparingTo(BigDecimal.valueOf(18));
    }

    @Test
    void search_shouldMapPassengerTypeFromSabreCode() {
        when(sabreClient.searchFlights(any())).thenReturn(singleItineraryResponse());

        List<FlightOption> results = adapter.search(defaultCriteria());

        List<PassengerPricing> breakdown = results.get(0).getPricing().getPassengerBreakdown();
        assertThat(breakdown).hasSize(1);
        assertThat(breakdown.get(0).getType()).isEqualTo("ADULT");
        assertThat(breakdown.get(0).getCount()).isEqualTo(1);
    }

    @Test
    void search_shouldSetProviderName() {
        when(sabreClient.searchFlights(any())).thenReturn(singleItineraryResponse());

        List<FlightOption> results = adapter.search(defaultCriteria());

        assertThat(results.get(0).getProviders()).containsExactly("sabre");
    }

    @Test
    void search_shouldMapMultiplePassengerTypes() {
        SabreFlightResponse base = singleItineraryResponse();
        SabreItinerary itinerary = base.getGroupedItineraryResponse().get(0);

        SabreFare multiPassengerFare = SabreFare.builder()
                .currencyCode("USD")
                .baseFare(BigDecimal.valueOf(900))
                .totalTax(BigDecimal.valueOf(108))
                .totalFees(BigDecimal.valueOf(20))
                .totalFare(BigDecimal.valueOf(1028))
                .passengerFares(List.of(
                        SabrePassengerFare.builder().passengerType("ADT").passengerCount(2).farePerPassenger(BigDecimal.valueOf(400)).build(),
                        SabrePassengerFare.builder().passengerType("CNN").passengerCount(1).farePerPassenger(BigDecimal.valueOf(300)).build(),
                        SabrePassengerFare.builder().passengerType("INF").passengerCount(1).farePerPassenger(BigDecimal.valueOf(40)).build()
                ))
                .build();

        SabreItinerary updated = SabreItinerary.builder()
                .id(itinerary.getId())
                .legs(itinerary.getLegs())
                .pricingInformation(SabrePricingInformation.builder().fare(multiPassengerFare).build())
                .build();

        when(sabreClient.searchFlights(any())).thenReturn(
                SabreFlightResponse.builder().groupedItineraryResponse(List.of(updated)).build());

        List<FlightOption> results = adapter.search(defaultCriteria());

        List<PassengerPricing> breakdown = results.get(0).getPricing().getPassengerBreakdown();
        assertThat(breakdown).hasSize(3);
        assertThat(breakdown).anyMatch(p -> p.getType().equals("ADULT") && p.getCount() == 2);
        assertThat(breakdown).anyMatch(p -> p.getType().equals("CHILD") && p.getCount() == 1);
        assertThat(breakdown).anyMatch(p -> p.getType().equals("INFANT") && p.getCount() == 1);
    }

    @Test
    void search_shouldPropagateClientException() {
        when(sabreClient.searchFlights(any())).thenThrow(new RuntimeException("Gateway timeout"));

        assertThatThrownBy(() -> adapter.search(defaultCriteria()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Gateway timeout");
    }

    @Test
    void search_shouldMapMultiSegmentItinerary() {
        SabreSchedule sched1 = SabreSchedule.builder()
                .carrier("SQ").flightNumber("SQ300")
                .departure(SabreEndpoint.builder().airport("JFK").dateTime(LocalDateTime.of(2026, 6, 15, 10, 0)).build())
                .arrival(SabreEndpoint.builder().airport("SIN").dateTime(LocalDateTime.of(2026, 6, 16, 6, 0)).build())
                .elapsedTime("PT18H")
                .equipment(SabreEquipment.builder().code("359").name("Airbus A350-900").build())
                .build();

        SabreSchedule sched2 = SabreSchedule.builder()
                .carrier("SQ").flightNumber("SQ400")
                .departure(SabreEndpoint.builder().airport("SIN").dateTime(LocalDateTime.of(2026, 6, 16, 8, 0)).build())
                .arrival(SabreEndpoint.builder().airport("LAX").dateTime(LocalDateTime.of(2026, 6, 16, 14, 0)).build())
                .elapsedTime("PT15H")
                .equipment(SabreEquipment.builder().code("77W").name("Boeing 777-300ER").build())
                .build();

        SabreLeg leg = SabreLeg.builder().elapsedTime("PT35H").schedules(List.of(sched1, sched2)).build();

        SabreItinerary itinerary = SabreItinerary.builder()
                .id("multi")
                .legs(List.of(leg))
                .pricingInformation(singleItineraryResponse().getGroupedItineraryResponse().get(0).getPricingInformation())
                .build();

        when(sabreClient.searchFlights(any())).thenReturn(
                SabreFlightResponse.builder().groupedItineraryResponse(List.of(itinerary)).build());

        List<FlightOption> results = adapter.search(defaultCriteria());

        assertThat(results.get(0).getSegments()).hasSize(2);
        assertThat(results.get(0).getSegments().get(0).getDepartureAirport()).isEqualTo("JFK");
        assertThat(results.get(0).getSegments().get(0).getArrivalAirport()).isEqualTo("SIN");
        assertThat(results.get(0).getSegments().get(1).getDepartureAirport()).isEqualTo("SIN");
        assertThat(results.get(0).getSegments().get(1).getArrivalAirport()).isEqualTo("LAX");
    }
}