package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.UserDao;
import com.scc.model.LoginResult;
import com.scc.model.User;
import com.scc.util.InputUtil;
import com.scc.util.Roles;

import java.util.List;

public class Authentication {
    private final InputUtil in;
    private final UserDao userDao;
    private final ActivityLogDao logDao;
    private final CinemaActions actions;

    public Authentication(InputUtil in, UserDao userDao, ActivityLogDao logDao, CinemaActions actions) {
        this.in = in;
        this.userDao = userDao;
        this.logDao = logDao;
        this.actions = actions;
    }

    public void start() {
        boolean running = true;
        while (running) {
            System.out.println("\n==========================================");
            System.out.println("Starlight Cinema Ticket Reservation System");
            System.out.println("==========================================");
            System.out.println("1. Login");
            System.out.println("2. Register");
            System.out.println("3. Exit");

            switch (in.readInt("Select an Option: ")) {
                case 1 -> handleLogin();
                case 2 -> handleRegister();
                case 3 -> {
                    System.out.println("Exiting Program. THANK YOU FOR USING THE SYSTEM!");
                    running = false;
                }
                default -> System.out.println("Invalid option! Please choose 1, 2, or 3.");
            }
        }
    }

    private void handleLogin() {
        System.out.println("\n--- LOGIN ---");
        String username = in.readLine("Enter Username: ");
        String password = in.readLine("Enter Password: ");

        LoginResult result = userDao.authenticate(username, password);
        switch (result.outcome()) {
            case INVALID_CREDENTIALS -> System.out.println("ERROR: Invalid username or password.");
            case NOT_APPROVED -> System.out.println("ACCESS DENIED: Your account status is "
                    + result.user().status() + ". Please wait for Admin approval.");
            case SUCCESS -> routeUser(result.user());
        }
    }

    private void routeUser(User user) {
        System.out.println(" > Welcome, " + user.username() + " | ROLE: " + user.roles());

        switch (Roles.normalize(user.roles())) {
            case Roles.ADMIN -> new AdminMenu(userDao, logDao, in, actions).display(user);
            case Roles.MANAGER -> new ManagerMenu(in, actions).display(user);
            case Roles.CASHIER -> new CashierMenu(in, actions).display(user);
            case Roles.CUSTOMER -> new CustomerMenu(userDao, in, actions).display(user);
            default -> {
                System.out.println("ERROR: Unrecognized role.");
                return;
            }
        }

        logDao.logAction(user.id(), "USER_LOGOUT",
                String.format("User %s (ID: %d) logged out.", user.username(), user.id()));
    }

    private void handleRegister() {
        System.out.println("\n--- REGISTER ACCOUNT ---");
        String username = in.readUsername("Enter new Username (blank to cancel): ");
        if (username == null) {
            System.out.println("Registration cancelled.");
            return;
        }
        if (userDao.usernameExists(username)) {
            System.out.println("ERROR: Username '" + username + "' is already taken.");
            return;
        }
        String password = in.readPassword("Enter new Password (blank to cancel): ");
        if (password == null) {
            System.out.println("Registration cancelled.");
            return;
        }

        List<String> roles = Roles.SELF_REGISTRATION;
        System.out.println("Select Role:");
        for (int i = 0; i < roles.size(); i++) {
            System.out.println((i + 1) + ". " + roles.get(i));
        }
        System.out.println("0. Cancel");

        int choice = in.readIntInRange("Choose role: ", 0, roles.size());
        if (choice == 0) {
            System.out.println("Registration cancelled.");
            return;
        }

        if (userDao.registerUser(username, password, roles.get(choice - 1)) > 0) {
            System.out.println("SUCCESSFUL REGISTRATION! Account status is PENDING until approved by Admin.");
        } else {
            System.out.println("Registration failed. Please try again.");
        }
    }
}