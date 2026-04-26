package com.wego.flight.search.infrastructure.external.provider.sabre;

import com.wego.flight.search.domain.model.CabinClass;
import com.wego.flight.search.domain.model.SearchCriteria;
import com.wego.flight.search.domain.model.TripType;
import com.wego.flight.search.infrastructure.external.provider.sabre.dto.SabreFlightResponse;
import com.wego.flight.search.infrastructure.external.provider.sabre.dto.SabreFlightResponse.*;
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
public class StubSabreClient implements SabreClient {

    private final Random random;
    private final AtomicInteger requestCounter = new AtomicInteger(0);
    private final double failureRate;
    private final int minLatencyMs;
    private final int maxLatencyMs;

    // Different seed (84) from Amadeus stub (42) so both providers generate
    // distinct flight data when running simultaneously.
    public StubSabreClient() {
        this(new Random(84), 0.05, 150, 600);
    }

    public StubSabreClient(Random random, double failureRate, int minLatencyMs, int maxLatencyMs) {
        this.random = random;
        this.failureRate = failureRate;
        this.minLatencyMs = minLatencyMs;
        this.maxLatencyMs = maxLatencyMs;
    }

    private static final String[][] EQUIPMENT = {
            {"781", "Boeing 787-10"},
            {"339", "Airbus A330-900"},
            {"77W", "Boeing 777-300ER"},
            {"359", "Airbus A350-900"},
            {"738", "Boeing 737-800"},
            {"32N", "Airbus A320neo"}
    };

    private static final String[][] CARRIERS = {
            {"UA", "United Airlines"},
            {"DL", "Delta Air Lines"},
            {"SQ", "Singapore Airlines"},
            {"EK", "Emirates"}
    };

    private static final String[] HUBS = {"SIN", "DXB", "ATL", "IAH", "DTW"};

    @Override
    public SabreFlightResponse searchFlights(SearchCriteria criteria) {
        simulateLatency();
        simulateFailure();

        log.info("[sabre-stub] Searching flights {} -> {} on {}",
                criteria.getOrigin(), criteria.getDestination(), criteria.getDepartureDate());

        int requestId = requestCounter.incrementAndGet();
        double cabinMultiplier = cabinMultiplier(criteria.getCabinClass());

        List<SabreItinerary> itineraries = new ArrayList<>();

        // Direct flights from two carriers
        for (int i = 0; i < 2; i++) {
            String[][] carrier = {CARRIERS[i % CARRIERS.length]};
            String[][] equip = {EQUIPMENT[i % EQUIPMENT.length]};
            itineraries.add(buildDirectItinerary(requestId + "-" + (i + 1), criteria,
                    carrier[0], equip[0], cabinMultiplier));
        }

        // One-stop flight
        String hub = HUBS[random.nextInt(HUBS.length)];
        itineraries.add(buildOneStopItinerary(requestId + "-3", criteria,
                CARRIERS[2], EQUIPMENT[3], hub, cabinMultiplier));

        // Return flight for round trips
        if (criteria.getTripType() == TripType.ROUND_TRIP && criteria.getReturnDate() != null) {
            itineraries.add(buildReturnItinerary(requestId + "-R1", criteria,
                    CARRIERS[0], EQUIPMENT[2], cabinMultiplier));
        }

        return SabreFlightResponse.builder()
                .groupedItineraryResponse(itineraries)
                .build();
    }

    private SabreItinerary buildDirectItinerary(String id, SearchCriteria criteria,
                                                 String[] carrier, String[] equipment,
                                                 double cabinMultiplier) {
        int durationMin = 280 + random.nextInt(320);
        LocalDateTime dep = criteria.getDepartureDate().atTime(7 + random.nextInt(13), 30 * random.nextInt(2));
        LocalDateTime arr = dep.plusMinutes(durationMin);

        SabreSchedule schedule = SabreSchedule.builder()
                .carrier(carrier[0])
                .flightNumber(carrier[0] + (100 + random.nextInt(900)))
                .departure(SabreEndpoint.builder().airport(criteria.getOrigin()).dateTime(dep).build())
                .arrival(SabreEndpoint.builder().airport(criteria.getDestination()).dateTime(arr).build())
                .elapsedTime(Duration.ofMinutes(durationMin).toString())
                .equipment(SabreEquipment.builder().code(equipment[0]).name(equipment[1]).build())
                .build();

        SabreLeg leg = SabreLeg.builder()
                .elapsedTime(Duration.ofMinutes(durationMin).toString())
                .schedules(List.of(schedule))
                .build();

        return SabreItinerary.builder()
                .id(id)
                .legs(List.of(leg))
                .pricingInformation(buildPricing(criteria, 420, 700, cabinMultiplier))
                .build();
    }

    private SabreItinerary buildOneStopItinerary(String id, SearchCriteria criteria,
                                                  String[] carrier, String[] equipment,
                                                  String hub, double cabinMultiplier) {
        int leg1Min = 150 + random.nextInt(200);
        int leg2Min = 150 + random.nextInt(200);
        int layover = 90 + random.nextInt(90);
        LocalDateTime dep1 = criteria.getDepartureDate().atTime(8 + random.nextInt(10), 0);
        LocalDateTime arr1 = dep1.plusMinutes(leg1Min);
        LocalDateTime dep2 = arr1.plusMinutes(layover);
        LocalDateTime arr2 = dep2.plusMinutes(leg2Min);

        SabreSchedule sched1 = SabreSchedule.builder()
                .carrier(carrier[0])
                .flightNumber(carrier[0] + (100 + random.nextInt(900)))
                .departure(SabreEndpoint.builder().airport(criteria.getOrigin()).dateTime(dep1).build())
                .arrival(SabreEndpoint.builder().airport(hub).dateTime(arr1).build())
                .elapsedTime(Duration.ofMinutes(leg1Min).toString())
                .equipment(SabreEquipment.builder().code(equipment[0]).name(equipment[1]).build())
                .build();

        SabreSchedule sched2 = SabreSchedule.builder()
                .carrier(carrier[0])
                .flightNumber(carrier[0] + (100 + random.nextInt(900)))
                .departure(SabreEndpoint.builder().airport(hub).dateTime(dep2).build())
                .arrival(SabreEndpoint.builder().airport(criteria.getDestination()).dateTime(arr2).build())
                .elapsedTime(Duration.ofMinutes(leg2Min).toString())
                .equipment(SabreEquipment.builder().code(equipment[0]).name(equipment[1]).build())
                .build();

        int totalDuration = leg1Min + layover + leg2Min;
        SabreLeg leg = SabreLeg.builder()
                .elapsedTime(Duration.ofMinutes(totalDuration).toString())
                .schedules(List.of(sched1, sched2))
                .build();

        return SabreItinerary.builder()
                .id(id)
                .legs(List.of(leg))
                .pricingInformation(buildPricing(criteria, 350, 550, cabinMultiplier))
                .build();
    }

    private SabreItinerary buildReturnItinerary(String id, SearchCriteria criteria,
                                                 String[] carrier, String[] equipment,
                                                 double cabinMultiplier) {
        int durationMin = 280 + random.nextInt(320);
        LocalDateTime dep = criteria.getReturnDate().atTime(8 + random.nextInt(12), 0);
        LocalDateTime arr = dep.plusMinutes(durationMin);

        SabreSchedule schedule = SabreSchedule.builder()
                .carrier(carrier[0])
                .flightNumber(carrier[0] + (100 + random.nextInt(900)))
                .departure(SabreEndpoint.builder().airport(criteria.getDestination()).dateTime(dep).build())
                .arrival(SabreEndpoint.builder().airport(criteria.getOrigin()).dateTime(arr).build())
                .elapsedTime(Duration.ofMinutes(durationMin).toString())
                .equipment(SabreEquipment.builder().code(equipment[0]).name(equipment[1]).build())
                .build();

        SabreLeg leg = SabreLeg.builder()
                .elapsedTime(Duration.ofMinutes(durationMin).toString())
                .schedules(List.of(schedule))
                .build();

        return SabreItinerary.builder()
                .id(id)
                .legs(List.of(leg))
                .pricingInformation(buildPricing(criteria, 380, 650, cabinMultiplier))
                .build();
    }

    private SabrePricingInformation buildPricing(SearchCriteria criteria, int minBase, int maxBase,
                                                  double cabinMultiplier) {
        BigDecimal adultFare = BigDecimal.valueOf((minBase + random.nextInt(maxBase - minBase)) * cabinMultiplier)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal childFare = adultFare.multiply(BigDecimal.valueOf(0.75)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal infantFare = adultFare.multiply(BigDecimal.valueOf(0.10)).setScale(2, RoundingMode.HALF_UP);

        List<SabrePassengerFare> passengerFares = new ArrayList<>();
        BigDecimal baseFare = BigDecimal.ZERO;

        if (criteria.getAdults() > 0) {
            passengerFares.add(SabrePassengerFare.builder()
                    .passengerType("ADT").passengerCount(criteria.getAdults()).farePerPassenger(adultFare).build());
            baseFare = baseFare.add(adultFare.multiply(BigDecimal.valueOf(criteria.getAdults())));
        }
        if (criteria.getChildren() > 0) {
            passengerFares.add(SabrePassengerFare.builder()
                    .passengerType("CNN").passengerCount(criteria.getChildren()).farePerPassenger(childFare).build());
            baseFare = baseFare.add(childFare.multiply(BigDecimal.valueOf(criteria.getChildren())));
        }
        if (criteria.getInfants() > 0) {
            passengerFares.add(SabrePassengerFare.builder()
                    .passengerType("INF").passengerCount(criteria.getInfants()).farePerPassenger(infantFare).build());
            baseFare = baseFare.add(infantFare.multiply(BigDecimal.valueOf(criteria.getInfants())));
        }

        BigDecimal tax = baseFare.multiply(BigDecimal.valueOf(0.12)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal fees = BigDecimal.valueOf(12 + random.nextInt(25)).setScale(2, RoundingMode.HALF_UP);

        return SabrePricingInformation.builder()
                .fare(SabreFare.builder()
                        .currencyCode("USD")
                        .baseFare(baseFare)
                        .totalTax(tax)
                        .totalFees(fees)
                        .totalFare(baseFare.add(tax).add(fees))
                        .passengerFares(passengerFares)
                        .build())
                .build();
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
            throw new RuntimeException("[sabre-stub] Simulated gateway timeout (504)");
        }
    }
}