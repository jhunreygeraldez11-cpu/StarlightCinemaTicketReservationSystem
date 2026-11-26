package com.scc.model;

public record Movie(
        int id,
        String title,
        String genre,
        int durationMinutes,
        String rating,
        double basePrice,
        String status
) {
}