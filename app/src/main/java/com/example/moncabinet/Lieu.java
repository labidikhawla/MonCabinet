package com.example.moncabinet;

// Un lieu renvoye par l'API de geocodage : une adresse et ses coordonnees.
public class Lieu {

    private String nom;
    private String displayName;
    private double latitude;
    private double longitude;

    public Lieu(String nom, String displayName, double latitude, double longitude) {
        this.nom = nom;
        this.displayName = displayName;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getNom() {
        return nom;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    // Format attendu par OpenStreetMap dans ses URLs : latitude,longitude.
    public String getCoordonnees() {
        return latitude + "," + longitude;
    }
}
