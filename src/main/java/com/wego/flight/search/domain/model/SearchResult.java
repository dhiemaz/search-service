package com.wego.flight.search.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class SearchResult {

    private String searchId;
    private List<FlightOption> results;
    private SearchMetadata metadata;
}
