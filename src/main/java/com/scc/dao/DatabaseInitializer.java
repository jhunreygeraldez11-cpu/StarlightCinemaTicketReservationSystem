package com.scc.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class DatabaseInitializer {

    private static final String SQL_USERS = """
            CREATE TABLE IF NOT EXISTS users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                username TEXT NOT NULL UNIQUE,
                password TEXT NOT NULL,
                roles TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'PENDING'
            );
            """;

    private static final String SQL_ACTIVITY_LOGS = """
            CREATE TABLE IF NOT EXISTS activity_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id INTEGER NOT NULL,
                action_type TEXT NOT NULL,
                description TEXT NOT NULL,
                timestamp TEXT NOT NULL DEFAULT (datetime('now','localtime')),
                FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
            );
            """;

    private static final String SQL_MOVIES = """
            CREATE TABLE IF NOT EXISTS movies (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL UNIQUE,
                genre TEXT NOT NULL,
                duration_minutes INTEGER NOT NULL CHECK (duration_minutes > 0),
                rating TEXT NOT NULL,
                base_price REAL NOT NULL CHECK (base_price > 0),
                status TEXT NOT NULL DEFAULT 'NOW_SHOWING' CHECK (status IN ('NOW_SHOWING','ARCHIVED'))
            );
            """;

    private static final String SQL_SCREENINGS = """
            CREATE TABLE IF NOT EXISTS screenings (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                movie_id INTEGER NOT NULL,
                cinema_hall TEXT NOT NULL,
                showtime TEXT NOT NULL,
                total_seats INTEGER NOT NULL CHECK (total_seats > 0),
                available_seats INTEGER NOT NULL CHECK (available_seats >= 0 AND available_seats <= total_seats),
                ticket_price REAL NOT NULL CHECK (ticket_price > 0),
                status TEXT NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','CLOSED')),
                FOREIGN KEY (movie_id) REFERENCES movies(id) ON DELETE RESTRICT
            );
            """;

    private static final String SQL_TICKET_SALES = """
            CREATE TABLE IF NOT EXISTS ticket_sales (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                cashier_id INTEGER NOT NULL,
                customer_id INTEGER,
                screening_id INTEGER NOT NULL,
                quantity INTEGER NOT NULL CHECK (quantity > 0),
                unit_price REAL NOT NULL CHECK (unit_price > 0),
                total_amount REAL NOT NULL CHECK (total_amount > 0),
                status TEXT NOT NULL DEFAULT 'CONFIRMED' CHECK (status IN ('CONFIRMED','CANCELLED')),
                created_at TEXT NOT NULL DEFAULT (datetime('now','localtime')),
                FOREIGN KEY (cashier_id) REFERENCES users(id) ON DELETE RESTRICT,
                FOREIGN KEY (customer_id) REFERENCES users(id) ON DELETE SET NULL,
                FOREIGN KEY (screening_id) REFERENCES screenings(id) ON DELETE RESTRICT
            );
            """;

    public static void initializeDatabase() {
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement()) {

            stmt.execute(SQL_USERS);
            stmt.execute(SQL_ACTIVITY_LOGS);
            repairLegacySchema(stmt);
            stmt.execute(SQL_MOVIES);
            stmt.execute(SQL_SCREENINGS);
            stmt.execute(SQL_TICKET_SALES);

            seedDefaultAdmin(conn);
            seedMoviesAndScreenings(conn);

            System.out.println("[DatabaseInitializer] -> Database schema verified successfully!");
            System.out.println("[DatabaseInitializer] -> Database file: " + DatabaseConnection.databasePath());
        } catch (SQLException e) {
            System.err.println("[DatabaseInitializer] -> Error initializing schema: " + e.getMessage());
        }
    }

    private static void repairLegacySchema(Statement stmt) throws SQLException {
        List<String> userCols = columnsOf(stmt, "users");
        if (!userCols.isEmpty() && userCols.contains("role") && !userCols.contains("roles")) {
            System.out.println("[DatabaseInitializer] -> Renaming users.role to users.roles.");
            stmt.execute("ALTER TABLE users RENAME COLUMN role TO roles");
        }

        List<String> movieCols = columnsOf(stmt, "movies");
        if (!movieCols.isEmpty() && (!movieCols.contains("id") || !movieCols.contains("base_price") || !movieCols.contains("status"))) {
            System.out.println("[DatabaseInitializer] -> Legacy movies table detected. Rebuilding domain tables...");
            stmt.execute("PRAGMA foreign_keys = OFF");
            stmt.execute("DROP TABLE IF EXISTS ticket_sales");
            stmt.execute("DROP TABLE IF EXISTS screenings");
            stmt.execute("DROP TABLE IF EXISTS movies");
            stmt.execute("PRAGMA foreign_keys = ON");
        }
    }

    private static List<String> columnsOf(Statement stmt, String table) throws SQLException {
        List<String> cols = new ArrayList<>();
        try (ResultSet rs = stmt.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                cols.add(rs.getString("name").toLowerCase());
            }
        }
        return cols;
    }

    private static void seedDefaultAdmin(Connection conn) throws SQLException {
        String check = "SELECT COUNT(*) FROM users WHERE username = ?";
        String insert = "INSERT INTO users (username, password, roles, status) VALUES (?, ?, 'ADMIN', 'APPROVED')";
        try (PreparedStatement ps = conn.prepareStatement(check)) {
            ps.setString(1, "admin");
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return;
                }
            }
        }
        try (PreparedStatement ps = conn.prepareStatement(insert)) {
            ps.setString(1, "admin");
            ps.setString(2, "admin123");
            ps.executeUpdate();
            System.out.println("[DatabaseInitializer] -> Default admin created (admin / admin123).");
        }
    }

    private static void seedMoviesAndScreenings(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM movies")) {
            if (rs.next() && rs.getInt(1) > 0) {
                return;
            }
        }

        String insertMovie = "INSERT INTO movies (title, genre, duration_minutes, rating, base_price, status) VALUES (?, ?, ?, ?, ?, 'NOW_SHOWING')";
        Object[][] movies = {
                {"Dune: Part Two", "Sci-Fi / Adventure", 166, "PG-13", 380.00},
                {"Inside Out 2", "Animation / Family", 96, "G", 320.00},
                {"Deadpool & Wolverine", "Action / Comedy", 128, "R-16", 400.00}
        };

        try (PreparedStatement ps = conn.prepareStatement(insertMovie)) {
            for (Object[] m : movies) {
                ps.setString(1, (String) m[0]);
                ps.setString(2, (String) m[1]);
                ps.setInt(3, (Integer) m[2]);
                ps.setString(4, (String) m[3]);
                ps.setDouble(5, (Double) m[4]);
                ps.executeUpdate();
            }
        }

        String insertScreening = "INSERT INTO screenings (movie_id, cinema_hall, showtime, total_seats, available_seats, ticket_price, status) VALUES (?, ?, ?, ?, ?, ?, 'OPEN')";
        Object[][] screenings = {
                {1, "Cinema 1 (IMAX)", "2026-11-26 14:30", 80, 80, 450.00},
                {1, "Cinema 2 (Regular)", "2026-11-26 19:00", 60, 60, 380.00},
                {2, "Cinema 3 (Regular)", "2026-11-26 13:00", 60, 60, 320.00},
                {3, "Cinema 1 (IMAX)", "2026-11-26 21:30", 80, 80, 470.00}
        };

        try (PreparedStatement ps = conn.prepareStatement(insertScreening)) {
            for (Object[] s : screenings) {
                ps.setInt(1, (Integer) s[0]);
                ps.setString(2, (String) s[1]);
                ps.setString(3, (String) s[2]);
                ps.setInt(4, (Integer) s[3]);
                ps.setInt(5, (Integer) s[4]);
                ps.setDouble(6, (Double) s[5]);
                ps.executeUpdate();
            }
        }
        System.out.println("[DatabaseInitializer] -> Starter movies and screening schedules seeded.");
    }
}