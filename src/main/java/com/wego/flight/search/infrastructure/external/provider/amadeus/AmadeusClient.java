package com.wego.flight.search.infrastructure.external.provider.amadeus;

import com.wego.flight.search.domain.model.SearchCriteria;
import com.wego.flight.search.infrastructure.external.provider.amadeus.dto.AmadeusFlightResponse;

public interface AmadeusClient {

    AmadeusFlightResponse searchFlights(SearchCriteria criteria);
}