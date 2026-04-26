package com.wego.flight.search.infrastructure.external.provider.sabre.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SabreFlightResponse {

    private List<SabreItinerary> groupedItineraryResponse;

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SabreItinerary {
        private String id;
        private List<SabreLeg> legs;
        private SabrePricingInformation pricingInformation;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SabreLeg {
        private String elapsedTime;
        private List<SabreSchedule> schedules;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SabreSchedule {
        private String carrier;
        private String flightNumber;
        private SabreEndpoint departure;
        private SabreEndpoint arrival;
        private String elapsedTime;
        private SabreEquipment equipment;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SabreEndpoint {
        private String airport;
        private LocalDateTime dateTime;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SabreEquipment {
        private String code;
        private String name;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SabrePricingInformation {
        private SabreFare fare;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SabreFare {
        private String currencyCode;
        private BigDecimal totalFare;
        private BigDecimal baseFare;
        private BigDecimal totalTax;
        private BigDecimal totalFees;
        private List<SabrePassengerFare> passengerFares;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SabrePassengerFare {
        private String passengerType;
        private int passengerCount;
        private BigDecimal farePerPassenger;
    }
}