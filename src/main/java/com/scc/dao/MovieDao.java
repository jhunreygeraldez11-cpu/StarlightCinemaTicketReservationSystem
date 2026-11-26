package com.scc.dao;

import com.scc.model.Movie;
import com.scc.model.OperationResult;
import com.scc.util.MoneyUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class MovieDao {
    private static final String SELECT_MOVIES =
            "SELECT id, title, genre, duration_minutes, rating, base_price, status FROM movies ";

    private final ActivityLogDao logDao = new ActivityLogDao();

    public OperationResult addMovie(int userId, String title, String genre, int duration, String rating, double basePrice) {
        double price = MoneyUtil.round2(basePrice);
        if (price <= 0 || duration <= 0) {
            return OperationResult.fail("Duration and base price must be positive.");
        }
        String sql = "INSERT INTO movies (title, genre, duration_minutes, rating, base_price, status) VALUES (?, ?, ?, ?, ?, 'NOW_SHOWING')";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, title);
            ps.setString(2, genre);
            ps.setInt(3, duration);
            ps.setString(4, rating.toUpperCase());
            ps.setDouble(5, price);
            ps.executeUpdate();
            int id = DatabaseConnection.lastInsertId(conn);
            logDao.logAction(conn, userId, "MOVIE_ADDED",
                    String.format("Added movie #%d '%s' (%s, %d mins, P%.2f)", id, title, rating.toUpperCase(), duration, price));
            return OperationResult.ok("Movie '" + title + "' added (ID #" + id + ").", id);
        } catch (SQLException e) {
            return OperationResult.fail("Could not add movie (title may already exist): " + e.getMessage());
        }
    }

    public OperationResult updateMoviePriceAndStatus(int userId, int movieId, double newPrice, String newStatus) {
        double price = MoneyUtil.round2(newPrice);
        String status = newStatus.toUpperCase();
        if (price <= 0 || (!status.equals("NOW_SHOWING") && !status.equals("ARCHIVED"))) {
            return OperationResult.fail("Invalid price or status.");
        }
        Movie existing = findById(movieId);
        if (existing == null) {
            return OperationResult.fail("Movie ID #" + movieId + " not found.");
        }
        String sql = "UPDATE movies SET base_price = ?, status = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, price);
            ps.setString(2, status);
            ps.setInt(3, movieId);
            if (ps.executeUpdate() > 0) {
                logDao.logAction(conn, userId, "MOVIE_UPDATED",
                        String.format("Updated Movie #%d '%s' price to P%.2f and status to %s",
                                movieId, existing.title(), price, status));
                return OperationResult.ok("Movie #" + movieId + " updated successfully.", movieId);
            }
        } catch (SQLException e) {
            return OperationResult.fail("Database error updating movie: " + e.getMessage());
        }
        return OperationResult.fail("Failed to update movie.");
    }

    public List<Movie> getAllMovies() {
        return query(SELECT_MOVIES + "ORDER BY id");
    }

    public List<Movie> getActiveMovies() {
        return query(SELECT_MOVIES + "WHERE status = 'NOW_SHOWING' ORDER BY id");
    }

    public Movie findById(int id) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_MOVIES + "WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            System.err.println("Error finding movie: " + e.getMessage());
        }
        return null;
    }

    private List<Movie> query(String sql) {
        List<Movie> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            System.err.println("Error fetching movies: " + e.getMessage());
        }
        return list;
    }

    private Movie mapRow(ResultSet rs) throws SQLException {
        return new Movie(
                rs.getInt("id"),
                rs.getString("title"),
                rs.getString("genre"),
                rs.getInt("duration_minutes"),
                rs.getString("rating"),
                rs.getDouble("base_price"),
                rs.getString("status")
        );
    }
}