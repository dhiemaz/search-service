package com.wego.flight.search.application.port.output;

import com.wego.flight.search.domain.model.FlightOption;
import com.wego.flight.search.domain.model.SearchCriteria;

import java.util.List;

public interface FlightSearchProviderPort {

    String getProviderName();

    List<FlightOption> search(SearchCriteria criteria);
}
