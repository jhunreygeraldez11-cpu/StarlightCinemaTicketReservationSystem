package com.scc.util;

import java.util.List;

public final class Roles {
    public static final String ADMIN = "ADMIN";
    public static final String MANAGER = "MANAGER";
    public static final String CASHIER = "CASHIER";
    public static final String CUSTOMER = "CUSTOMER";

    public static final List<String> ALL = List.of(ADMIN, MANAGER, CASHIER, CUSTOMER);
    public static final List<String> SELF_REGISTRATION = List.of(MANAGER, CASHIER, CUSTOMER);

    private Roles() {
    }

    public static String normalize(String role) {
        if (role == null) {
            return "";
        }
        String r = role.trim().toUpperCase().replace(' ', '_');
        return r.equals("USER") ? CUSTOMER : r;
    }
}