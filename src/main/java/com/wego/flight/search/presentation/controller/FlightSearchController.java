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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
        FlightSearchCommand command = mapper.toCommand(request);
        SearchResult result = flightSearchUseCase.search(command);
        FlightSearchResponse response = mapper.toResponse(result);
        return ResponseEntity.ok(response);
    }
}
