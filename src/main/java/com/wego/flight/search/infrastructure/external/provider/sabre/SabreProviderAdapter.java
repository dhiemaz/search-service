package com.wego.flight.search.infrastructure.external.provider.sabre;

import com.wego.flight.search.application.port.output.FlightSearchProviderPort;
import com.wego.flight.search.domain.model.FlightOption;
import com.wego.flight.search.domain.model.FlightSegment;
import com.wego.flight.search.domain.model.PassengerPricing;
import com.wego.flight.search.domain.model.PricingInfo;
import com.wego.flight.search.domain.model.SearchCriteria;
import com.wego.flight.search.infrastructure.external.provider.sabre.dto.SabreFlightResponse;
import com.wego.flight.search.infrastructure.external.provider.sabre.dto.SabreFlightResponse.*;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static net.logstash.logback.argument.StructuredArguments.kv;

@Slf4j
@Component
@RequiredArgsConstructor
public class SabreProviderAdapter implements FlightSearchProviderPort {

    private static final String PROVIDER_NAME = "sabre";

    private final SabreClient sabreClient;

    @Override
    public String getProviderName() {
        return PROVIDER_NAME;
    }

    @Override
    @CircuitBreaker(name = "sabre", fallbackMethod = "searchFallback")
    public List<FlightOption> search(SearchCriteria criteria) {
        log.info("Calling Sabre API",
                kv("provider", PROVIDER_NAME),
                kv("origin", criteria.getOrigin()),
                kv("destination", criteria.getDestination()));

        SabreFlightResponse response = sabreClient.searchFlights(criteria);

        List<FlightOption> options = new ArrayList<>();
        for (SabreItinerary itinerary : response.getGroupedItineraryResponse()) {
            options.add(mapToFlightOption(itinerary));
        }

        log.info("Sabre API response mapped",
                kv("provider", PROVIDER_NAME),
                kv("offersReturned", options.size()));

        return options;
    }

    private List<FlightOption> searchFallback(SearchCriteria criteria, Throwable t) {
        log.error("Sabre circuit breaker fallback triggered",
                kv("provider", PROVIDER_NAME),
                kv("reason", t.getMessage()),
                kv("exceptionType", t.getClass().getSimpleName()));
        throw new RuntimeException("Sabre provider unavailable: " + t.getMessage(), t);
    }

    private FlightOption mapToFlightOption(SabreItinerary itinerary) {
        List<FlightSegment> segments = new ArrayList<>();
        for (SabreLeg leg : itinerary.getLegs()) {
            for (SabreSchedule schedule : leg.getSchedules()) {
                segments.add(mapToSegment(schedule));
            }
        }

        PricingInfo pricing = mapToPricing(itinerary.getPricingInformation());

        return FlightOption.builder()
                .segments(segments)
                .pricing(pricing)
                .providers(List.of(PROVIDER_NAME))
                .build();
    }

    private FlightSegment mapToSegment(SabreSchedule schedule) {
        return FlightSegment.builder()
                .carrier(schedule.getCarrier())
                .flightNumber(schedule.getFlightNumber())
                .departureAirport(schedule.getDeparture().getAirport())
                .arrivalAirport(schedule.getArrival().getAirport())
                .departureTime(schedule.getDeparture().getDateTime())
                .arrivalTime(schedule.getArrival().getDateTime())
                .duration(Duration.parse(schedule.getElapsedTime()))
                .aircraftType(schedule.getEquipment().getName())
                .build();
    }

    private PricingInfo mapToPricing(SabrePricingInformation pricingInfo) {
        SabreFare fare = pricingInfo.getFare();

        List<PassengerPricing> breakdown = new ArrayList<>();
        for (SabrePassengerFare pf : fare.getPassengerFares()) {
            breakdown.add(new PassengerPricing(
                    mapPassengerType(pf.getPassengerType()),
                    pf.getPassengerCount(),
                    pf.getFarePerPassenger()
            ));
        }

        return PricingInfo.builder()
                .totalPrice(fare.getTotalFare())
                .currency(fare.getCurrencyCode())
                .passengerBreakdown(breakdown)
                .taxes(fare.getTotalTax())
                .fees(fare.getTotalFees())
                .build();
    }

    private String mapPassengerType(String sabreType) {
        return switch (sabreType) {
            case "ADT" -> "ADULT";
            case "CNN" -> "CHILD";
            case "INF" -> "INFANT";
            default -> sabreType;
        };
    }
}