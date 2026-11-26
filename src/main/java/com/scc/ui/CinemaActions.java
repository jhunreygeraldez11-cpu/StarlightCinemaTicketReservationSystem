package com.scc.ui;

import com.scc.dao.MovieDao;
import com.scc.dao.ScreeningDao;
import com.scc.dao.TicketSaleDao;
import com.scc.dao.UserDao;
import com.scc.model.Movie;
import com.scc.model.OperationResult;
import com.scc.model.Screening;
import com.scc.model.TicketSale;
import com.scc.model.User;
import com.scc.util.ConsoleTable;
import com.scc.util.InputUtil;
import com.scc.util.MoneyUtil;
import com.scc.util.Roles;

import java.util.ArrayList;
import java.util.List;

public class CinemaActions {
    private final InputUtil in;
    private final UserDao userDao;
    private final MovieDao movieDao;
    private final ScreeningDao screeningDao;
    private final TicketSaleDao ticketSaleDao;

    public CinemaActions(InputUtil in, UserDao userDao, MovieDao movieDao,
                         ScreeningDao screeningDao, TicketSaleDao ticketSaleDao) {
        this.in = in;
        this.userDao = userDao;
        this.movieDao = movieDao;
        this.screeningDao = screeningDao;
        this.ticketSaleDao = ticketSaleDao;
    }

    public void viewAllMovies() {
        System.out.println("\n--- MOVIE CATALOG ---");
        List<Movie> movies = movieDao.getAllMovies();
        if (movies.isEmpty()) {
            System.out.println("No movies registered.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (Movie m : movies) {
            rows.add(new String[]{
                    String.valueOf(m.id()), m.title(), m.genre(),
                    m.durationMinutes() + " min", m.rating(),
                    MoneyUtil.peso(m.basePrice()), m.status()
            });
        }
        ConsoleTable.print(new String[]{"ID", "TITLE", "GENRE", "DURATION", "RATING", "BASE PRICE", "STATUS"}, rows);
    }

    public void viewOpenScreenings() {
        System.out.println("\n--- NOW SHOWING / OPEN SCREENINGS ---");
        printScreenings(screeningDao.getOpenScreenings());
    }

    public void viewAllScreenings() {
        System.out.println("\n--- ALL SCREENING SCHEDULES ---");
        printScreenings(screeningDao.getAllScreenings());
    }

    private void printScreenings(List<Screening> screenings) {
        if (screenings.isEmpty()) {
            System.out.println("No screenings found.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (Screening s : screenings) {
            rows.add(new String[]{
                    String.valueOf(s.id()), s.movieTitle(), s.cinemaHall(), s.showtime(),
                    s.availableSeats() + " / " + s.totalSeats(),
                    MoneyUtil.peso(s.ticketPrice()), s.status()
            });
        }
        ConsoleTable.print(new String[]{"ID", "MOVIE", "HALL", "SHOWTIME", "SEATS LEFT", "PRICE", "STATUS"}, rows);
    }

    public void addMovie(User manager) {
        System.out.println("\n--- ADD NEW MOVIE ---");
        String title = in.readRequired("Movie Title: ");
        String genre = in.readRequired("Genre: ");
        int duration = in.readPositiveInt("Duration (minutes): ");
        String rating = in.readRequired("MTRCB Rating (G / PG / PG-13 / R-16): ");
        double price = in.readPositiveDouble("Base Ticket Price (P): ");

        OperationResult res = movieDao.addMovie(manager.id(), title, genre, duration, rating, price);
        System.out.println(res.message());
    }

    public void updateMovie(User manager) {
        System.out.println("\n--- UPDATE MOVIE PRICE / STATUS ---");
        viewAllMovies();
        int movieId = in.readInt("Enter Movie ID to update (0 to cancel): ");
        if (movieId == 0) return;

        double newPrice = in.readPositiveDouble("New Base Price (P): ");
        System.out.println("Status: 1. NOW_SHOWING  2. ARCHIVED  0. Cancel");
        int choice = in.readIntInRange("Choose (0-2): ", 0, 2);
        if (choice == 0) return;

        String status = choice == 1 ? "NOW_SHOWING" : "ARCHIVED";
        System.out.println(movieDao.updateMoviePriceAndStatus(manager.id(), movieId, newPrice, status).message());
    }

    public void scheduleScreening(User manager) {
        System.out.println("\n--- SCHEDULE SCREENING ---");
        viewAllMovies();
        int movieId = in.readInt("Enter Movie ID (0 to cancel): ");
        if (movieId == 0) return;
        if (movieDao.findById(movieId) == null) {
            System.out.println("Movie ID #" + movieId + " not found.");
            return;
        }
        String hall = in.readRequired("Cinema Hall (e.g., Cinema 1 IMAX): ");
        String showtime = in.readRequired("Showtime (YYYY-MM-DD HH:MM): ");
        int seats = in.readPositiveInt("Total Seat Capacity: ");
        double price = in.readPositiveDouble("Ticket Price (P): ");

        System.out.println(screeningDao.scheduleScreening(manager.id(), movieId, hall, showtime, seats, price).message());
    }

    public void toggleScreeningStatus(User manager) {
        System.out.println("\n--- UPDATE SCREENING STATUS ---");
        viewAllScreenings();
        int screeningId = in.readInt("Enter Screening ID (0 to cancel): ");
        if (screeningId == 0) return;

        System.out.println("New Status: 1. OPEN  2. CLOSED  0. Cancel");
        int choice = in.readIntInRange("Choose (0-2): ", 0, 2);
        if (choice == 0) return;

        String status = choice == 1 ? "OPEN" : "CLOSED";
        System.out.println(screeningDao.updateScreeningStatus(manager.id(), screeningId, status).message());
    }

    public void processTicketSale(User cashier) {
        System.out.println("\n--- PROCESS TICKET SALE ---");
        List<Screening> open = screeningDao.getOpenScreenings();
        if (open.isEmpty()) {
            System.out.println("No open screenings available.");
            return;
        }
        printScreenings(open);

        int screeningId = in.readInt("Enter Screening ID (0 to cancel): ");
        if (screeningId == 0) return;

        Screening selected = screeningDao.findById(screeningId);
        if (selected == null || !"OPEN".equalsIgnoreCase(selected.status())) {
            System.out.println("Invalid or closed Screening ID.");
            return;
        }

        int qty = in.readPositiveInt("Number of Tickets: ");
        if (qty > selected.availableSeats()) {
            System.out.printf("Insufficient seats: only %d available.%n", selected.availableSeats());
            return;
        }

        Integer customerId = chooseCustomer();
        if (customerId != null && customerId == -1) return;

        double total = MoneyUtil.round2(selected.ticketPrice() * qty);
        System.out.printf("Summary: %d x %s (%s) @ P%.2f = P%.2f%n",
                qty, selected.movieTitle(), selected.cinemaHall(), selected.ticketPrice(), total);
        if (!in.confirm("Confirm ticket sale? (y/n): ")) {
            System.out.println("Transaction cancelled.");
            return;
        }

        OperationResult res = ticketSaleDao.processTicketSale(cashier.id(), customerId, screeningId, qty);
        System.out.println(res.message());
    }

    private Integer chooseCustomer() {
        while (true) {
            String username = in.readLine("Customer username for loyalty points (blank = walk-in, 0 = cancel): ");
            if (username.isEmpty()) return null;
            if (username.equals("0")) return -1;

            User customer = userDao.findByUsername(username);
            if (customer == null || !Roles.CUSTOMER.equals(Roles.normalize(customer.roles()))
                    || !"APPROVED".equalsIgnoreCase(customer.status())) {
                System.out.println("No approved customer account named '" + username + "'. Try again.");
                continue;
            }
            return customer.id();
        }
    }

    public void cancelTicketSale(User cashier) {
        System.out.println("\n--- CANCEL / VOID TICKET ---");
        viewTodaySales();
        int ticketId = in.readInt("Enter Ticket ID to cancel (0 to cancel): ");
        if (ticketId == 0) return;

        String reason = in.readRequired("Reason for cancellation: ");
        if (!in.confirm("Confirm cancellation of Ticket #" + ticketId + "? (y/n): ")) {
            System.out.println("Operation aborted.");
            return;
        }
        System.out.println(ticketSaleDao.cancelTicketSale(cashier.id(), ticketId, reason).message());
    }

    public void viewTodaySales() {
        System.out.println("\n--- TODAY'S TICKET SALES ---");
        printSales(ticketSaleDao.getTodaySales(), true);
    }

    public void viewAllSales() {
        System.out.println("\n--- ALL TICKET SALES ---");
        printSales(ticketSaleDao.getAllSales(), true);
    }

    public void viewCustomerBookings(User customer) {
        System.out.println("\n--- MY TICKET BOOKINGS ---");
        printSales(ticketSaleDao.getSalesByCustomer(customer.id()), false);
    }

    public void viewCustomerLoyaltyPoints(User customer) {
        int points = ticketSaleDao.getLoyaltyPoints(customer.id());
        System.out.println("\n--- STARLIGHT REWARDS & LOYALTY POINTS ---");
        System.out.printf("Customer: %s%n", customer.username());
        System.out.printf("Points Earned: %d pts (1 pt per P%.0f spent on confirmed tickets)%n",
                points, TicketSaleDao.PESOS_PER_POINT);
    }

    private void printSales(List<TicketSale> sales, boolean showStaff) {
        if (sales.isEmpty()) {
            System.out.println("No ticket records found.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        double confirmedRevenue = 0;
        int confirmedTickets = 0;

        for (TicketSale t : sales) {
            if ("CONFIRMED".equalsIgnoreCase(t.status())) {
                confirmedRevenue += t.totalAmount();
                confirmedTickets += t.quantity();
            }
            if (showStaff) {
                rows.add(new String[]{
                        String.valueOf(t.id()), t.movieTitle(), t.cinemaHall(),
                        String.valueOf(t.quantity()), MoneyUtil.peso(t.totalAmount()),
                        t.status(), t.cashierName(),
                        t.customerName() == null ? "WALK-IN" : t.customerName(), t.createdAt()
                });
            } else {
                rows.add(new String[]{
                        String.valueOf(t.id()), t.movieTitle(), t.cinemaHall(), t.showtime(),
                        String.valueOf(t.quantity()), MoneyUtil.peso(t.totalAmount()),
                        t.status(), t.createdAt()
                });
            }
        }

        if (showStaff) {
            ConsoleTable.print(new String[]{"TICKET", "MOVIE", "HALL", "QTY", "TOTAL", "STATUS", "CASHIER", "CUSTOMER", "DATE"}, rows);
        } else {
            ConsoleTable.print(new String[]{"TICKET", "MOVIE", "HALL", "SHOWTIME", "QTY", "TOTAL", "STATUS", "DATE"}, rows);
        }
        System.out.printf("Summary: %d record(s) | Confirmed Tickets: %d | Confirmed Revenue: %s%n",
                sales.size(), confirmedTickets, MoneyUtil.peso(confirmedRevenue));
    }
}