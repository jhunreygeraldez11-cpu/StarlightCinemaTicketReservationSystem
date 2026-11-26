package com.scc;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.DatabaseInitializer;
import com.scc.dao.MovieDao;
import com.scc.dao.ScreeningDao;
import com.scc.dao.TicketSaleDao;
import com.scc.dao.UserDao;
import com.scc.ui.Authentication;
import com.scc.ui.CinemaActions;
import com.scc.util.InputUtil;

import java.util.NoSuchElementException;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        DatabaseInitializer.initializeDatabase();

        InputUtil in = new InputUtil(new Scanner(System.in));
        UserDao userDao = new UserDao();
        ActivityLogDao logDao = new ActivityLogDao();
        CinemaActions actions = new CinemaActions(
                in,
                userDao,
                new MovieDao(),
                new ScreeningDao(),
                new TicketSaleDao()
        );

        try {
            new Authentication(in, userDao, logDao, actions).start();
        } catch (NoSuchElementException e) {
            System.out.println("\nInput stream closed. Exiting system.");
        }
    }
}