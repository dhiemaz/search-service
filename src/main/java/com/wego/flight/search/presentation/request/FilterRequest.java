package com.wego.flight.search.presentation.request;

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
    private Integer maxStops;
    private List<String> preferredAirlines;
    private Integer maxResults = 20;
}