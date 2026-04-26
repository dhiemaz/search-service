package com.wego.flight.search.infrastructure.external.provider.amadeus.dto;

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
public class AmadeusFlightResponse {

    private List<AmadeusFlightOffer> data;

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AmadeusFlightOffer {
        private String id;
        private String source;
        private List<AmadeusItinerary> itineraries;
        private AmadeusPrice price;
        private List<AmadeusTravelerPricing> travelerPricings;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AmadeusItinerary {
        private String duration;
        private List<AmadeusSegment> segments;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AmadeusSegment {
        private String carrierCode;
        private String number;
        private AmadeusLocation departure;
        private AmadeusLocation arrival;
        private String duration;
        private AmadeusAircraft aircraft;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AmadeusLocation {
        private String iataCode;
        private LocalDateTime at;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AmadeusAircraft {
        private String code;
        private String name;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AmadeusPrice {
        private String currency;
        private BigDecimal grandTotal;
        private BigDecimal total;
        private BigDecimal base;
        private List<AmadeusFee> fees;
        private List<AmadeusTax> taxes;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AmadeusFee {
        private BigDecimal amount;
        private String type;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AmadeusTax {
        private BigDecimal amount;
        private String code;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AmadeusTravelerPricing {
        private String travelerId;
        private String travelerType;
        private AmadeusTravelerPrice price;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AmadeusTravelerPrice {
        private String currency;
        private BigDecimal total;
        private BigDecimal base;
    }
}