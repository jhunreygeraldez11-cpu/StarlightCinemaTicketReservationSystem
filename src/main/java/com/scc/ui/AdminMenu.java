package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.UserDao;
import com.scc.model.ActivityLog;
import com.scc.model.User;
import com.scc.util.ConsoleTable;
import com.scc.util.InputUtil;
import com.scc.util.Roles;

import java.util.ArrayList;
import java.util.List;

public class AdminMenu {
    private final UserDao userDao;
    private final ActivityLogDao logDao;
    private final InputUtil in;
    private final CinemaActions actions;

    public AdminMenu(UserDao userDao, ActivityLogDao logDao, InputUtil in, CinemaActions actions) {
        this.userDao = userDao;
        this.logDao = logDao;
        this.in = in;
        this.actions = actions;
    }

    public void display(User currentAdmin) {
        while (true) {
            System.out.println("\n========================================");
            System.out.println("         ADMIN DASHBOARD MENU           ");
            System.out.println("========================================");
            System.out.println("1. View All Users");
            System.out.println("2. View Pending User Approvals");
            System.out.println("3. Approve Pending User");
            System.out.println("4. Add New User");
            System.out.println("5. Update User Role and Status");
            System.out.println("6. Delete User Account");
            System.out.println("7. View System Audit Logs");
            System.out.println("8. Cinema Sales & Screening Reports");
            System.out.println("0. Logout");

            switch (in.readInt("Select an Option (0-8): ")) {
                case 1 -> renderUsersTable(userDao.getAllUsers());
                case 2 -> renderUsersTable(userDao.getPendingUsers());
                case 3 -> approvePendingUser(currentAdmin);
                case 4 -> addNewUser(currentAdmin);
                case 5 -> showUpdateUserMenu(currentAdmin);
                case 6 -> deleteUser(currentAdmin);
                case 7 -> showAuditLogMenu();
                case 8 -> showCinemaReports();
                case 0 -> {
                    System.out.println("Logging out from Admin menu...");
                    return;
                }
                default -> System.out.println("Invalid option! Please choose between 0 and 8.");
            }
        }
    }

    private void approvePendingUser(User admin) {
        List<User> pending = userDao.getPendingUsers();
        if (pending.isEmpty()) {
            System.out.println("No pending accounts found.");
            return;
        }
        renderUsersTable(pending);
        int targetId = in.readInt("Enter Target User ID to approve (0 to cancel): ");
        if (targetId == 0) return;

        if (userDao.approveUser(admin.id(), targetId)) {
            System.out.println("SUCCESS: User ID #" + targetId + " is now APPROVED.");
        } else {
            System.out.println("ERROR: Could not approve User ID #" + targetId + ".");
        }
    }

    private void addNewUser(User admin) {
        String username = in.readUsername("Enter username (blank to cancel): ");
        if (username == null) return;
        if (userDao.usernameExists(username)) {
            System.out.println("ERROR: Username already exists.");
            return;
        }
        String password = in.readPassword("Enter password (blank to cancel): ");
        if (password == null) return;

        String role = chooseRole();
        if (role == null) return;

        if (userDao.addUser(admin.id(), username, password, role, "APPROVED")) {
            System.out.println("SUCCESS: User '" + username + "' created as " + role + ".");
        } else {
            System.out.println("ERROR: Failed to create user.");
        }
    }

    private void showUpdateUserMenu(User currentAdmin) {
        renderUsersTable(userDao.getAllUsers());
        int targetUserId = in.readInt("Enter Target User ID (0 to cancel): ");
        if (targetUserId == 0) return;

        if (targetUserId == currentAdmin.id()) {
            System.out.println("WARNING: Modifying the currently active admin account is restricted.");
            return;
        }
        if (userDao.findById(targetUserId) == null) {
            System.out.println("ERROR: User ID not found.");
            return;
        }

        String newRole = chooseRole();
        if (newRole == null) return;

        System.out.println("Statuses: 1. APPROVED  2. PENDING  3. DISABLED  0. Cancel");
        int sChoice = in.readIntInRange("Choose status (0-3): ", 0, 3);
        if (sChoice == 0) return;

        String newStatus = switch (sChoice) {
            case 1 -> "APPROVED";
            case 2 -> "PENDING";
            default -> "DISABLED";
        };

        if (userDao.updateUserRoleAndStatus(currentAdmin.id(), targetUserId, newRole, newStatus)) {
            System.out.println("SUCCESS: User role and status updated.");
        } else {
            System.out.println("ERROR: Failed to update user.");
        }
    }

    private void deleteUser(User admin) {
        renderUsersTable(userDao.getAllUsers());
        int targetId = in.readInt("Enter Target User ID to delete (0 to cancel): ");
        if (targetId == 0) return;
        if (targetId == admin.id()) {
            System.out.println("WARNING: Cannot delete your own active account.");
            return;
        }
        User target = userDao.findById(targetId);
        if (target == null) {
            System.out.println("ERROR: User not found.");
            return;
        }
        if (!in.confirm("Delete user '" + target.username() + "'? (y/n): ")) return;

        if (userDao.deleteUser(admin.id(), targetId, target.username())) {
            System.out.println("SUCCESS: User deleted.");
        } else {
            System.out.println("ERROR: Cannot delete user with linked transactions; set status to DISABLED instead.");
        }
    }

    private String chooseRole() {
        System.out.println("Roles:");
        for (int i = 0; i < Roles.ALL.size(); i++) {
            System.out.println((i + 1) + ". " + Roles.ALL.get(i));
        }
        System.out.println("0. Cancel");
        int choice = in.readIntInRange("Choose role: ", 0, Roles.ALL.size());
        return choice == 0 ? null : Roles.ALL.get(choice - 1);
    }

    private void renderUsersTable(List<User> users) {
        if (users.isEmpty()) {
            System.out.println("No users found.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (User u : users) {
            rows.add(new String[]{String.valueOf(u.id()), u.username(), u.roles(), u.status()});
        }
        ConsoleTable.print(new String[]{"ID", "USERNAME", "ROLE", "STATUS"}, rows);
    }

    private void showAuditLogMenu() {
        while (true) {
            System.out.println("\n========================================");
            System.out.println("         SYSTEM AUDIT LOG MENU          ");
            System.out.println("========================================");
            System.out.println("1. View All System Logs");
            System.out.println("2. Filter Logs by User ID");
            System.out.println("0. Return to Admin Menu");

            switch (in.readInt("Select an Option (0-2): ")) {
                case 1 -> renderLogTable(logDao.getAllLogs(), "ALL SYSTEM LOGS");
                case 2 -> {
                    int targetUserId = in.readInt("Enter User ID to filter (0 to cancel): ");
                    if (targetUserId != 0) {
                        renderLogTable(logDao.getLogsByUserId(targetUserId), "LOGS FOR USER ID: " + targetUserId);
                    }
                }
                case 0 -> { return; }
                default -> System.out.println("Invalid option! Please try again.");
            }
        }
    }

    private void renderLogTable(List<ActivityLog> logs, String title) {
        System.out.println("\n--- " + title + " ---");
        if (logs.isEmpty()) {
            System.out.println("No activity logs found.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (ActivityLog l : logs) {
            rows.add(new String[]{
                    String.valueOf(l.id()),
                    String.valueOf(l.userId()),
                    l.username(),
                    l.actionType(),
                    l.description(),
                    l.timestamp()
            });
        }
        ConsoleTable.print(new String[]{"ID", "USER ID", "USERNAME", "ACTION TYPE", "DESCRIPTION", "TIMESTAMP"}, rows);
    }

    private void showCinemaReports() {
        while (true) {
            System.out.println("\n--- CINEMA REPORTS ---");
            System.out.println("1. View Movie Catalog");
            System.out.println("2. View All Screenings");
            System.out.println("3. View All Ticket Sales");
            System.out.println("0. Back");
            switch (in.readInt("Select an Option (0-3): ")) {
                case 1 -> actions.viewAllMovies();
                case 2 -> actions.viewAllScreenings();
                case 3 -> actions.viewAllSales();
                case 0 -> { return; }
                default -> System.out.println("Invalid choice.");
            }
        }
    }
}