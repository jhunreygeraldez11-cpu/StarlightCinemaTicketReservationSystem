package com.scc.model;

public record TicketSale(
        int id,
        int cashierId,
        String cashierName,
        Integer customerId,
        String customerName,
        int screeningId,
        String movieTitle,
        String cinemaHall,
        String showtime,
        int quantity,
        double unitPrice,
        double totalAmount,
        String status,
        String createdAt
) {
}