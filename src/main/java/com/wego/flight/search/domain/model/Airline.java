package com.wego.flight.search.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class Airline {

    private String iataCode;
    private String name;
}