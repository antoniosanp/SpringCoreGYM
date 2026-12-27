package antoniosanp.security;

public enum GymRole {
    TRAINEE,
    TRAINER,
    SERVICE;

    public String authority() {
        return "ROLE_" + name();
    }
}
