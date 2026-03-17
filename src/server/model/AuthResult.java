package server.model;

public class AuthResult {
    private final boolean success;
    private final String message;
    private final Uzytkownik user;
    private final String token;

    private AuthResult(boolean success, String message, Uzytkownik user, String token) {
        this.success = success;
        this.message = message;
        this.user = user;
        this.token = token;
    }

    public static AuthResult ok(Uzytkownik user, String token) {
        return new AuthResult(true, "OK", user, token);
    }

    public static AuthResult fail(String message) {
        return new AuthResult(false, message, null, null);
    }

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public Uzytkownik getUser() { return user; }
    public String getToken() { return token; }
}
