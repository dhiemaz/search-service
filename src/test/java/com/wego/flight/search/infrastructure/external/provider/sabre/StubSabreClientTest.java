package com.wego.flight.search.infrastructure.external.provider.sabre;

import com.wego.flight.search.domain.model.CabinClass;
import com.wego.flight.search.domain.model.SearchCriteria;
import com.wego.flight.search.domain.model.TripType;
import com.wego.flight.search.infrastructure.external.provider.sabre.dto.SabreFlightResponse;
import com.wego.flight.search.infrastructure.external.provider.sabre.dto.SabreFlightResponse.SabreItinerary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class StubSabreClientTest {

    private StubSabreClient client;

    @BeforeEach
    void setUp() {
        client = new StubSabreClient(new Random(84), 0.0, 0, 0);
    }

    private SearchCriteria oneWayCriteria() {
        return SearchCriteria.builder()
                .origin("LAX")
                .destination("SIN")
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
                .origin("LAX")
                .destination("SIN")
                .departureDate(LocalDate.of(2026, 7, 1))
                .returnDate(LocalDate.of(2026, 7, 15))
                .tripType(TripType.ROUND_TRIP)
                .adults(2)
                .children(1)
                .infants(1)
                .cabinClass(CabinClass.ECONOMY)
                .build();
    }

    @Test
    void searchFlights_oneWay_shouldReturnThreeItineraries() {
        SabreFlightResponse response = client.searchFlights(oneWayCriteria());

        assertThat(response.getGroupedItineraryResponse()).hasSize(3);
    }

    @Test
    void searchFlights_roundTrip_shouldIncludeReturnItinerary() {
        SabreFlightResponse response = client.searchFlights(roundTripCriteria());

        assertThat(response.getGroupedItineraryResponse()).hasSize(4);
    }

    @Test
    void searchFlights_shouldPopulateScheduleFields() {
        SabreFlightResponse response = client.searchFlights(oneWayCriteria());

        for (SabreItinerary itin : response.getGroupedItineraryResponse()) {
            assertThat(itin.getLegs()).isNotEmpty();
            itin.getLegs().forEach(leg ->
                    leg.getSchedules().forEach(sched -> {
                        assertThat(sched.getCarrier()).isNotBlank();
                        assertThat(sched.getFlightNumber()).isNotBlank();
                        assertThat(sched.getDeparture().getAirport()).isNotBlank();
                        assertThat(sched.getArrival().getAirport()).isNotBlank();
                        assertThat(sched.getDeparture().getDateTime()).isNotNull();
                        assertThat(sched.getArrival().getDateTime()).isNotNull();
                        assertThat(sched.getElapsedTime()).isNotBlank();
                        assertThat(sched.getEquipment().getName()).isNotBlank();
                    })
            );
        }
    }

    @Test
    void searchFlights_shouldPopulatePricing() {
        SabreFlightResponse response = client.searchFlights(oneWayCriteria());

        for (SabreItinerary itin : response.getGroupedItineraryResponse()) {
            var fare = itin.getPricingInformation().getFare();
            assertThat(fare.getTotalFare()).isPositive();
            assertThat(fare.getCurrencyCode()).isEqualTo("USD");
            assertThat(fare.getTotalTax()).isPositive();
            assertThat(fare.getTotalFees()).isPositive();
            assertThat(fare.getPassengerFares()).isNotEmpty();
        }
    }

    @Test
    void searchFlights_shouldIncludePassengerFaresForAllTypes() {
        SabreFlightResponse response = client.searchFlights(roundTripCriteria());

        for (SabreItinerary itin : response.getGroupedItineraryResponse()) {
            var fares = itin.getPricingInformation().getFare().getPassengerFares();
            // 2 adults + 1 child + 1 infant = 3 fare types (ADT, CNN, INF)
            assertThat(fares).hasSize(3);
            assertThat(fares).anyMatch(f -> f.getPassengerType().equals("ADT"));
            assertThat(fares).anyMatch(f -> f.getPassengerType().equals("CNN"));
            assertThat(fares).anyMatch(f -> f.getPassengerType().equals("INF"));
        }
    }

    @Test
    void searchFlights_directFlight_shouldHaveOneSchedule() {
        SabreFlightResponse response = client.searchFlights(oneWayCriteria());

        SabreItinerary direct = response.getGroupedItineraryResponse().get(0);
        assertThat(direct.getLegs().get(0).getSchedules()).hasSize(1);
    }

    @Test
    void searchFlights_oneStopFlight_shouldHaveTwoSchedules() {
        SabreFlightResponse response = client.searchFlights(oneWayCriteria());

        SabreItinerary oneStop = response.getGroupedItineraryResponse().get(2);
        assertThat(oneStop.getLegs().get(0).getSchedules()).hasSize(2);
    }

    @Test
    void searchFlights_returnFlight_shouldReverseAirports() {
        SabreFlightResponse response = client.searchFlights(roundTripCriteria());

        SabreItinerary returnItin = response.getGroupedItineraryResponse().get(3);
        var schedule = returnItin.getLegs().get(0).getSchedules().get(0);
        assertThat(schedule.getDeparture().getAirport()).isEqualTo("SIN");
        assertThat(schedule.getArrival().getAirport()).isEqualTo("LAX");
    }
}