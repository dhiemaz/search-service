package com.wego.flight.search.presentation.request;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FilterRequest {

    private boolean directOnly = false;

    @Min(value = 0, message = "maxStops cannot be negative")
    private Integer maxStops;

    private List<String> preferredAirlines;

    @Min(value = 1, message = "maxResults must be at least 1")
    private Integer maxResults = 20;
}