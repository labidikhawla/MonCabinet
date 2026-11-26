package com.example.moncabinet;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

// Le patient relit ses propres rendez-vous, annule, et peut appeler le cabinet.
public class MesRendezVousActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mes_rdv);

        final long userId = getIntent().getLongExtra("user_id", 0);
        final CabinetDbHelper db = new CabinetDbHelper(this);
        final ListView liste = findViewById(R.id.listMesRdv);
        TextView aide = findViewById(R.id.txtMesRdvAide);

        final List<RendezVous> rdvs = db.mesRendezVous(userId);
        liste.setAdapter(new RdvAdapter(this, rdvs, false));
        aide.setText(rdvs.isEmpty() ? getString(R.string.statut_vide)
                : rdvs.size() + " rendez-vous à venir · touche une ligne pour l'annuler");

        liste.setOnItemClickListener((parent, view, position, id) -> {
            RendezVous choisi = (RendezVous) parent.getItemAtPosition(position);
            new AlertDialog.Builder(this)
                    .setTitle(CabinetDbHelper.libelleJour(choisi.getJour()) + " à " + choisi.getHeure())
                    .setMessage(choisi.getMotif())
                    .setPositiveButton("Annuler ce rendez-vous", (dialog, which) -> {
                        db.annulerRendezVous(choisi.getId(), userId);
                        Toast.makeText(this, "Rendez-vous annulé.", Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .setNegativeButton("Appeler le cabinet", (dialog, which) -> {
                        Intent appel = new Intent(Intent.ACTION_DIAL,
                                Uri.parse("tel:" + AdresseService.TELEPHONE_CABINET));
                        startActivity(appel);
                    })
                    .show();
        });

        Button retour = findViewById(R.id.btnRetourPatient);
        retour.setOnClickListener(v -> finish());
    }
}
