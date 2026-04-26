package com.wego.flight.search.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class SearchMetadata {

    private List<String> providersQueried;
    private List<String> providersResponded;
    private long searchExecutionTimeMs;
    private List<String> warnings;
}
