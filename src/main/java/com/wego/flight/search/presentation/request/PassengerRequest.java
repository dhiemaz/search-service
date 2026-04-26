package com.wego.flight.search.presentation.request;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PassengerRequest {

    @Min(value = 1, message = "At least 1 adult is required")
    private int adults = 1;

    @Min(value = 0, message = "Children count cannot be negative")
    private int children = 0;

    @Min(value = 0, message = "Infants count cannot be negative")
    private int infants = 0;
}