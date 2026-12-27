package antoniosanp.security;

public enum GymRole {
    TRAINEE,
    TRAINER;

    public String authority() {
        return "ROLE_" + name();
    }
}
