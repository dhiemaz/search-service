package com.wego.flight.search.presentation.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class PricingResponse {

    private BigDecimal totalPrice;
    private String currency;
    private List<PassengerPricingResponse> passengerBreakdown;
    private BigDecimal taxes;
    private BigDecimal fees;
}
