package rgs.service;

import rgs.model.User;

/** Remembers who is signed in. */
public class Session {

    private static User current;

    public static void login(User user) { current = user; }
    public static void logout() { current = null; }
    public static User current() { return current; }

    public static String username() {
        return current == null ? "unknown" : current.username();
    }

    public static boolean isAdmin() { return current != null && "ADMIN".equals(current.role()); }
    public static boolean isLecturer() { return current != null && "LECTURER".equals(current.role()); }
    public static boolean isStudent() { return current != null && "STUDENT".equals(current.role()); }
}