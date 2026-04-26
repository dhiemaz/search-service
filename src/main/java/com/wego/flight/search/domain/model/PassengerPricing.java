package com.wego.flight.search.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
@Builder
@AllArgsConstructor
public class PassengerPricing {

    private String type;
    private int count;
    private BigDecimal pricePerPassenger;
}
