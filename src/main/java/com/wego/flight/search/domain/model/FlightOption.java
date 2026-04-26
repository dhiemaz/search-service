package com.wego.flight.search.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class FlightOption {

    private List<FlightSegment> segments;
    private PricingInfo pricing;
    private List<String> providers;

    @Setter
    private double rankingScore;
}
