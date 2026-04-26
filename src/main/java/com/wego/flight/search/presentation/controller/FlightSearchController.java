package com.wego.flight.search.presentation.controller;

import com.wego.flight.search.application.dto.FlightSearchCommand;
import com.wego.flight.search.application.port.input.FlightSearchUseCase;
import com.wego.flight.search.domain.model.SearchResult;
import com.wego.flight.search.presentation.mapper.FlightSearchMapper;
import com.wego.flight.search.presentation.request.FlightSearchRequest;
import com.wego.flight.search.presentation.response.FlightSearchResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static net.logstash.logback.argument.StructuredArguments.kv;

@Slf4j
@RestController
@RequestMapping("/api/v1/flights")
@RequiredArgsConstructor
@Tag(name = "Flight Search", description = "Search flights across multiple providers")
public class FlightSearchController {

    private final FlightSearchUseCase flightSearchUseCase;
    private final FlightSearchMapper mapper;

    @Operation(summary = "Search flights",
            description = "Execute a flight search across multiple providers and return aggregated, ranked results.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Search completed successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid search parameters")
    })
    @PostMapping("/search")
    public ResponseEntity<FlightSearchResponse> search(@Valid @RequestBody FlightSearchRequest request) {
        MDC.put("origin", request.getOrigin());
        MDC.put("destination", request.getDestination());

        try {
            log.info("Flight search request received",
                    kv("tripType", request.getTripType()),
                    kv("departureDate", request.getDepartureDate()),
                    kv("cabinClass", request.getCabinClass()),
                    kv("adults", request.getPassengers().getAdults()),
                    kv("children", request.getPassengers().getChildren()),
                    kv("infants", request.getPassengers().getInfants()));

            FlightSearchCommand command = mapper.toCommand(request);
            SearchResult result = flightSearchUseCase.search(command);
            FlightSearchResponse response = mapper.toResponse(result);

            MDC.put("searchId", result.getSearchId());

            log.info("Flight search completed",
                    kv("resultsCount", result.getResults().size()),
                    kv("providersQueried", result.getMetadata().getProvidersQueried()),
                    kv("providersResponded", result.getMetadata().getProvidersResponded()),
                    kv("executionTimeMs", result.getMetadata().getSearchExecutionTimeMs()),
                    kv("warnings", result.getMetadata().getWarnings()));

            return ResponseEntity.ok(response);
        } finally {
            // Clean up controller-scoped MDC keys only. TraceIdFilter manages its own
            // traceId cleanup — don't call MDC.clear() or it removes the trace ID
            // before the filter can write the response header.
            MDC.remove("origin");
            MDC.remove("destination");
            MDC.remove("searchId");
        }
    }
}
