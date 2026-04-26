package com.wego.flight.search.infrastructure.external.provider.amadeus;

import com.wego.flight.search.domain.model.*;
import com.wego.flight.search.infrastructure.external.provider.amadeus.dto.AmadeusFlightResponse;
import com.wego.flight.search.infrastructure.external.provider.amadeus.dto.AmadeusFlightResponse.*;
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
class AmadeusProviderAdapterTest {

    @Mock
    private AmadeusClient amadeusClient;

    private AmadeusProviderAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new AmadeusProviderAdapter(amadeusClient);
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

    private AmadeusFlightResponse singleOfferResponse() {
        AmadeusSegment segment = AmadeusSegment.builder()
                .carrierCode("BA")
                .number("BA117")
                .departure(AmadeusLocation.builder().iataCode("JFK").at(LocalDateTime.of(2026, 6, 15, 10, 0)).build())
                .arrival(AmadeusLocation.builder().iataCode("LAX").at(LocalDateTime.of(2026, 6, 15, 13, 30)).build())
                .duration("PT5H30M")
                .aircraft(AmadeusAircraft.builder().code("77W").name("Boeing 777-300ER").build())
                .build();

        AmadeusItinerary itinerary = AmadeusItinerary.builder()
                .duration("PT5H30M")
                .segments(List.of(segment))
                .build();

        AmadeusPrice price = AmadeusPrice.builder()
                .currency("USD")
                .grandTotal(BigDecimal.valueOf(580))
                .total(BigDecimal.valueOf(560))
                .base(BigDecimal.valueOf(500))
                .taxes(List.of(AmadeusTax.builder().amount(BigDecimal.valueOf(60)).code("YQ").build()))
                .fees(List.of(AmadeusFee.builder().amount(BigDecimal.valueOf(20)).type("TICKETING").build()))
                .build();

        AmadeusTravelerPricing traveler = AmadeusTravelerPricing.builder()
                .travelerId("1")
                .travelerType("ADULT")
                .price(AmadeusTravelerPrice.builder().currency("USD").total(BigDecimal.valueOf(500)).base(BigDecimal.valueOf(500)).build())
                .build();

        AmadeusFlightOffer offer = AmadeusFlightOffer.builder()
                .id("1")
                .source("GDS")
                .itineraries(List.of(itinerary))
                .price(price)
                .travelerPricings(List.of(traveler))
                .build();

        return AmadeusFlightResponse.builder().data(List.of(offer)).build();
    }

    @Test
    void getProviderName_shouldReturnAmadeus() {
        assertThat(adapter.getProviderName()).isEqualTo("amadeus");
    }

    @Test
    void search_shouldMapSegmentsCorrectly() {
        when(amadeusClient.searchFlights(any())).thenReturn(singleOfferResponse());

        List<FlightOption> results = adapter.search(defaultCriteria());

        assertThat(results).hasSize(1);
        FlightSegment seg = results.get(0).getSegments().get(0);
        assertThat(seg.getCarrier()).isEqualTo("BA");
        assertThat(seg.getFlightNumber()).isEqualTo("BA117");
        assertThat(seg.getDepartureAirport()).isEqualTo("JFK");
        assertThat(seg.getArrivalAirport()).isEqualTo("LAX");
        assertThat(seg.getDuration()).hasMinutes(330);
        assertThat(seg.getAircraftType()).isEqualTo("Boeing 777-300ER");
    }

    @Test
    void search_shouldMapPricingCorrectly() {
        when(amadeusClient.searchFlights(any())).thenReturn(singleOfferResponse());

        List<FlightOption> results = adapter.search(defaultCriteria());

        PricingInfo pricing = results.get(0).getPricing();
        assertThat(pricing.getTotalPrice()).isEqualByComparingTo(BigDecimal.valueOf(580));
        assertThat(pricing.getCurrency()).isEqualTo("USD");
        assertThat(pricing.getTaxes()).isEqualByComparingTo(BigDecimal.valueOf(60));
        assertThat(pricing.getFees()).isEqualByComparingTo(BigDecimal.valueOf(20));
    }

    @Test
    void search_shouldMapPassengerBreakdownCorrectly() {
        when(amadeusClient.searchFlights(any())).thenReturn(singleOfferResponse());

        List<FlightOption> results = adapter.search(defaultCriteria());

        List<PassengerPricing> breakdown = results.get(0).getPricing().getPassengerBreakdown();
        assertThat(breakdown).hasSize(1);
        assertThat(breakdown.get(0).getType()).isEqualTo("ADULT");
        assertThat(breakdown.get(0).getCount()).isEqualTo(1);
    }

    @Test
    void search_shouldSetProviderName() {
        when(amadeusClient.searchFlights(any())).thenReturn(singleOfferResponse());

        List<FlightOption> results = adapter.search(defaultCriteria());

        assertThat(results.get(0).getProviders()).containsExactly("amadeus");
    }

    @Test
    void search_shouldMapMultipleOffers() {
        AmadeusFlightResponse response = singleOfferResponse();
        AmadeusFlightOffer secondOffer = AmadeusFlightOffer.builder()
                .id("2")
                .source("GDS")
                .itineraries(response.getData().get(0).getItineraries())
                .price(response.getData().get(0).getPrice())
                .travelerPricings(response.getData().get(0).getTravelerPricings())
                .build();

        AmadeusFlightResponse multiResponse = AmadeusFlightResponse.builder()
                .data(List.of(response.getData().get(0), secondOffer))
                .build();

        when(amadeusClient.searchFlights(any())).thenReturn(multiResponse);

        List<FlightOption> results = adapter.search(defaultCriteria());

        assertThat(results).hasSize(2);
    }

    @Test
    void search_shouldPropagateClientException() {
        when(amadeusClient.searchFlights(any())).thenThrow(new RuntimeException("Service unavailable"));

        assertThatThrownBy(() -> adapter.search(defaultCriteria()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Service unavailable");
    }

    @Test
    void search_shouldMapInfantTravelerType() {
        AmadeusFlightResponse response = singleOfferResponse();
        AmadeusTravelerPricing infant = AmadeusTravelerPricing.builder()
                .travelerId("2")
                .travelerType("SEATED_INFANT")
                .price(AmadeusTravelerPrice.builder().currency("USD").total(BigDecimal.valueOf(50)).base(BigDecimal.valueOf(50)).build())
                .build();

        AmadeusFlightOffer offer = AmadeusFlightOffer.builder()
                .id("1")
                .source("GDS")
                .itineraries(response.getData().get(0).getItineraries())
                .price(response.getData().get(0).getPrice())
                .travelerPricings(List.of(response.getData().get(0).getTravelerPricings().get(0), infant))
                .build();

        when(amadeusClient.searchFlights(any())).thenReturn(AmadeusFlightResponse.builder().data(List.of(offer)).build());

        List<FlightOption> results = adapter.search(defaultCriteria());

        List<PassengerPricing> breakdown = results.get(0).getPricing().getPassengerBreakdown();
        assertThat(breakdown).hasSize(2);
        assertThat(breakdown).anyMatch(p -> p.getType().equals("INFANT"));
    }
}