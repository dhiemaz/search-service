package com.wego.flight.search.presentation.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class FlightSearchResponse {

    private String searchId;
    private List<FlightOptionResponse> results;
    private SearchMetadataResponse metadata;
}
