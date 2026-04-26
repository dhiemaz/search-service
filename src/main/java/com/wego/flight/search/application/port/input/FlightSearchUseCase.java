package com.wego.flight.search.application.port.input;

import com.wego.flight.search.application.dto.FlightSearchCommand;
import com.wego.flight.search.domain.model.SearchResult;

public interface FlightSearchUseCase {

    SearchResult search(FlightSearchCommand command);
}
