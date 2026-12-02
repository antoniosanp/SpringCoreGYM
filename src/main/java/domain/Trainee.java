package domain;

import java.time.LocalDate;

public class Trainee extends User {
    private LocalDate birthDate;
    private String address;

    public Trainee() {
    }

    public Trainee(Long id, String firstName, String lastName, String userName, String password, Boolean isActive, LocalDate birthDate, String address) {
        super(id, firstName, lastName, userName, password, isActive);
        this.birthDate = birthDate;
        this.address = address;
    }

    // setters & getters
    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    @Override
    public String toString() {
        return "Trainee{" +
                "id=" + getId() +
                ", firstName='" + getFirstName() + '\'' +
                ", lastName='" + getLastName() + '\'' +
                ", userName='" + getUserName() + '\'' +
                ", isActive=" + getActive() +
                ", birthDate=" + birthDate +
                ", address='" + address + '\'' +
                '}';
    }
}
