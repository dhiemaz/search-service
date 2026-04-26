package com.wego.flight.search.application.service;

import com.wego.flight.search.application.dto.FlightSearchCommand;
import com.wego.flight.search.application.port.input.FlightSearchUseCase;
import com.wego.flight.search.application.port.output.FlightSearchProviderPort;
import com.wego.flight.search.domain.model.*;
import com.wego.flight.search.domain.repository.AirportRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static net.logstash.logback.argument.StructuredArguments.kv;

@Slf4j
@Service
@RequiredArgsConstructor
public class FlightSearchService implements FlightSearchUseCase {

    private static final long PROVIDER_TIMEOUT_MS = 5000;

    // Ranking weights: price matters most to budget-conscious travelers, but duration
    // and stops significantly affect travel experience. 40/30/30 balances value vs comfort.
    private static final double PRICE_WEIGHT = 0.40;
    private static final double DURATION_WEIGHT = 0.30;
    private static final double STOPS_WEIGHT = 0.30;

    // Spring auto-injects all FlightSearchProviderPort beans — adding a new provider
    // adapter is zero-change here, just register it as a @Component
    private final List<FlightSearchProviderPort> providers;
    private final AirportRepository airportRepository;
    private final ExecutorService executorService = Executors.newFixedThreadPool(4);

    @Override
    public SearchResult search(FlightSearchCommand command) {
        long startTime = System.currentTimeMillis();

        validateAirports(command.getOrigin(), command.getDestination());
        validateTripDates(command);

        SearchCriteria criteria = mapToCriteria(command);

        List<String> providersQueried = providers.stream()
                .map(FlightSearchProviderPort::getProviderName)
                .toList();

        log.info("Querying flight providers", kv("providers", providersQueried));

        List<String> providersResponded = new ArrayList<>();
        List<FlightOption> allOptions = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        // Fan out to all providers concurrently. Each provider gets its own timeout
        // so a slow/dead provider doesn't block results from healthy ones.
        // Failures are captured as warnings, not exceptions — partial results are
        // better than no results in a search aggregator.
        List<CompletableFuture<ProviderResult>> futures = providers.stream()
                .map(provider -> CompletableFuture.supplyAsync(
                        () -> queryProvider(provider, criteria), executorService
                ).orTimeout(PROVIDER_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .exceptionally(ex -> {
                    log.warn("Provider '{}' failed: {}", provider.getProviderName(), ex.getMessage());
                    return new ProviderResult(provider.getProviderName(), List.of(),
                            "Provider '" + provider.getProviderName() + "' failed: " + ex.getMessage());
                }))
                .toList();

        List<ProviderResult> results = futures.stream()
                .map(CompletableFuture::join)
                .toList();

        for (ProviderResult result : results) {
            if (result.warning() != null) {
                warnings.add(result.warning());
            } else {
                providersResponded.add(result.providerName());
            }
            allOptions.addAll(result.options());
        }

        log.info("Provider results aggregated",
                kv("totalOptions", allOptions.size()),
                kv("providersResponded", providersResponded),
                kv("warningsCount", warnings.size()));

        int beforeFilter = allOptions.size();
        allOptions = applyFilters(allOptions, criteria);
        calculateRankingScores(allOptions);
        allOptions.sort(Comparator.comparingDouble(FlightOption::getRankingScore).reversed());

        if (criteria.getMaxResults() != null && allOptions.size() > criteria.getMaxResults()) {
            allOptions = allOptions.subList(0, criteria.getMaxResults());
        }

        log.info("Results filtered and ranked",
                kv("beforeFilter", beforeFilter),
                kv("afterFilter", allOptions.size()));

        long executionTime = System.currentTimeMillis() - startTime;

        SearchMetadata metadata = SearchMetadata.builder()
                .providersQueried(providersQueried)
                .providersResponded(providersResponded)
                .searchExecutionTimeMs(executionTime)
                .warnings(warnings)
                .build();

        return SearchResult.builder()
                .searchId(UUID.randomUUID().toString())
                .results(allOptions)
                .metadata(metadata)
                .build();
    }

    private void validateAirports(String origin, String destination) {
        if (!airportRepository.existsByIataCode(origin)) {
            throw new IllegalArgumentException("Unknown origin airport: " + origin);
        }
        if (!airportRepository.existsByIataCode(destination)) {
            throw new IllegalArgumentException("Unknown destination airport: " + destination);
        }
        if (origin.equalsIgnoreCase(destination)) {
            throw new IllegalArgumentException("Origin and destination must be different");
        }
    }

    private void validateTripDates(FlightSearchCommand command) {
        if (command.getTripType() == TripType.ROUND_TRIP && command.getReturnDate() == null) {
            throw new IllegalArgumentException("Return date is required for round-trip searches");
        }
        if (command.getReturnDate() != null && command.getReturnDate().isBefore(command.getDepartureDate())) {
            throw new IllegalArgumentException("Return date must be on or after departure date");
        }
    }

    private SearchCriteria mapToCriteria(FlightSearchCommand command) {
        return SearchCriteria.builder()
                .origin(command.getOrigin())
                .destination(command.getDestination())
                .departureDate(command.getDepartureDate())
                .returnDate(command.getReturnDate())
                .tripType(command.getTripType())
                .adults(command.getAdults())
                .children(command.getChildren())
                .infants(command.getInfants())
                .cabinClass(command.getCabinClass())
                .directOnly(command.isDirectOnly())
                .maxStops(command.getMaxStops())
                .preferredAirlines(command.getPreferredAirlines())
                .maxResults(command.getMaxResults())
                .build();
    }

    private ProviderResult queryProvider(FlightSearchProviderPort provider, SearchCriteria criteria) {
        List<FlightOption> options = provider.search(criteria);
        return new ProviderResult(provider.getProviderName(), options, null);
    }

    private List<FlightOption> applyFilters(List<FlightOption> options, SearchCriteria criteria) {
        return options.stream()
                .filter(option -> {
                    if (criteria.isDirectOnly()) {
                        return option.getSegments().size() == 1;
                    }
                    return true;
                })
                .filter(option -> {
                    if (criteria.getMaxStops() != null) {
                        return option.getSegments().size() - 1 <= criteria.getMaxStops();
                    }
                    return true;
                })
                .filter(option -> {
                    if (criteria.getPreferredAirlines() != null && !criteria.getPreferredAirlines().isEmpty()) {
                        return option.getSegments().stream()
                                .anyMatch(seg -> criteria.getPreferredAirlines().contains(seg.getCarrier()));
                    }
                    return true;
                })
                .collect(Collectors.toList());
    }

    // Ranking uses min-max normalization: each dimension (price, duration, stops) is
    // scaled to 0.0–1.0 relative to the current result set. This means scores are
    // comparable within a single search but not across different searches.
    // Inverted (1.0 - normalized) so that lower price/duration/stops = higher score.
    private void calculateRankingScores(List<FlightOption> options) {
        if (options.isEmpty()) return;

        BigDecimal maxPrice = options.stream()
                .map(o -> o.getPricing().getTotalPrice())
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ONE);

        long maxDuration = options.stream()
                .mapToLong(o -> o.getSegments().stream()
                        .mapToLong(s -> s.getDuration().toMinutes())
                        .sum())
                .max()
                .orElse(1L);

        int maxStops = options.stream()
                .mapToInt(o -> o.getSegments().size() - 1)
                .max()
                .orElse(1);

        for (FlightOption option : options) {
            double priceScore = 1.0 - option.getPricing().getTotalPrice()
                    .doubleValue() / maxPrice.doubleValue();

            long totalDuration = option.getSegments().stream()
                    .mapToLong(s -> s.getDuration().toMinutes())
                    .sum();
            double durationScore = 1.0 - (double) totalDuration / maxDuration;

            int stops = option.getSegments().size() - 1;
            // All direct flights: everyone gets perfect stops score
            double stopsScore = maxStops == 0 ? 1.0 : 1.0 - (double) stops / maxStops;

            double score = (PRICE_WEIGHT * priceScore)
                    + (DURATION_WEIGHT * durationScore)
                    + (STOPS_WEIGHT * stopsScore);

            // Round to 2 decimals to avoid floating-point noise in API responses
            option.setRankingScore(Math.round(score * 100.0) / 100.0);
        }
    }

    private record ProviderResult(String providerName, List<FlightOption> options, String warning) {}
}
