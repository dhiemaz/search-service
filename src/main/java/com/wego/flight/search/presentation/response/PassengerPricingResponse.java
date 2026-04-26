package com.wego.flight.search.presentation.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
@Builder
@AllArgsConstructor
public class PassengerPricingResponse {

    private String type;
    private int count;
    private BigDecimal pricePerPassenger;
}
