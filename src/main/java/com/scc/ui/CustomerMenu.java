package com.scc.ui;

import com.scc.dao.UserDao;
import com.scc.model.User;
import com.scc.util.InputUtil;

public class CustomerMenu {
    private final UserDao userDao;
    private final InputUtil in;
    private final CinemaActions actions;

    public CustomerMenu(UserDao userDao, InputUtil in, CinemaActions actions) {
        this.userDao = userDao;
        this.in = in;
        this.actions = actions;
    }

    public void display(User customer) {
        while (true) {
            System.out.println("\n========================================");
            System.out.println("          CUSTOMER PORTAL MENU          ");
            System.out.println("========================================");
            System.out.println("1. View Now Showing Movies");
            System.out.println("2. View Open Screening Schedules");
            System.out.println("3. View My Ticket Bookings");
            System.out.println("4. View Loyalty Points");
            System.out.println("5. Change Password");
            System.out.println("0. Logout");

            switch (in.readInt("Select an Option (0-5): ")) {
                case 1 -> actions.viewAllMovies();
                case 2 -> actions.viewOpenScreenings();
                case 3 -> actions.viewCustomerBookings(customer);
                case 4 -> actions.viewCustomerLoyaltyPoints(customer);
                case 5 -> changePassword(customer);
                case 0 -> {
                    System.out.println("Logging out from Customer menu...");
                    return;
                }
                default -> System.out.println("Invalid option! Please choose between 0 and 5.");
            }
        }
    }

    private void changePassword(User customer) {
        String current = in.readLine("Enter current password: ");
        User fresh = userDao.findById(customer.id());
        if (fresh == null || !fresh.password().equals(current)) {
            System.out.println("ERROR: Current password is incorrect.");
            return;
        }
        String next = in.readPassword("Enter new password (blank to cancel): ");
        if (next == null) return;

        if (userDao.changePassword(customer.id(), next)) {
            System.out.println("SUCCESS: Password updated.");
        } else {
            System.out.println("ERROR: Failed to update password.");
        }
    }
}