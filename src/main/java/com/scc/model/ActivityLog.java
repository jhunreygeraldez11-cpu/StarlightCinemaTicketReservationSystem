package com.scc.model;

public record ActivityLog(
        int id,
        int userId,
        String username,
        String actionType,
        String description,
        String timestamp
) {
    @Override
    public String toString() {
        return String.format("[%s] User '%s' (ID: %d) -> %s: %s", timestamp, username, userId, actionType, description);
    }
}