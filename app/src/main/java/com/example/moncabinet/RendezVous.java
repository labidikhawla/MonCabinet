package com.example.moncabinet;

// Un rendez-vous tel que la secretaire le lit dans son tableau de bord :
// une reservation rattachee a un creneau et a un patient (jointure des trois tables).
public class RendezVous {

    private long id;
    private long creneauId;
    private long userId;
    private String jour;
    private String heure;
    private String patient;
    private String telephone;
    private String motif;
    private String etat;
    private String datePrise;

    public RendezVous(long id, long creneauId, long userId, String jour, String heure,
                      String patient, String telephone, String motif, String etat,
                      String datePrise) {
        this.id = id;
        this.creneauId = creneauId;
        this.userId = userId;
        this.jour = jour;
        this.heure = heure;
        this.patient = patient;
        this.telephone = telephone;
        this.motif = motif;
        this.etat = etat;
        this.datePrise = datePrise;
    }

    public long getId() {
        return id;
    }

    public long getCreneauId() {
        return creneauId;
    }

    public long getUserId() {
        return userId;
    }

    public String getJour() {
        return jour;
    }

    public String getHeure() {
        return heure;
    }

    public String getPatient() {
        return patient;
    }

    public String getTelephone() {
        return telephone;
    }

    public String getMotif() {
        return motif;
    }

    public String getEtat() {
        return etat;
    }

    public String getDatePrise() {
        return datePrise;
    }

    public boolean estConfirme() {
        return "CONFIRME".equals(etat);
    }
}
