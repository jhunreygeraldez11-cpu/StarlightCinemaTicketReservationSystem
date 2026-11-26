package com.scc.dao;

import com.scc.model.OperationResult;
import com.scc.model.Screening;
import com.scc.util.MoneyUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ScreeningDao {
    private static final String SELECT_SCREENINGS =
            "SELECT s.id, s.movie_id, m.title AS movie_title, s.cinema_hall, s.showtime, "
                    + "s.total_seats, s.available_seats, s.ticket_price, s.status "
                    + "FROM screenings s JOIN movies m ON m.id = s.movie_id ";

    private final ActivityLogDao logDao = new ActivityLogDao();

    public OperationResult scheduleScreening(int userId, int movieId, String hall, String showtime,
                                             int totalSeats, double ticketPrice) {
        double price = MoneyUtil.round2(ticketPrice);
        if (totalSeats <= 0 || price <= 0) {
            return OperationResult.fail("Total seats and ticket price must be greater than 0.");
        }
        String sql = "INSERT INTO screenings (movie_id, cinema_hall, showtime, total_seats, available_seats, ticket_price, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, 'OPEN')";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, movieId);
            ps.setString(2, hall);
            ps.setString(3, showtime);
            ps.setInt(4, totalSeats);
            ps.setInt(5, totalSeats);
            ps.setDouble(6, price);
            ps.executeUpdate();
            int id = DatabaseConnection.lastInsertId(conn);
            logDao.logAction(conn, userId, "SCREENING_SCHEDULED",
                    String.format("Scheduled Screening #%d (Movie ID %d, %s @ %s, %d seats, P%.2f)",
                            id, movieId, hall, showtime, totalSeats, price));
            return OperationResult.ok("Screening #" + id + " scheduled successfully.", id);
        } catch (SQLException e) {
            return OperationResult.fail("Failed to schedule screening: " + e.getMessage());
        }
    }

    public OperationResult updateScreeningStatus(int userId, int screeningId, String newStatus) {
        String status = newStatus.toUpperCase();
        if (!status.equals("OPEN") && !status.equals("CLOSED")) {
            return OperationResult.fail("Status must be OPEN or CLOSED.");
        }
        Screening existing = findById(screeningId);
        if (existing == null) {
            return OperationResult.fail("Screening #" + screeningId + " not found.");
        }
        String sql = "UPDATE screenings SET status = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, screeningId);
            if (ps.executeUpdate() > 0) {
                logDao.logAction(conn, userId, "SCREENING_STATUS_UPDATED",
                        String.format("Updated Screening #%d (%s) status from %s to %s",
                                screeningId, existing.movieTitle(), existing.status(), status));
                return OperationResult.ok("Screening #" + screeningId + " status set to " + status + ".", screeningId);
            }
        } catch (SQLException e) {
            return OperationResult.fail("Database error updating screening: " + e.getMessage());
        }
        return OperationResult.fail("Failed to update screening status.");
    }

    public List<Screening> getAllScreenings() {
        return query(SELECT_SCREENINGS + "ORDER BY s.showtime ASC, s.id ASC");
    }

    public List<Screening> getOpenScreenings() {
        return query(SELECT_SCREENINGS + "WHERE s.status = 'OPEN' AND m.status = 'NOW_SHOWING' ORDER BY s.showtime ASC");
    }

    public Screening findById(int id) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_SCREENINGS + "WHERE s.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            System.err.println("Error finding screening: " + e.getMessage());
        }
        return null;
    }

    private List<Screening> query(String sql) {
        List<Screening> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            System.err.println("Error fetching screenings: " + e.getMessage());
        }
        return list;
    }

    private Screening mapRow(ResultSet rs) throws SQLException {
        return new Screening(
                rs.getInt("id"),
                rs.getInt("movie_id"),
                rs.getString("movie_title"),
                rs.getString("cinema_hall"),
                rs.getString("showtime"),
                rs.getInt("total_seats"),
                rs.getInt("available_seats"),
                rs.getDouble("ticket_price"),
                rs.getString("status")
        );
    }
}