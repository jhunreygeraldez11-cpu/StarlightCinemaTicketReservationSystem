package com.scc.ui;

import com.scc.model.User;
import com.scc.util.InputUtil;

public class CashierMenu {
    private final InputUtil in;
    private final CinemaActions actions;

    public CashierMenu(InputUtil in, CinemaActions actions) {
        this.in = in;
        this.actions = actions;
    }

    public void display(User currentCashier) {
        while (true) {
            System.out.println("\n========================================");
            System.out.println("        CASHIER DASHBOARD MENU          ");
            System.out.println("========================================");
            System.out.println("1. View Now Showing & Open Screenings");
            System.out.println("2. Process Ticket Sale");
            System.out.println("3. Cancel Ticket / Process Refund");
            System.out.println("4. View Today's Ticket Sales");
            System.out.println("0. Logout");

            switch (in.readInt("Select an Option (0-4): ")) {
                case 1 -> actions.viewOpenScreenings();
                case 2 -> actions.processTicketSale(currentCashier);
                case 3 -> actions.cancelTicketSale(currentCashier);
                case 4 -> actions.viewTodaySales();
                case 0 -> {
                    System.out.println("Logging out from Cashier menu...");
                    return;
                }
                default -> System.out.println("Invalid option! Please choose between 0 and 4.");
            }
        }
    }
}