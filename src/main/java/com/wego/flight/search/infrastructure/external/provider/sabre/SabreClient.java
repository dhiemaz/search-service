package com.wego.flight.search.infrastructure.external.provider.sabre;

import com.wego.flight.search.domain.model.SearchCriteria;
import com.wego.flight.search.infrastructure.external.provider.sabre.dto.SabreFlightResponse;

public interface SabreClient {

    SabreFlightResponse searchFlights(SearchCriteria criteria);
}