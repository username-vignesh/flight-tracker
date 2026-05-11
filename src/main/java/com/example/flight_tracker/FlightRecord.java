package com.example.flight_tracker;

public record FlightRecord(
                String icao24,
                String callsign,
                String originCountry,
                Double longitude,
                Double latitude,
                Double altitude,
                Double velocity,
                Double trueTrack) {
}
