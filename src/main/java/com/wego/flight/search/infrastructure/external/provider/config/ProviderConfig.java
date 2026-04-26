package com.wego.flight.search.infrastructure.external.provider.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "providers")
public class ProviderConfig {

    private AmadeusProperties amadeus = new AmadeusProperties();
    private SabreProperties sabre = new SabreProperties();

    @Getter
    @Setter
    public static class AmadeusProperties {
        private boolean enabled = true;
        private String baseUrl = "https://api.amadeus.com";
        private String apiKey = "";
        private String apiSecret = "";
        private int timeoutMs = 5000;
    }

    @Getter
    @Setter
    public static class SabreProperties {
        private boolean enabled = true;
        private String baseUrl = "https://api.sabre.com";
        private String clientId = "";
        private String clientSecret = "";
        private int timeoutMs = 5000;
    }
}