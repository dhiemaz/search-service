package com.wego.flight.search.presentation.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.wego.flight.search.presentation.request.FlightSearchRequest;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
    }

    @Test
    void handleValidation_shouldReturnBadRequestWithFieldErrors() throws NoSuchMethodException {
        BindingResult bindingResult = new BeanPropertyBindingResult(new FlightSearchRequest(), "request");
        bindingResult.rejectValue("origin", "NotBlank", "Origin airport is required");
        bindingResult.rejectValue("departureDate", "NotNull", "Departure date is required");

        MethodParameter methodParameter = new MethodParameter(
                GlobalExceptionHandlerTest.class.getDeclaredMethod("dummyMethod", String.class), 0);
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(methodParameter, bindingResult);

        ResponseEntity<Map<String, Object>> response = handler.handleValidation(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).containsEntry("status", 400);
        assertThat(response.getBody()).containsEntry("error", "Validation Failed");

        @SuppressWarnings("unchecked")
        List<String> messages = (List<String>) response.getBody().get("messages");
        assertThat(messages).hasSize(2);
        assertThat(messages).anyMatch(m -> m.contains("origin"));
        assertThat(messages).anyMatch(m -> m.contains("departureDate"));
    }

    @Test
    void handleIllegalArgument_shouldReturnBadRequestWithMessage() {
        IllegalArgumentException ex = new IllegalArgumentException("Unknown origin airport: XXX");

        ResponseEntity<Map<String, Object>> response = handler.handleIllegalArgument(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).containsEntry("status", 400);
        assertThat(response.getBody()).containsEntry("error", "Bad Request");
        assertThat(response.getBody()).containsEntry("message", "Unknown origin airport: XXX");
    }

    @Test
    void handleGeneral_shouldReturnInternalServerError() {
        Exception ex = new RuntimeException("Something went wrong");

        ResponseEntity<Map<String, Object>> response = handler.handleGeneral(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).containsEntry("status", 500);
        assertThat(response.getBody()).containsEntry("error", "Internal Server Error");
        assertThat(response.getBody()).containsEntry("message", "An unexpected error occurred");
    }

    @Test
    void handleUnreadableMessage_shouldReturnBadRequest() {
        MockHttpInputMessage inputMessage = new MockHttpInputMessage("bad".getBytes(StandardCharsets.UTF_8));
        HttpMessageNotReadableException ex = new HttpMessageNotReadableException(
                "JSON parse error", new RuntimeException("Unexpected character"), inputMessage);

        ResponseEntity<Map<String, Object>> response = handler.handleUnreadableMessage(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).containsEntry("status", 400);
        assertThat(response.getBody()).containsEntry("error", "Malformed Request");
    }

    @Test
    void handleUnsupportedMediaType_shouldReturn415() {
        HttpMediaTypeNotSupportedException ex = new HttpMediaTypeNotSupportedException(
                MediaType.TEXT_PLAIN, List.of(MediaType.APPLICATION_JSON));

        ResponseEntity<Map<String, Object>> response = handler.handleUnsupportedMediaType(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(response.getBody()).containsEntry("status", 415);
        assertThat(response.getBody()).containsEntry("error", "Unsupported Media Type");
    }

    @Test
    void handleMethodNotAllowed_shouldReturn405() {
        HttpRequestMethodNotSupportedException ex = new HttpRequestMethodNotSupportedException("GET");

        ResponseEntity<Map<String, Object>> response = handler.handleMethodNotAllowed(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getBody()).containsEntry("status", 405);
        assertThat(response.getBody()).containsEntry("error", "Method Not Allowed");
        assertThat((String) response.getBody().get("message")).contains("GET");
    }

    @SuppressWarnings("unused")
    private void dummyMethod(String param) {}
}