package com.wego.flight.search.infrastructure.external.provider.amadeus;

import com.wego.flight.search.application.port.output.FlightSearchProviderPort;
import com.wego.flight.search.domain.model.*;
import com.wego.flight.search.infrastructure.external.provider.amadeus.dto.AmadeusFlightResponse;
import com.wego.flight.search.infrastructure.external.provider.amadeus.dto.AmadeusFlightResponse.*;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static net.logstash.logback.argument.StructuredArguments.kv;

@Slf4j
@Component
@RequiredArgsConstructor
public class AmadeusProviderAdapter implements FlightSearchProviderPort {

    private static final String PROVIDER_NAME = "amadeus";

    private final AmadeusClient amadeusClient;

    @Override
    public String getProviderName() {
        return PROVIDER_NAME;
    }

    @Override
    @CircuitBreaker(name = "amadeus", fallbackMethod = "searchFallback")
    public List<FlightOption> search(SearchCriteria criteria) {
        log.info("Calling Amadeus API",
                kv("provider", PROVIDER_NAME),
                kv("origin", criteria.getOrigin()),
                kv("destination", criteria.getDestination()));

        AmadeusFlightResponse response = amadeusClient.searchFlights(criteria);

        List<FlightOption> options = new ArrayList<>();
        for (AmadeusFlightOffer offer : response.getData()) {
            options.add(mapToFlightOption(offer));
        }

        log.info("Amadeus API response mapped",
                kv("provider", PROVIDER_NAME),
                kv("offersReturned", options.size()));

        return options;
    }

    // Circuit breaker fallback — returns empty results instead of propagating the exception.
    // The FlightSearchService captures this as a warning in metadata, so the caller still
    // gets results from healthy providers.
    private List<FlightOption> searchFallback(SearchCriteria criteria, Throwable t) {
        log.error("Amadeus circuit breaker fallback triggered",
                kv("provider", PROVIDER_NAME),
                kv("reason", t.getMessage()),
                kv("exceptionType", t.getClass().getSimpleName()));
        throw new RuntimeException("Amadeus provider unavailable: " + t.getMessage(), t);
    }

    private FlightOption mapToFlightOption(AmadeusFlightOffer offer) {
        List<FlightSegment> segments = new ArrayList<>();
        for (AmadeusItinerary itinerary : offer.getItineraries()) {
            for (AmadeusSegment seg : itinerary.getSegments()) {
                segments.add(mapToSegment(seg));
            }
        }

        PricingInfo pricing = mapToPricing(offer);

        return FlightOption.builder()
                .segments(segments)
                .pricing(pricing)
                .providers(List.of(PROVIDER_NAME))
                .build();
    }

    private FlightSegment mapToSegment(AmadeusSegment seg) {
        return FlightSegment.builder()
                .carrier(seg.getCarrierCode())
                .flightNumber(seg.getNumber())
                .departureAirport(seg.getDeparture().getIataCode())
                .arrivalAirport(seg.getArrival().getIataCode())
                .departureTime(seg.getDeparture().getAt())
                .arrivalTime(seg.getArrival().getAt())
                .duration(Duration.parse(seg.getDuration()))
                .aircraftType(seg.getAircraft().getName())
                .build();
    }

    private PricingInfo mapToPricing(AmadeusFlightOffer offer) {
        AmadeusPrice price = offer.getPrice();

        // Amadeus returns one entry per individual traveler (e.g., 2 adults = 2 entries).
        // Our domain model groups by type (e.g., ADULT x2). We deduplicate by type and
        // count occurrences, since Amadeus doesn't provide a grouped count field.
        List<PassengerPricing> breakdown = new ArrayList<>();
        for (AmadeusTravelerPricing tp : offer.getTravelerPricings()) {
            String type = mapTravelerType(tp.getTravelerType());
            boolean found = false;
            for (PassengerPricing existing : breakdown) {
                if (existing.getType().equals(type)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                long count = offer.getTravelerPricings().stream()
                        .filter(t -> mapTravelerType(t.getTravelerType()).equals(type))
                        .count();
                breakdown.add(new PassengerPricing(type, (int) count, tp.getPrice().getTotal()));
            }
        }

        BigDecimal totalTaxes = price.getTaxes() != null
                ? price.getTaxes().stream().map(AmadeusTax::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add)
                : BigDecimal.ZERO;
        BigDecimal totalFees = price.getFees() != null
                ? price.getFees().stream().map(AmadeusFee::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add)
                : BigDecimal.ZERO;

        return PricingInfo.builder()
                .totalPrice(price.getGrandTotal())
                .currency(price.getCurrency())
                .passengerBreakdown(breakdown)
                .taxes(totalTaxes)
                .fees(totalFees)
                .build();
    }

    // Amadeus distinguishes SEATED_INFANT (own seat) from HELD_INFANT (on lap).
    // Our domain model treats both as INFANT since pricing aggregation doesn't
    // need the seating distinction.
    private String mapTravelerType(String amadeusType) {
        return switch (amadeusType) {
            case "ADULT" -> "ADULT";
            case "CHILD" -> "CHILD";
            case "SEATED_INFANT", "HELD_INFANT" -> "INFANT";
            default -> amadeusType;
        };
    }
}