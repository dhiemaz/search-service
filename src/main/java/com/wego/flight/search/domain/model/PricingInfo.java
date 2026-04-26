package com.wego.flight.search.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class PricingInfo {

    private BigDecimal totalPrice;
    private String currency;
    private List<PassengerPricing> passengerBreakdown;
    private BigDecimal taxes;
    private BigDecimal fees;
}
