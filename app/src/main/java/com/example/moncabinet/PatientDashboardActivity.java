package com.example.moncabinet;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.GridView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import java.util.ArrayList;
import java.util.List;

// Le tableau de bord du patient : il choisit un jour, puis un creneau, puis un motif.
public class PatientDashboardActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "theme_prefs";
    private static final String KEY_IS_DARK = "is_dark_mode";

    private CabinetDbHelper db;
    private TextView txtStatut;
    private GridView gridCreneaux;
    private final List<String> joursIso = new ArrayList<>();
    private String jourChoisi;
    private long userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // La preference de theme est lue AVANT setContentView : sinon l'ecran s'affiche
        // en clair puis clignote quand il repasse en sombre.
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        AppCompatDelegate.setDefaultNightMode(prefs.getBoolean(KEY_IS_DARK, false)
                ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_patient);

        String role = getIntent().getStringExtra("user_role");
        if (role == null) {
            Toast.makeText(this, "Session expirée : reconnecte-toi.", Toast.LENGTH_SHORT).show();
            logout();
            return;
        }

        userId = getIntent().getLongExtra("user_id", 0);
        String nom = getIntent().getStringExtra("user_name");
        TextView titre = findViewById(R.id.txtPatientTitre);
        titre.setText("Bonjour " + (nom == null ? "" : nom));

        db = new CabinetDbHelper(this);
        txtStatut = findViewById(R.id.txtStatut);
        gridCreneaux = findViewById(R.id.gridCreneaux);

        configurerJours();
        configurerCreneaux();

        Button btnMesRdv = findViewById(R.id.btnMesRdv);
        btnMesRdv.setOnClickListener(v -> {
            Intent intent = new Intent(this, MesRendezVousActivity.class);
            intent.putExtra("user_id", userId);
            intent.putExtra("user_role", role);
            startActivity(intent);
        });

        Button btnItineraire = findViewById(R.id.btnItineraire);
        btnItineraire.setOnClickListener(v -> chercherItineraire());

        Button btnJson = findViewById(R.id.btnJsonApi);
        btnJson.setOnClickListener(v -> {
            Intent intent = new Intent(this, WebViewActivity.class);
            intent.putExtra("url", AdresseService.urlReponseApi());
            startActivity(intent);
        });

        Button btnLogout = findViewById(R.id.btnPatientLogout);
        btnLogout.setOnClickListener(v -> logout());
    }

    // Premier GridView : les jours, avec un simple ArrayAdapter (un TextView par case).
    private void configurerJours() {
        joursIso.clear();
        List<String> libelles = new ArrayList<>();
        for (String jour : db.joursOuvres()) {
            joursIso.add(jour);
            libelles.add(CabinetDbHelper.libelleJour(jour));
        }

        GridView gridJours = findViewById(R.id.gridJours);
        // singleChoice : c'est l'etat "active" du case qui vert la journee choisie.
        gridJours.setChoiceMode(GridView.CHOICE_MODE_SINGLE);
        gridJours.setAdapter(new ArrayAdapter<>(this, R.layout.item_jour, libelles));
        gridJours.setOnItemClickListener((parent, view, position, id) -> {
            jourChoisi = joursIso.get(position);
            gridJours.setItemChecked(position, true);
            chargerCreneaux();
        });

        jourChoisi = db.aujourdhui();
        int indice = joursIso.indexOf(jourChoisi);
        if (indice < 0) {
            jourChoisi = joursIso.get(0);
            indice = 0;
        }
        gridJours.setItemChecked(indice, true);
        chargerCreneaux();
    }

    // Deuxieme GridView : les creneaux, avec le BaseAdapter sur mesure.
    private void configurerCreneaux() {
        gridCreneaux.setOnItemClickListener((parent, view, position, id) -> {
            Creneau creneau = (Creneau) parent.getItemAtPosition(position);
            demanderConfirmation(creneau);
        });
    }

    private void chargerCreneaux() {
        List<Creneau> creneaux = db.creneauxDuJour(jourChoisi, userId);
        gridCreneaux.setAdapter(new CreneauAdapter(this, creneaux));
        int libres = 0;
        for (Creneau c : creneaux) if (c.estLibre()) libres++;
        txtStatut.setText(CabinetDbHelper.libelleJour(jourChoisi) + " · " + libres
                + " créneau(x) encore libre(s). Choisis une case verte.");
    }

    private void demanderConfirmation(Creneau creneau) {
        View vue = getLayoutInflater().inflate(R.layout.dialog_reservation, null);
        Spinner spinnerMotif = vue.findViewById(R.id.spinnerMotif);

        new AlertDialog.Builder(this)
                .setTitle(CabinetDbHelper.libelleJour(creneau.getJour()) + " à " + creneau.getHeure())
                .setView(vue)
                .setPositiveButton(R.string.btn_confirmer, (dialog, which) ->
                        reserver(creneau, spinnerMotif.getSelectedItem().toString()))
                .setNegativeButton(R.string.btn_annuler_action, null)
                .show();
    }

    private void reserver(Creneau creneau, String motif) {
        if (db.reserver(creneau.getId(), userId, motif)) {
            txtStatut.setText("Réservé : " + CabinetDbHelper.libelleJour(creneau.getJour())
                    + " à " + creneau.getHeure() + " · " + motif);
            chargerCreneaux();
            Toast.makeText(this, R.string.statut_reservation_ok, Toast.LENGTH_SHORT).show();
        } else {
            // Cas reel : le creneau a ete pris entre l'affichage de la grille et le clic.
            txtStatut.setText(R.string.statut_pris);
            chargerCreneaux();
        }
    }

    // Appel reseau : obligatoire dans un Thread, sinon NetworkOnMainThreadException.
    private void chercherItineraire() {
        txtStatut.setText(R.string.statut_recherche);
        final String wilaya = db.wilayaDuPatient(userId);
        new Thread(() -> {
            String message;
            String url = null;
            try {
                Lieu depart = AdresseService.chercher(wilaya);
                // Nominatim demande au moins une seconde entre deux requetes.
                Thread.sleep(1100);
                Lieu arrivee = AdresseService.cabinet();
                double km = AdresseService.distanceKm(depart, arrivee);
                message = "Le cabinet est à " + AdresseService.distanceFormatee(km)
                        + " de " + depart.getNom() + " · itinéraire chargé.";
                url = AdresseService.urlItineraire(depart, arrivee);
            } catch (AdresseService.LieuIntrouvable e) {
                message = getString(R.string.statut_ville_inconnue);
            } catch (Exception e) {
                message = getString(R.string.statut_hors_ligne);
            }
            final String urlFinale = url;
            final String messageFinale = message;
            runOnUiThread(() -> {
                txtStatut.setText(messageFinale);
                if (urlFinale != null) {
                    Intent intent = new Intent(this, WebViewActivity.class);
                    intent.putExtra("url", urlFinale);
                    startActivity(intent);
                }
            });
        }).start();
    }

    private void logout() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
