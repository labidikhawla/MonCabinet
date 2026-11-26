package com.example.moncabinet;

// Un compte de l'application : le secretaire comme les patients partagent la meme table.
public class UserProfile {

    private long id;
    private String fullName;
    private String email;
    private String telephone;
    private String wilaya;
    private Role role;

    public UserProfile(long id, String fullName, String email, String telephone,
                       String wilaya, Role role) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.telephone = telephone;
        this.wilaya = wilaya;
        this.role = role;
    }

    public long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getTelephone() {
        return telephone;
    }

    public String getWilaya() {
        return wilaya;
    }

    public Role getRole() {
        return role;
    }
}
