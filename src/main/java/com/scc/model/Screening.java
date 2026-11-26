package com.scc.model;

public record Screening(
        int id,
        int movieId,
        String movieTitle,
        String cinemaHall,
        String showtime,
        int totalSeats,
        int availableSeats,
        double ticketPrice,
        String status
) {
}