package com.example.flight_tracker;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FlightService {
    private final String OPENSKY_URL = "https://opensky-network.org/api/states/all";
    private List<FlightRecord> cachedFlights = new ArrayList<>();
    private long lastFetchTime = 0;

    private String accessToken = null;
    private long tokenExpiryTime = 0;
    private boolean isTemporarilyBlocked = false;
    private long blockExpiryTime = 0;

    // Helper to get/refresh the OAuth2 Token
    private void fetchAccessToken() {
        // 1. MUST use strings from credentials.json
        String clientId = "vignesh-api-client";
        String clientSecret = "LvOajKZuYruW1Ikzvu7pEPA0d0ex7aMZ";

        // 2. The new 2026 Auth Endpoint
        String tokenUrl = "https://auth.opensky-network.org/auth/realms/opensky-network/protocol/openid-connect/token";

        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        // Using a more standard browser header to avoid WAF blocks
        headers.set("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("grant_type", "client_credentials");
        body.add("client_id", clientId);
        body.add("client_secret", clientSecret);

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);

        try {
            System.out.println("Connecting to new auth server...");
            ResponseEntity<Map> response = restTemplate.postForEntity(tokenUrl, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                this.accessToken = (String) response.getBody().get("access_token");

                // Set expiry (Tokens usually last 30 minutes / 1800 seconds)
                Integer expiresIn = (Integer) response.getBody().get("expires_in");
                this.tokenExpiryTime = System.currentTimeMillis() + (expiresIn * 1000) - 30000;

                System.out.println("SUCCESS: Access Token Acquired.");
            }
        } catch (org.springframework.web.client.HttpStatusCodeException e) {
            System.err.println("Auth Error: " + e.getStatusCode());
            System.err.println("Details: " + e.getResponseBodyAsString());
        } catch (Exception e) {
            System.err.println("Connection Error: " + e.getMessage());
        }
    }

    private void fetchFromOpenSky() {
        // 1. Check if we need a new token
        if (this.accessToken == null || System.currentTimeMillis() > tokenExpiryTime) {
            fetchAccessToken();
        }

        if (this.accessToken == null)
            return;

        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(this.accessToken); // Adds "Authorization: Bearer <token>"
        HttpEntity<String> entity = new HttpEntity<>(headers);

        try {
            ResponseEntity<Map> response = restTemplate.exchange(OPENSKY_URL, HttpMethod.GET, entity, Map.class);
            Map<String, Object> body = response.getBody();

            if (body != null && body.containsKey("states")) {
                List<List<Object>> states = (List<List<Object>>) body.get("states");

                this.cachedFlights = states.stream()
                        .filter(s -> s.get(5) != null && s.get(6) != null) // Ensure GPS data exists
                        .map(s -> new FlightRecord(
                                (String) s.get(0), // icao24
                                ((String) s.get(1)).trim(), // callsign
                                (String) s.get(2), // originCountry
                                ((Number) s.get(5)).doubleValue(), // longitude
                                ((Number) s.get(6)).doubleValue(), // latitude
                                s.get(7) != null ? ((Number) s.get(7)).doubleValue() : 0.0, // altitude
                                s.get(9) != null ? ((Number) s.get(9)).doubleValue() : 0.0,
                                s.get(10) != null ? ((Number) s.get(10)).doubleValue() : 0.0// velocity
                        )).collect(Collectors.toList());

                this.lastFetchTime = System.currentTimeMillis();
                System.out.println("Fetched " + cachedFlights.size() + " flights successfully.");
            }
        } catch (Exception e) {
            System.err.println("Error during OpenSky data fetch: " + e.getMessage());
            // If it's a 401, clear the token so it refreshes next time
            if (e.getMessage().contains("401")) {
                this.accessToken = null;
            }
        }
    }

    public List<FlightRecord> getFlights(String country) {
        // Refresh data if cache is empty or older than 60 seconds
        if (this.cachedFlights.isEmpty() || System.currentTimeMillis() - this.lastFetchTime > 60000) {
            fetchFromOpenSky();
        }

        if (country != null && !country.isEmpty()) {
            return this.cachedFlights.stream()
                    .filter(f -> f.originCountry() != null && f.originCountry().equalsIgnoreCase(country))
                    .collect(Collectors.toList());
        }

        return this.cachedFlights;
    }
}
