package com.scc.ui;

import com.scc.model.User;
import com.scc.util.InputUtil;

public class ManagerMenu {
    private final InputUtil in;
    private final CinemaActions actions;

    public ManagerMenu(InputUtil in, CinemaActions actions) {
        this.in = in;
        this.actions = actions;
    }

    public void display(User manager) {
        while (true) {
            System.out.println("\n========================================");
            System.out.println("         CINEMA MANAGER MENU            ");
            System.out.println("========================================");
            System.out.println("1. View Movie Catalog");
            System.out.println("2. Add New Movie");
            System.out.println("3. Update Movie Price / Status");
            System.out.println("4. View All Screenings");
            System.out.println("5. Schedule New Screening");
            System.out.println("6. Open / Close Screening");
            System.out.println("7. View All Ticket Sales");
            System.out.println("0. Logout");

            switch (in.readInt("Select an Option (0-7): ")) {
                case 1 -> actions.viewAllMovies();
                case 2 -> actions.addMovie(manager);
                case 3 -> actions.updateMovie(manager);
                case 4 -> actions.viewAllScreenings();
                case 5 -> actions.scheduleScreening(manager);
                case 6 -> actions.toggleScreeningStatus(manager);
                case 7 -> actions.viewAllSales();
                case 0 -> {
                    System.out.println("Logging out from Manager menu...");
                    return;
                }
                default -> System.out.println("Invalid option! Please choose between 0 and 7.");
            }
        }
    }
}