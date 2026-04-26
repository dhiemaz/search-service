package com.wego.flight.search.infrastructure.external.provider.amadeus;

import com.wego.flight.search.domain.model.CabinClass;
import com.wego.flight.search.domain.model.SearchCriteria;
import com.wego.flight.search.domain.model.TripType;
import com.wego.flight.search.infrastructure.external.provider.amadeus.dto.AmadeusFlightResponse;
import com.wego.flight.search.infrastructure.external.provider.amadeus.dto.AmadeusFlightResponse.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Component
@Profile("stub")
public class StubAmadeusClient implements AmadeusClient {

    private final Random random;
    private final AtomicInteger requestCounter = new AtomicInteger(0);
    private final double failureRate;
    private final int minLatencyMs;
    private final int maxLatencyMs;

    // Default constructor uses a fixed seed for reproducible results in development.
    // The 4-arg constructor allows tests to disable latency/failures and control randomness.
    public StubAmadeusClient() {
        this(new Random(42), 0.05, 100, 500);
    }

    public StubAmadeusClient(Random random, double failureRate, int minLatencyMs, int maxLatencyMs) {
        this.random = random;
        this.failureRate = failureRate;
        this.minLatencyMs = minLatencyMs;
        this.maxLatencyMs = maxLatencyMs;
    }

    private static final List<String[]> AIRCRAFT = List.of(
            new String[]{"77W", "Boeing 777-300ER"},
            new String[]{"789", "Boeing 787-9"},
            new String[]{"388", "Airbus A380"},
            new String[]{"359", "Airbus A350-900"},
            new String[]{"738", "Boeing 737-800"},
            new String[]{"32N", "Airbus A320neo"}
    );

    private static final String[][] CARRIERS = {
            {"BA", "British Airways"},
            {"AF", "Air France"},
            {"LH", "Lufthansa"},
            {"AA", "American Airlines"}
    };

    private static final String[] HUBS = {"LHR", "CDG", "FRA", "ORD", "DFW"};

    @Override
    public AmadeusFlightResponse searchFlights(SearchCriteria criteria) {
        simulateLatency();
        simulateFailure();

        log.info("[amadeus-stub] Searching flights {} -> {} on {}",
                criteria.getOrigin(), criteria.getDestination(), criteria.getDepartureDate());

        int requestId = requestCounter.incrementAndGet();
        double cabinMultiplier = cabinMultiplier(criteria.getCabinClass());

        List<AmadeusFlightOffer> offers = new ArrayList<>();

        // Direct flights from two carriers
        for (int i = 0; i < 2; i++) {
            String[] carrier = CARRIERS[i % CARRIERS.length];
            offers.add(buildDirectOffer(requestId + "-" + (i + 1), criteria, carrier, cabinMultiplier));
        }

        // One-stop flights via two different hubs
        for (int i = 0; i < 2; i++) {
            String hub = HUBS[i % HUBS.length];
            String[] carrier = CARRIERS[(i + 2) % CARRIERS.length];
            offers.add(buildOneStopOffer(requestId + "-" + (i + 3), criteria, carrier, hub, cabinMultiplier));
        }

        // Return flights for round trips
        if (criteria.getTripType() == TripType.ROUND_TRIP && criteria.getReturnDate() != null) {
            String[] carrier = CARRIERS[0];
            offers.add(buildReturnOffer(requestId + "-R1", criteria, carrier, cabinMultiplier));
        }

        return AmadeusFlightResponse.builder()
                .data(offers)
                .build();
    }

    private AmadeusFlightOffer buildDirectOffer(String id, SearchCriteria criteria,
                                                 String[] carrier, double cabinMultiplier) {
        int durationMin = 300 + random.nextInt(300);
        LocalDateTime dep = criteria.getDepartureDate().atTime(6 + random.nextInt(14), random.nextInt(4) * 15);
        LocalDateTime arr = dep.plusMinutes(durationMin);
        String[] aircraft = pickAircraft(true);

        AmadeusSegment segment = AmadeusSegment.builder()
                .carrierCode(carrier[0])
                .number(carrier[0] + (100 + random.nextInt(900)))
                .departure(AmadeusLocation.builder().iataCode(criteria.getOrigin()).at(dep).build())
                .arrival(AmadeusLocation.builder().iataCode(criteria.getDestination()).at(arr).build())
                .duration(Duration.ofMinutes(durationMin).toString())
                .aircraft(AmadeusAircraft.builder().code(aircraft[0]).name(aircraft[1]).build())
                .build();

        AmadeusItinerary itinerary = AmadeusItinerary.builder()
                .duration(Duration.ofMinutes(durationMin).toString())
                .segments(List.of(segment))
                .build();

        return AmadeusFlightOffer.builder()
                .id(id)
                .source("GDS")
                .itineraries(List.of(itinerary))
                .price(buildPrice(criteria, 450, 700, cabinMultiplier))
                .travelerPricings(buildTravelerPricings(criteria, 450, 700, cabinMultiplier))
                .build();
    }

    private AmadeusFlightOffer buildOneStopOffer(String id, SearchCriteria criteria,
                                                  String[] carrier, String hub, double cabinMultiplier) {
        int leg1Min = 120 + random.nextInt(180);
        int leg2Min = 120 + random.nextInt(180);
        int layover = 60 + random.nextInt(120);
        LocalDateTime dep1 = criteria.getDepartureDate().atTime(6 + random.nextInt(12), random.nextInt(4) * 15);
        LocalDateTime arr1 = dep1.plusMinutes(leg1Min);
        LocalDateTime dep2 = arr1.plusMinutes(layover);
        LocalDateTime arr2 = dep2.plusMinutes(leg2Min);
        String[] aircraft = pickAircraft(false);

        AmadeusSegment seg1 = AmadeusSegment.builder()
                .carrierCode(carrier[0])
                .number(carrier[0] + (100 + random.nextInt(900)))
                .departure(AmadeusLocation.builder().iataCode(criteria.getOrigin()).at(dep1).build())
                .arrival(AmadeusLocation.builder().iataCode(hub).at(arr1).build())
                .duration(Duration.ofMinutes(leg1Min).toString())
                .aircraft(AmadeusAircraft.builder().code(aircraft[0]).name(aircraft[1]).build())
                .build();

        AmadeusSegment seg2 = AmadeusSegment.builder()
                .carrierCode(carrier[0])
                .number(carrier[0] + (100 + random.nextInt(900)))
                .departure(AmadeusLocation.builder().iataCode(hub).at(dep2).build())
                .arrival(AmadeusLocation.builder().iataCode(criteria.getDestination()).at(arr2).build())
                .duration(Duration.ofMinutes(leg2Min).toString())
                .aircraft(AmadeusAircraft.builder().code(aircraft[0]).name(aircraft[1]).build())
                .build();

        int totalDuration = leg1Min + layover + leg2Min;
        AmadeusItinerary itinerary = AmadeusItinerary.builder()
                .duration(Duration.ofMinutes(totalDuration).toString())
                .segments(List.of(seg1, seg2))
                .build();

        return AmadeusFlightOffer.builder()
                .id(id)
                .source("GDS")
                .itineraries(List.of(itinerary))
                .price(buildPrice(criteria, 320, 550, cabinMultiplier))
                .travelerPricings(buildTravelerPricings(criteria, 320, 550, cabinMultiplier))
                .build();
    }

    private AmadeusFlightOffer buildReturnOffer(String id, SearchCriteria criteria,
                                                 String[] carrier, double cabinMultiplier) {
        int durationMin = 300 + random.nextInt(300);
        LocalDateTime dep = criteria.getReturnDate().atTime(8 + random.nextInt(12), random.nextInt(4) * 15);
        LocalDateTime arr = dep.plusMinutes(durationMin);
        String[] aircraft = pickAircraft(true);

        AmadeusSegment segment = AmadeusSegment.builder()
                .carrierCode(carrier[0])
                .number(carrier[0] + (100 + random.nextInt(900)))
                .departure(AmadeusLocation.builder().iataCode(criteria.getDestination()).at(dep).build())
                .arrival(AmadeusLocation.builder().iataCode(criteria.getOrigin()).at(arr).build())
                .duration(Duration.ofMinutes(durationMin).toString())
                .aircraft(AmadeusAircraft.builder().code(aircraft[0]).name(aircraft[1]).build())
                .build();

        AmadeusItinerary itinerary = AmadeusItinerary.builder()
                .duration(Duration.ofMinutes(durationMin).toString())
                .segments(List.of(segment))
                .build();

        return AmadeusFlightOffer.builder()
                .id(id)
                .source("GDS")
                .itineraries(List.of(itinerary))
                .price(buildPrice(criteria, 400, 650, cabinMultiplier))
                .travelerPricings(buildTravelerPricings(criteria, 400, 650, cabinMultiplier))
                .build();
    }

    private AmadeusPrice buildPrice(SearchCriteria criteria, int minBase, int maxBase, double cabinMultiplier) {
        BigDecimal base = BigDecimal.valueOf((minBase + random.nextInt(maxBase - minBase)) * cabinMultiplier)
                .setScale(2, RoundingMode.HALF_UP);
        int totalPassengers = criteria.getAdults() + criteria.getChildren() + criteria.getInfants();
        BigDecimal totalBase = base.multiply(BigDecimal.valueOf(totalPassengers));
        BigDecimal tax = totalBase.multiply(BigDecimal.valueOf(0.12)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal fee = BigDecimal.valueOf(15 + random.nextInt(30)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal grandTotal = totalBase.add(tax).add(fee);

        return AmadeusPrice.builder()
                .currency("USD")
                .base(totalBase)
                .total(totalBase.add(tax))
                .grandTotal(grandTotal)
                .taxes(List.of(AmadeusTax.builder().amount(tax).code("YQ").build()))
                .fees(List.of(AmadeusFee.builder().amount(fee).type("TICKETING").build()))
                .build();
    }

    private List<AmadeusTravelerPricing> buildTravelerPricings(SearchCriteria criteria,
                                                                int minBase, int maxBase, double cabinMultiplier) {
        BigDecimal adultBase = BigDecimal.valueOf((minBase + random.nextInt(maxBase - minBase)) * cabinMultiplier)
                .setScale(2, RoundingMode.HALF_UP);
        List<AmadeusTravelerPricing> pricings = new ArrayList<>();
        int travelerId = 1;

        for (int i = 0; i < criteria.getAdults(); i++) {
            pricings.add(AmadeusTravelerPricing.builder()
                    .travelerId(String.valueOf(travelerId++))
                    .travelerType("ADULT")
                    .price(AmadeusTravelerPrice.builder().currency("USD").total(adultBase).base(adultBase).build())
                    .build());
        }
        BigDecimal childBase = adultBase.multiply(BigDecimal.valueOf(0.75)).setScale(2, RoundingMode.HALF_UP);
        for (int i = 0; i < criteria.getChildren(); i++) {
            pricings.add(AmadeusTravelerPricing.builder()
                    .travelerId(String.valueOf(travelerId++))
                    .travelerType("CHILD")
                    .price(AmadeusTravelerPrice.builder().currency("USD").total(childBase).base(childBase).build())
                    .build());
        }
        BigDecimal infantBase = adultBase.multiply(BigDecimal.valueOf(0.10)).setScale(2, RoundingMode.HALF_UP);
        for (int i = 0; i < criteria.getInfants(); i++) {
            pricings.add(AmadeusTravelerPricing.builder()
                    .travelerId(String.valueOf(travelerId++))
                    .travelerType("SEATED_INFANT")
                    .price(AmadeusTravelerPrice.builder().currency("USD").total(infantBase).base(infantBase).build())
                    .build());
        }
        return pricings;
    }

    private String[] pickAircraft(boolean longHaul) {
        if (longHaul) {
            return AIRCRAFT.get(random.nextInt(4));
        }
        return AIRCRAFT.get(4 + random.nextInt(2));
    }

    private double cabinMultiplier(CabinClass cabinClass) {
        return switch (cabinClass) {
            case ECONOMY -> 1.0;
            case PREMIUM_ECONOMY -> 1.6;
            case BUSINESS -> 3.2;
            case FIRST -> 5.5;
        };
    }

    private void simulateLatency() {
        if (minLatencyMs <= 0 && maxLatencyMs <= 0) return;
        try {
            Thread.sleep(minLatencyMs + random.nextInt(Math.max(1, maxLatencyMs - minLatencyMs)));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void simulateFailure() {
        if (random.nextDouble() < failureRate) {
            throw new RuntimeException("[amadeus-stub] Simulated service unavailable (503)");
        }
    }
}
