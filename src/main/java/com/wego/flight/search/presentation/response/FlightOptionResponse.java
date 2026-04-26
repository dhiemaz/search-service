package com.wego.flight.search.presentation.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class FlightOptionResponse {

    private List<FlightSegmentResponse> segments;
    private PricingResponse pricing;
    private List<String> providers;
    private double rankingScore;
}
