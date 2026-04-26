package com.wego.flight.search.presentation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.wego.flight.search.application.dto.FlightSearchCommand;
import com.wego.flight.search.application.port.input.FlightSearchUseCase;
import com.wego.flight.search.domain.model.*;
import com.wego.flight.search.presentation.exception.GlobalExceptionHandler;
import com.wego.flight.search.presentation.mapper.FlightSearchMapper;
import com.wego.flight.search.presentation.request.FilterRequest;
import com.wego.flight.search.presentation.request.FlightSearchRequest;
import com.wego.flight.search.presentation.request.PassengerRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class FlightSearchControllerTest {

    private MockMvc mockMvc;

    @Mock
    private FlightSearchUseCase flightSearchUseCase;

    private final FlightSearchMapper mapper = new FlightSearchMapper();

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        FlightSearchController controller = new FlightSearchController(flightSearchUseCase, mapper);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    private FlightSearchRequest validRequest() {
        PassengerRequest passengers = new PassengerRequest(2, 1, 0);
        FilterRequest filters = new FilterRequest(false, null, null, 20);
        return new FlightSearchRequest(
                "JFK", "LAX",
                LocalDate.of(2026, 6, 15), null,
                "ONE_WAY", passengers, "ECONOMY", filters
        );
    }

    private SearchResult mockSearchResult() {
        FlightSegment segment = FlightSegment.builder()
                .carrier("UA")
                .flightNumber("UA100")
                .departureAirport("JFK")
                .arrivalAirport("LAX")
                .departureTime(LocalDateTime.of(2026, 6, 15, 8, 0))
                .arrivalTime(LocalDateTime.of(2026, 6, 15, 11, 30))
                .duration(Duration.ofMinutes(330))
                .aircraftType("Boeing 787")
                .build();

        PricingInfo pricing = PricingInfo.builder()
                .totalPrice(BigDecimal.valueOf(550))
                .currency("USD")
                .passengerBreakdown(List.of(new PassengerPricing("ADULT", 2, BigDecimal.valueOf(250))))
                .taxes(BigDecimal.valueOf(30))
                .fees(BigDecimal.valueOf(20))
                .build();

        FlightOption option = FlightOption.builder()
                .segments(List.of(segment))
                .pricing(pricing)
                .providers(List.of("sabre"))
                .rankingScore(0.85)
                .build();

        SearchMetadata metadata = SearchMetadata.builder()
                .providersQueried(List.of("sabre", "amadeus"))
                .providersResponded(List.of("sabre", "amadeus"))
                .searchExecutionTimeMs(120)
                .warnings(List.of())
                .build();

        return SearchResult.builder()
                .searchId(UUID.randomUUID().toString())
                .results(List.of(option))
                .metadata(metadata)
                .build();
    }

    @Test
    void search_shouldReturnOkWithResults() throws Exception {
        when(flightSearchUseCase.search(any(FlightSearchCommand.class))).thenReturn(mockSearchResult());

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.searchId").isNotEmpty())
                .andExpect(jsonPath("$.results").isArray())
                .andExpect(jsonPath("$.results[0].segments[0].carrier").value("UA"))
                .andExpect(jsonPath("$.results[0].pricing.totalPrice").value(550))
                .andExpect(jsonPath("$.results[0].rankingScore").value(0.85))
                .andExpect(jsonPath("$.metadata.providersQueried").isArray());
    }

    @Test
    void search_shouldReturn400WhenOriginMissing() throws Exception {
        FlightSearchRequest request = validRequest();
        request.setOrigin(null);

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_shouldReturn400WhenDestinationMissing() throws Exception {
        FlightSearchRequest request = validRequest();
        request.setDestination(null);

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_shouldReturn400WhenDepartureDateMissing() throws Exception {
        FlightSearchRequest request = validRequest();
        request.setDepartureDate(null);

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_shouldReturn400WhenTripTypeMissing() throws Exception {
        FlightSearchRequest request = validRequest();
        request.setTripType(null);

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_shouldReturn400WhenCabinClassMissing() throws Exception {
        FlightSearchRequest request = validRequest();
        request.setCabinClass(null);

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_shouldReturn400WhenPassengersMissing() throws Exception {
        FlightSearchRequest request = validRequest();
        request.setPassengers(null);

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_shouldReturn400WhenOriginInvalidLength() throws Exception {
        FlightSearchRequest request = validRequest();
        request.setOrigin("JF");

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_shouldReturn400WhenIllegalArgumentThrown() throws Exception {
        when(flightSearchUseCase.search(any())).thenThrow(new IllegalArgumentException("Unknown origin airport: JFK"));

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unknown origin airport: JFK"));
    }

    @Test
    void search_shouldReturn400WhenInvalidTripType() throws Exception {
        FlightSearchRequest request = validRequest();
        request.setTripType("BUSINESS_CLASS");

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void search_shouldReturn400WhenInvalidCabinClass() throws Exception {
        FlightSearchRequest request = validRequest();
        request.setCabinClass("SUPER_FIRST");

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void search_shouldReturn400WhenDepartureDateInPast() throws Exception {
        FlightSearchRequest request = validRequest();
        request.setDepartureDate(LocalDate.of(2020, 1, 1));

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_shouldReturn400WhenMalformedJson() throws Exception {
        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Malformed Request"));
    }

    @Test
    void search_shouldReturn400WhenInvalidDateFormat() throws Exception {
        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "origin": "JFK",
                              "destination": "LAX",
                              "departureDate": "not-a-date",
                              "tripType": "ONE_WAY",
                              "passengers": { "adults": 1 },
                              "cabinClass": "ECONOMY"
                            }
                            """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Malformed Request"));
    }

    @Test
    void search_shouldReturn400WhenNegativeMaxStops() throws Exception {
        FlightSearchRequest request = validRequest();
        request.setFilters(new FilterRequest(false, -1, null, 20));

        mockMvc.perform(post("/api/v1/flights/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}