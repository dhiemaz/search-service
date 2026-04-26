package com.wego.flight.search.presentation.mapper;

import com.wego.flight.search.application.dto.FlightSearchCommand;
import com.wego.flight.search.domain.model.*;
import com.wego.flight.search.presentation.request.FlightSearchRequest;
import com.wego.flight.search.presentation.response.*;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class FlightSearchMapper {

    public FlightSearchCommand toCommand(FlightSearchRequest request) {
        // Uppercase IATA codes to normalize input — "jfk" and "JFK" should match the same airport
        return FlightSearchCommand.builder()
                .origin(request.getOrigin().toUpperCase())
                .destination(request.getDestination().toUpperCase())
                .departureDate(request.getDepartureDate())
                .returnDate(request.getReturnDate())
                .tripType(parseEnum(TripType.class, request.getTripType(), "tripType"))
                .adults(request.getPassengers().getAdults())
                .children(request.getPassengers().getChildren())
                .infants(request.getPassengers().getInfants())
                .cabinClass(parseEnum(CabinClass.class, request.getCabinClass(), "cabinClass"))
                .directOnly(request.getFilters() != null && request.getFilters().isDirectOnly())
                .maxStops(request.getFilters() != null ? request.getFilters().getMaxStops() : null)
                .preferredAirlines(request.getFilters() != null ? request.getFilters().getPreferredAirlines() : null)
                .maxResults(request.getFilters() != null ? request.getFilters().getMaxResults() : 20)
                .build();
    }

    // Convert string to enum with a user-friendly error message listing valid values,
    // instead of exposing the raw IllegalArgumentException from Enum.valueOf()
    private <T extends Enum<T>> T parseEnum(Class<T> enumClass, String value, String fieldName) {
        try {
            return Enum.valueOf(enumClass, value.toUpperCase());
        } catch (IllegalArgumentException e) {
            String validValues = Arrays.stream(enumClass.getEnumConstants())
                    .map(Enum::name)
                    .collect(Collectors.joining(", "));
            throw new IllegalArgumentException(
                    "Invalid " + fieldName + ": '" + value + "'. Valid values: " + validValues);
        }
    }

    public FlightSearchResponse toResponse(SearchResult result) {
        List<FlightOptionResponse> options = result.getResults().stream()
                .map(this::toFlightOptionResponse)
                .toList();

        SearchMetadataResponse metadata = SearchMetadataResponse.builder()
                .providersQueried(result.getMetadata().getProvidersQueried())
                .providersResponded(result.getMetadata().getProvidersResponded())
                .searchExecutionTimeMs(result.getMetadata().getSearchExecutionTimeMs())
                .warnings(result.getMetadata().getWarnings())
                .build();

        return FlightSearchResponse.builder()
                .searchId(result.getSearchId())
                .results(options)
                .metadata(metadata)
                .build();
    }

    private FlightOptionResponse toFlightOptionResponse(FlightOption option) {
        List<FlightSegmentResponse> segments = option.getSegments().stream()
                .map(this::toSegmentResponse)
                .toList();

        PricingResponse pricing = PricingResponse.builder()
                .totalPrice(option.getPricing().getTotalPrice())
                .currency(option.getPricing().getCurrency())
                .passengerBreakdown(option.getPricing().getPassengerBreakdown().stream()
                        .map(pp -> PassengerPricingResponse.builder()
                                .type(pp.getType())
                                .count(pp.getCount())
                                .pricePerPassenger(pp.getPricePerPassenger())
                                .build())
                        .toList())
                .taxes(option.getPricing().getTaxes())
                .fees(option.getPricing().getFees())
                .build();

        return FlightOptionResponse.builder()
                .segments(segments)
                .pricing(pricing)
                .providers(option.getProviders())
                .rankingScore(option.getRankingScore())
                .build();
    }

    private FlightSegmentResponse toSegmentResponse(FlightSegment segment) {
        return FlightSegmentResponse.builder()
                .carrier(segment.getCarrier())
                .flightNumber(segment.getFlightNumber())
                .departureAirport(segment.getDepartureAirport())
                .arrivalAirport(segment.getArrivalAirport())
                .departureTime(segment.getDepartureTime())
                .arrivalTime(segment.getArrivalTime())
                .duration(segment.getDuration().toString()) // ISO-8601 duration (e.g., "PT5H30M") for machine parsing
                .aircraftType(segment.getAircraftType())
                .build();
    }
}
