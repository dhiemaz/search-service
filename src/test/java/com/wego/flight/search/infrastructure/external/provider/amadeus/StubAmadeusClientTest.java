package com.wego.flight.search.infrastructure.external.provider.amadeus;

import com.wego.flight.search.domain.model.CabinClass;
import com.wego.flight.search.domain.model.SearchCriteria;
import com.wego.flight.search.domain.model.TripType;
import com.wego.flight.search.infrastructure.external.provider.amadeus.dto.AmadeusFlightResponse;
import com.wego.flight.search.infrastructure.external.provider.amadeus.dto.AmadeusFlightResponse.AmadeusFlightOffer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class StubAmadeusClientTest {

    private StubAmadeusClient client;

    @BeforeEach
    void setUp() {
        client = new StubAmadeusClient(new Random(42), 0.0, 0, 0);
    }

    private SearchCriteria oneWayCriteria() {
        return SearchCriteria.builder()
                .origin("JFK")
                .destination("LHR")
                .departureDate(LocalDate.of(2026, 7, 1))
                .tripType(TripType.ONE_WAY)
                .adults(1)
                .children(0)
                .infants(0)
                .cabinClass(CabinClass.ECONOMY)
                .build();
    }

    private SearchCriteria roundTripCriteria() {
        return SearchCriteria.builder()
                .origin("JFK")
                .destination("LHR")
                .departureDate(LocalDate.of(2026, 7, 1))
                .returnDate(LocalDate.of(2026, 7, 10))
                .tripType(TripType.ROUND_TRIP)
                .adults(2)
                .children(1)
                .infants(0)
                .cabinClass(CabinClass.ECONOMY)
                .build();
    }

    @Test
    void searchFlights_oneWay_shouldReturnFourOffers() {
        AmadeusFlightResponse response = client.searchFlights(oneWayCriteria());

        assertThat(response.getData()).hasSize(4);
    }

    @Test
    void searchFlights_roundTrip_shouldIncludeReturnOffer() {
        AmadeusFlightResponse response = client.searchFlights(roundTripCriteria());

        assertThat(response.getData()).hasSize(5);
    }

    @Test
    void searchFlights_shouldPopulateSegmentFields() {
        AmadeusFlightResponse response = client.searchFlights(oneWayCriteria());

        for (AmadeusFlightOffer offer : response.getData()) {
            assertThat(offer.getItineraries()).isNotEmpty();
            offer.getItineraries().forEach(itin ->
                    itin.getSegments().forEach(seg -> {
                        assertThat(seg.getCarrierCode()).isNotBlank();
                        assertThat(seg.getNumber()).isNotBlank();
                        assertThat(seg.getDeparture().getIataCode()).isNotBlank();
                        assertThat(seg.getArrival().getIataCode()).isNotBlank();
                        assertThat(seg.getDeparture().getAt()).isNotNull();
                        assertThat(seg.getArrival().getAt()).isNotNull();
                        assertThat(seg.getDuration()).isNotBlank();
                        assertThat(seg.getAircraft().getName()).isNotBlank();
                    })
            );
        }
    }

    @Test
    void searchFlights_shouldPopulatePricing() {
        AmadeusFlightResponse response = client.searchFlights(oneWayCriteria());

        for (AmadeusFlightOffer offer : response.getData()) {
            assertThat(offer.getPrice().getGrandTotal()).isPositive();
            assertThat(offer.getPrice().getCurrency()).isEqualTo("USD");
            assertThat(offer.getPrice().getTaxes()).isNotEmpty();
            assertThat(offer.getPrice().getFees()).isNotEmpty();
            assertThat(offer.getTravelerPricings()).isNotEmpty();
        }
    }

    @Test
    void searchFlights_shouldIncludeTravelerPricingsForAllPassengers() {
        AmadeusFlightResponse response = client.searchFlights(roundTripCriteria());

        for (AmadeusFlightOffer offer : response.getData()) {
            // 2 adults + 1 child = 3 traveler pricings
            assertThat(offer.getTravelerPricings()).hasSize(3);
        }
    }

    @Test
    void searchFlights_directFlight_shouldHaveOneSegment() {
        AmadeusFlightResponse response = client.searchFlights(oneWayCriteria());

        // First two offers are direct
        AmadeusFlightOffer direct = response.getData().get(0);
        assertThat(direct.getItineraries().get(0).getSegments()).hasSize(1);
    }

    @Test
    void searchFlights_oneStopFlight_shouldHaveTwoSegments() {
        AmadeusFlightResponse response = client.searchFlights(oneWayCriteria());

        // Third offer is one-stop
        AmadeusFlightOffer oneStop = response.getData().get(2);
        assertThat(oneStop.getItineraries().get(0).getSegments()).hasSize(2);
    }

    @Test
    void searchFlights_businessClass_shouldHaveHigherPricing() {
        SearchCriteria economy = oneWayCriteria();
        SearchCriteria business = SearchCriteria.builder()
                .origin("JFK").destination("LHR")
                .departureDate(LocalDate.of(2026, 7, 1))
                .tripType(TripType.ONE_WAY)
                .adults(1).children(0).infants(0)
                .cabinClass(CabinClass.BUSINESS)
                .build();

        // Use separate client instances to get same random seed
        StubAmadeusClient econClient = new StubAmadeusClient(new Random(42), 0.0, 0, 0);
        StubAmadeusClient bizClient = new StubAmadeusClient(new Random(42), 0.0, 0, 0);

        AmadeusFlightResponse econResponse = econClient.searchFlights(economy);
        AmadeusFlightResponse bizResponse = bizClient.searchFlights(business);

        assertThat(bizResponse.getData().get(0).getPrice().getGrandTotal())
                .isGreaterThan(econResponse.getData().get(0).getPrice().getGrandTotal());
    }
}