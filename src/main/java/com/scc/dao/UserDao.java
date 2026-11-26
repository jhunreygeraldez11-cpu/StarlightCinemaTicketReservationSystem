package com.scc.dao;

import com.scc.model.LoginResult;
import com.scc.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class UserDao {
    private static final String USER_COLUMNS = "SELECT id, username, password, roles, status FROM users ";
    private final ActivityLogDao logDao = new ActivityLogDao();

    public LoginResult authenticate(String username, String password) {
        User user = findByUsername(username);
        if (user == null) {
            return new LoginResult(LoginResult.Outcome.INVALID_CREDENTIALS, null);
        }
        if (!user.password().equals(password)) {
            logDao.logAction(user.id(), "LOGIN_FAILED",
                    "Failed login attempt (wrong password) for user " + user.username() + ".");
            return new LoginResult(LoginResult.Outcome.INVALID_CREDENTIALS, null);
        }
        if (!"APPROVED".equalsIgnoreCase(user.status())) {
            logDao.logAction(user.id(), "LOGIN_BLOCKED",
                    "Blocked login for user " + user.username() + " - status is " + user.status() + ".");
            return new LoginResult(LoginResult.Outcome.NOT_APPROVED, user);
        }
        logDao.logAction(user.id(), "USER_LOGIN",
                "User " + user.username() + " (ID: " + user.id() + ") logged in.");
        return new LoginResult(LoginResult.Outcome.SUCCESS, user);
    }

    public int registerUser(String username, String password, String role) {
        String normalizedRole = role.toUpperCase();
        String sql = "INSERT INTO users (username, password, roles, status) VALUES (?, ?, ?, 'PENDING')";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username);
            pstmt.setString(2, password);
            pstmt.setString(3, normalizedRole);
            pstmt.executeUpdate();
            int id = DatabaseConnection.lastInsertId(conn);
            logDao.logAction(conn, id, "USER_REGISTERED",
                    "User " + username + " registered as " + normalizedRole + " (PENDING approval).");
            return id;
        } catch (SQLException e) {
            System.err.println("Registration failed: " + e.getMessage());
            return -1;
        }
    }

    public boolean addUser(int adminId, String username, String password, String role, String status) {
        String sql = "INSERT INTO users (username, password, roles, status) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, password);
            ps.setString(3, role.toUpperCase());
            ps.setString(4, status.toUpperCase());
            if (ps.executeUpdate() > 0) {
                logDao.logAction(conn, adminId, "USER_CREATED",
                        "Admin ID " + adminId + " created user " + username + " (" + role.toUpperCase() + ").");
                return true;
            }
        } catch (SQLException e) {
            System.err.println("Error adding user: " + e.getMessage());
        }
        return false;
    }

    public boolean approveUser(int adminUserId, int targetUserId) {
        String sql = "UPDATE users SET status = 'APPROVED' WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, targetUserId);
            if (pstmt.executeUpdate() > 0) {
                logDao.logAction(conn, adminUserId, "USER_APPROVED",
                        String.format("Admin ID %d approved account for User ID %d", adminUserId, targetUserId));
                return true;
            }
        } catch (SQLException e) {
            System.err.println("Error approving user: " + e.getMessage());
        }
        return false;
    }

    public boolean updateUserRoleAndStatus(int adminUserId, int targetUserId, String newRole, String newStatus) {
        String sql = "UPDATE users SET roles = ?, status = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newRole.toUpperCase());
            pstmt.setString(2, newStatus.toUpperCase());
            pstmt.setInt(3, targetUserId);
            if (pstmt.executeUpdate() > 0) {
                logDao.logAction(conn, adminUserId, "USER_UPDATED",
                        String.format("Admin ID %d updated User %d role to %s and status to %s",
                                adminUserId, targetUserId, newRole.toUpperCase(), newStatus.toUpperCase()));
                return true;
            }
        } catch (SQLException e) {
            System.err.println("Database error during update: " + e.getMessage());
        }
        return false;
    }

    public boolean deleteUser(int adminId, int targetUserId, String username) {
        String sql = "DELETE FROM users WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, targetUserId);
            if (ps.executeUpdate() > 0) {
                logDao.logAction(conn, adminId, "USER_DELETED",
                        "Admin ID " + adminId + " deleted user " + username + " (ID " + targetUserId + ").");
                return true;
            }
        } catch (SQLException e) {
            System.err.println("Error deleting user: " + e.getMessage());
        }
        return false;
    }

    public boolean changePassword(int userId, String newPassword) {
        String sql = "UPDATE users SET password = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newPassword);
            ps.setInt(2, userId);
            if (ps.executeUpdate() > 0) {
                logDao.logAction(conn, userId, "PASSWORD_CHANGED", "User ID " + userId + " updated their password.");
                return true;
            }
        } catch (SQLException e) {
            System.err.println("Error changing password: " + e.getMessage());
        }
        return false;
    }

    public List<User> getAllUsers() {
        return query(USER_COLUMNS + "ORDER BY id");
    }

    public List<User> getPendingUsers() {
        return query(USER_COLUMNS + "WHERE status = 'PENDING' ORDER BY id");
    }

    public User findById(int id) {
        return findOne(USER_COLUMNS + "WHERE id = ?", id, null);
    }

    public User findByUsername(String username) {
        return findOne(USER_COLUMNS + "WHERE username = ?", 0, username);
    }

    public boolean usernameExists(String username) {
        return findByUsername(username) != null;
    }

    private User findOne(String sql, int id, String username) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (username != null) {
                ps.setString(1, username);
            } else {
                ps.setInt(1, id);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            System.err.println("Error finding user: " + e.getMessage());
        }
        return null;
    }

    private List<User> query(String sql) {
        List<User> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving users: " + e.getMessage());
        }
        return list;
    }

    private User mapRow(ResultSet rs) throws SQLException {
        return new User(
                rs.getInt("id"),
                rs.getString("username"),
                rs.getString("password"),
                rs.getString("roles"),
                rs.getString("status")
        );
    }
}