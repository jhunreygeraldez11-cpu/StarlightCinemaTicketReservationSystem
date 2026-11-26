package com.scc.dao;

import com.scc.model.OperationResult;
import com.scc.model.TicketSale;
import com.scc.util.MoneyUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class TicketSaleDao {
    public static final double PESOS_PER_POINT = 100.0;

    private static final String SELECT_SALES =
            "SELECT t.id, t.cashier_id, u.username AS cashier_name, t.customer_id, c.username AS customer_name, "
                    + "t.screening_id, m.title AS movie_title, s.cinema_hall, s.showtime, "
                    + "t.quantity, t.unit_price, t.total_amount, t.status, t.created_at "
                    + "FROM ticket_sales t "
                    + "JOIN users u ON u.id = t.cashier_id "
                    + "LEFT JOIN users c ON c.id = t.customer_id "
                    + "JOIN screenings s ON s.id = t.screening_id "
                    + "JOIN movies m ON m.id = s.movie_id ";

    private final ActivityLogDao logDao = new ActivityLogDao();

    public OperationResult processTicketSale(int cashierId, Integer customerId, int screeningId, int quantity) {
        if (quantity <= 0) {
            return OperationResult.fail("Ticket quantity must be greater than 0.");
        }

        String selectSql = "SELECT m.title, s.cinema_hall, s.showtime, s.available_seats, s.ticket_price, s.status "
                + "FROM screenings s JOIN movies m ON m.id = s.movie_id WHERE s.id = ?";
        String insertSql = "INSERT INTO ticket_sales (cashier_id, customer_id, screening_id, quantity, unit_price, total_amount, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, 'CONFIRMED')";
        String deductSeatsSql = "UPDATE screenings SET available_seats = available_seats - ? WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String title;
                String hall;
                String showtime;
                int availableSeats;
                double unitPrice;
                String status;

                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setInt(1, screeningId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return OperationResult.fail("Screening ID #" + screeningId + " not found.");
                        }
                        title = rs.getString("title");
                        hall = rs.getString("cinema_hall");
                        showtime = rs.getString("showtime");
                        availableSeats = rs.getInt("available_seats");
                        unitPrice = rs.getDouble("ticket_price");
                        status = rs.getString("status");
                    }
                }

                if (!"OPEN".equalsIgnoreCase(status)) {
                    conn.rollback();
                    return OperationResult.fail("Screening #" + screeningId + " is CLOSED for ticket sales.");
                }
                if (quantity > availableSeats) {
                    conn.rollback();
                    return OperationResult.fail(String.format(
                            "Sale rejected: only %d seat(s) left for '%s' (%s).", availableSeats, title, hall));
                }

                double totalAmount = MoneyUtil.round2(unitPrice * quantity);
                int ticketId;
                try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                    ps.setInt(1, cashierId);
                    if (customerId == null) {
                        ps.setNull(2, Types.INTEGER);
                    } else {
                        ps.setInt(2, customerId);
                    }
                    ps.setInt(3, screeningId);
                    ps.setInt(4, quantity);
                    ps.setDouble(5, unitPrice);
                    ps.setDouble(6, totalAmount);
                    ps.executeUpdate();
                    ticketId = DatabaseConnection.lastInsertId(conn);
                }

                try (PreparedStatement ps = conn.prepareStatement(deductSeatsSql)) {
                    ps.setInt(1, quantity);
                    ps.setInt(2, screeningId);
                    ps.executeUpdate();
                }

                int remainingSeats = availableSeats - quantity;
                logDao.logAction(conn, cashierId, "TICKET_SOLD",
                        String.format("Ticket #%d - %d seat(s) for '%s' (%s @ %s) | Total: P%.2f",
                                ticketId, quantity, title, hall, showtime, totalAmount));
                conn.commit();

                return OperationResult.ok(String.format(
                        "Ticket #%d confirmed: %d x P%.2f = P%.2f for '%s' (%s). Remaining seats: %d.",
                        ticketId, quantity, unitPrice, totalAmount, title, hall, remainingSeats), ticketId);
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            return OperationResult.fail("Database error processing ticket sale: " + e.getMessage());
        }
    }

    public OperationResult cancelTicketSale(int cashierId, int ticketId, String reason) {
        String selectSql = "SELECT status, screening_id, quantity FROM ticket_sales WHERE id = ?";
        String updateSaleSql = "UPDATE ticket_sales SET status = 'CANCELLED' WHERE id = ?";
        String restoreSeatsSql = "UPDATE screenings SET available_seats = available_seats + ? WHERE id = ?";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String currentStatus;
                int screeningId;
                int quantity;

                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setInt(1, ticketId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return OperationResult.fail("Ticket #" + ticketId + " was not found.");
                        }
                        currentStatus = rs.getString("status");
                        screeningId = rs.getInt("screening_id");
                        quantity = rs.getInt("quantity");
                    }
                }

                if ("CANCELLED".equalsIgnoreCase(currentStatus)) {
                    conn.rollback();
                    return OperationResult.fail("Ticket #" + ticketId + " is already CANCELLED.");
                }

                try (PreparedStatement ps = conn.prepareStatement(updateSaleSql)) {
                    ps.setInt(1, ticketId);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(restoreSeatsSql)) {
                    ps.setInt(1, quantity);
                    ps.setInt(2, screeningId);
                    ps.executeUpdate();
                }

                logDao.logAction(conn, cashierId, "TICKET_CANCELLED",
                        String.format("Cancelled Ticket #%d (restored %d seat(s) to Screening #%d). Reason: %s",
                                ticketId, quantity, screeningId, reason));
                conn.commit();

                return OperationResult.ok("Ticket #" + ticketId + " CANCELLED and " + quantity + " seat(s) restored.", ticketId);
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            return OperationResult.fail("Database error cancelling ticket: " + e.getMessage());
        }
    }

    public List<TicketSale> getAllSales() {
        return query(SELECT_SALES + "ORDER BY t.created_at DESC, t.id DESC", null);
    }

    public List<TicketSale> getTodaySales() {
        return query(SELECT_SALES + "WHERE date(t.created_at) = date('now','localtime') ORDER BY t.created_at DESC, t.id DESC", null);
    }

    public List<TicketSale> getSalesByCustomer(int customerId) {
        return query(SELECT_SALES + "WHERE t.customer_id = ? ORDER BY t.created_at DESC, t.id DESC", customerId);
    }

    public int getLoyaltyPoints(int customerId) {
        String sql = "SELECT COALESCE(SUM(total_amount), 0) FROM ticket_sales WHERE customer_id = ? AND status = 'CONFIRMED'";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return (int) Math.floor(rs.getDouble(1) / PESOS_PER_POINT);
                }
            }
        } catch (SQLException e) {
            System.err.println("Error computing loyalty points: " + e.getMessage());
        }
        return 0;
    }

    private List<TicketSale> query(String sql, Integer customerId) {
        List<TicketSale> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (customerId != null) {
                ps.setInt(1, customerId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int cust = rs.getInt("customer_id");
                    Integer custId = rs.wasNull() ? null : cust;
                    list.add(new TicketSale(
                            rs.getInt("id"),
                            rs.getInt("cashier_id"),
                            rs.getString("cashier_name"),
                            custId,
                            rs.getString("customer_name"),
                            rs.getInt("screening_id"),
                            rs.getString("movie_title"),
                            rs.getString("cinema_hall"),
                            rs.getString("showtime"),
                            rs.getInt("quantity"),
                            rs.getDouble("unit_price"),
                            rs.getDouble("total_amount"),
                            rs.getString("status"),
                            rs.getString("created_at")
                    ));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error loading ticket sales: " + e.getMessage());
        }
        return list;
    }
}