package com.example.moncabinet;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

// Le tableau de bord du secretaire : seul l'ADMIN y entre, et c'est lui qui fabrique
// l'agenda que les patients voient.
public class AdminDashboardActivity extends AppCompatActivity {

    private CabinetDbHelper db;
    private ListView listRdv;
    private TextView txtStats;
    private final List<String> joursIso = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        // Controle du role : l'ecran refuse de s'afficher si on l'appelle sans etre ADMIN.
        String role = getIntent().getStringExtra("user_role");
        if (!Role.ADMIN.name().equals(role)) {
            Toast.makeText(this, "Accès réservé au secrétariat.", Toast.LENGTH_SHORT).show();
            logout();
            return;
        }

        db = new CabinetDbHelper(this);
        String nom = getIntent().getStringExtra("user_name");
        TextView titre = findViewById(R.id.txtAdminTitre);
        titre.setText("Secrétariat · " + (nom == null ? "cabinet" : nom));
        txtStats = findViewById(R.id.txtStats);
        listRdv = findViewById(R.id.listRdvAdmin);

        configurerJour();

        Button btnGenerer = findViewById(R.id.btnGenererSemaine);
        btnGenerer.setOnClickListener(v -> {
            int cres = db.genererSemaine();
            txtStats.setText(db.statistiques());
            // Zero n'est pas une panne : les creneaux existent deja, l'insertion est ignoree
            // pour ne jamais effacer un rendez-vous pris. Le message doit le dire.
            Toast.makeText(this, cres > 0
                            ? cres + " créneau(x) ajouté(s) à l'agenda."
                            : "Rien à ajouter : les 6 prochains jours sont déjà dans l'agenda.",
                    Toast.LENGTH_LONG).show();
            chargerJour();
        });

        Button btnPatients = findViewById(R.id.btnPatients);
        btnPatients.setOnClickListener(v -> afficherPatients());

        Button btnLogout = findViewById(R.id.btnAdminLogout);
        btnLogout.setOnClickListener(v -> logout());
    }

    // Le secretaire change de jour : la ListView se recharge, pas l'activite.
    private void configurerJour() {
        List<String> libelles = new ArrayList<>();
        for (String jour : db.joursOuvres()) {
            joursIso.add(jour);
            libelles.add(CabinetDbHelper.libelleJour(jour));
        }

        Spinner spinner = findViewById(R.id.spinnerJourAdmin);
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, libelles));
        spinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                chargerJour();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
    }

    private void chargerJour() {
        Spinner spinner = findViewById(R.id.spinnerJourAdmin);
        int index = spinner.getSelectedItemPosition();
        String jour = joursIso.get(index < 0 ? 0 : index);
        List<RendezVous> rdvs = db.rendezVousDuJour(jour);
        listRdv.setAdapter(new RdvAdapter(this, rdvs, true));
        txtStats.setText(db.statistiques() + " · " + CabinetDbHelper.libelleJour(jour) + " : "
                + rdvs.size() + " RDV");

        listRdv.setOnItemClickListener((parent, view, position, id) ->
                proposerAction((RendezVous) parent.getItemAtPosition(position)));
    }

    private void proposerAction(RendezVous rdv) {
        String[] actions = {"Annuler ce rendez-vous", "Fermer (ou rouvrir) le créneau", "Appeler le patient"};
        // setMessage() et setItems() se disputent la meme zone du dialogue : la liste
        // n'apparaitrait pas. Les informations du RDV vont donc dans le titre.
        new AlertDialog.Builder(this)
                .setTitle(rdv.getHeure() + " · " + rdv.getPatient() + "\n"
                        + rdv.getMotif() + " · " + rdv.getTelephone())
                .setItems(actions, (dialog, which) -> {
                    if (which == 0) {
                        db.annulerRendezVous(rdv.getId(), 0);
                        chargerJour();
                        Toast.makeText(this, "Rendez-vous annulé.", Toast.LENGTH_SHORT).show();
                    } else if (which == 1) {
                        db.basculerStatutCreneau(rdv.getCreneauId());
                        chargerJour();
                    } else {
                        startActivity(new Intent(Intent.ACTION_DIAL,
                                Uri.parse("tel:" + rdv.getTelephone())));
                    }
                })
                .show();
    }

    // Reutilisation de l'UserAdapter (BaseAdapter) dans le dialogue.
    private void afficherPatients() {
        final List<UserProfile> patients = db.getAllUsers();
        new AlertDialog.Builder(this)
                .setTitle(patients.size() + " compte(s) sur cet appareil")
                .setAdapter(new UserAdapter(this, patients), null)
                .setPositiveButton("Fermer", null)
                .show();
    }

    private void logout() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
