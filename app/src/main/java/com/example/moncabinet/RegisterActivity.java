package com.example.moncabinet;

import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

// Inscription d'un patient. Le role n'est jamais demande : il est force a USER,
// seul le compte secretaire cree par la base possede ADMIN.
public class RegisterActivity extends AppCompatActivity {

    private EditText etName, etEmail, etTelephone, etPassword;
    private Spinner spinnerWilaya;
    private CabinetDbHelper db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        db = new CabinetDbHelper(this);
        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etRegisterEmail);
        etTelephone = findViewById(R.id.etRegisterTelephone);
        etPassword = findViewById(R.id.etRegisterPassword);
        spinnerWilaya = findViewById(R.id.spinnerWilaya);
        Button btnRegister = findViewById(R.id.btnRegister);

        btnRegister.setOnClickListener(v -> register());
    }

    private void register() {
        String nom = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String telephone = etTelephone.getText().toString().trim();
        String motDePasse = etPassword.getText().toString();
        String wilaya = spinnerWilaya.getSelectedItem().toString();

        if (nom.length() < 3) {
            etName.setError("Saisis ton nom complet.");
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Adresse e-mail invalide.");
            return;
        }
        if (telephone.replaceAll("[^0-9]", "").length() < 8) {
            etTelephone.setError("Numéro de téléphone incomplet.");
            return;
        }
        if (motDePasse.length() < 8) {
            etPassword.setError("Utilise au moins 8 caractères.");
            return;
        }

        if (db.register(nom, email, telephone, motDePasse, wilaya)) {
            Toast.makeText(this, "Compte créé. Tu peux te connecter.", Toast.LENGTH_LONG).show();
            finish();
        } else {
            // La contrainte UNIQUE COLLATE NOCASE de la table users refuse le doublon.
            Toast.makeText(this, "Inscription impossible : e-mail déjà utilisé ?",
                    Toast.LENGTH_LONG).show();
        }
    }
}
