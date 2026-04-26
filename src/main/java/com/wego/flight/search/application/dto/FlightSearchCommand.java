package com.wego.flight.search.application.dto;

import com.wego.flight.search.domain.model.CabinClass;
import com.wego.flight.search.domain.model.TripType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class FlightSearchCommand {

    private String origin;
    private String destination;
    private LocalDate departureDate;
    private LocalDate returnDate;
    private TripType tripType;
    private int adults;
    private int children;
    private int infants;
    private CabinClass cabinClass;
    private boolean directOnly;
    private Integer maxStops;
    private List<String> preferredAirlines;
    private Integer maxResults;
}
