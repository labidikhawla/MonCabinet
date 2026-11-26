package com.example.moncabinet;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Base64;

import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

// La base unique de l'application. Trois tables :
//   users       -> les comptes, les roles et la securite des mots de passe
//   creneaux    -> l'agenda du medecin, genere et ferme par le secretaire
//   rendez_vous -> les reservations des patients, rattachees a un creneau
public class CabinetDbHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "moncabinet.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE_USERS = "users";
    private static final int SALT_BYTES = 16;
    private static final int ITERATIONS = 120000;
    private static final int KEY_LENGTH = 256;

    // Les horaires reels de consultation du cabinet.
    private static final String[] MATIN = {"09:00", "09:30", "10:00", "10:30", "11:00", "11:30", "12:00"};
    private static final String[] APRES_MIDI = {"14:00", "14:30", "15:00", "15:30", "16:00", "16:30", "17:00"};

    public CabinetDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE users (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "full_name TEXT NOT NULL, " +
                "email TEXT NOT NULL COLLATE NOCASE UNIQUE, " +
                "telephone TEXT NOT NULL, " +
                "password_hash TEXT NOT NULL, " +
                "salt TEXT NOT NULL, " +
                "wilaya TEXT NOT NULL DEFAULT 'Sidi Bouzid', " +
                "role TEXT NOT NULL CHECK (role IN ('ADMIN', 'USER')))");

        // L'agenda : un couple (jour, heure) ne peut exister qu'une seule fois.
        db.execSQL("CREATE TABLE creneaux (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "jour TEXT NOT NULL, " +
                "heure TEXT NOT NULL, " +
                "statut TEXT NOT NULL DEFAULT 'LIBRE' CHECK (statut IN ('LIBRE', 'BLOQUE')), " +
                "UNIQUE (jour, heure))");

        // creneau_id UNIQUE : impossible de reserver deux fois la meme heure.
        // La contrainte est dans la base, pas dans l'interface : elle tient meme si
        // deux patients valident leur reservation au meme instant.
        db.execSQL("CREATE TABLE rendez_vous (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "creneau_id INTEGER NOT NULL UNIQUE REFERENCES creneaux(id) ON DELETE CASCADE, " +
                "user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, " +
                "motif TEXT NOT NULL, " +
                "etat TEXT NOT NULL DEFAULT 'CONFIRME' CHECK (etat IN ('CONFIRME', 'ANNULE')), " +
                "date_prise TEXT NOT NULL DEFAULT (datetime('now', 'localtime')))");

        insererCompte(db, "Khawla Labidi", "secretaire@cabinet.tn", "98 45 12 30",
                "Cabinet2026!", "Sidi Bouzid", Role.ADMIN);
        insererCompte(db, "Ahmed Ben Salah", "ahmed@gmail.com", "98 11 22 33",
                "Patient123!", "Sidi Bouzid", Role.USER);
        insererCompte(db, "Salma Trabelsi", "salma@gmail.com", "99 55 44 22",
                "Patient123!", "Kairouan", Role.USER);
        insererCompte(db, "Mehdi Kacem", "mehdi@gmail.com", "97 88 66 44",
                "Patient123!", "Sidi Bouzid", Role.USER);

        genererSemaine(db);
        severReservationDemo(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    }

    // ------------------------------------------------------------ Comptes

    private void insererCompte(SQLiteDatabase db, String nom, String email, String telephone,
                               String motDePasse, String wilaya, Role role) {
        try {
            String salt = createSalt();
            ContentValues values = new ContentValues();
            values.put("full_name", nom.trim());
            values.put("email", email.trim().toLowerCase());
            values.put("telephone", telephone.trim());
            values.put("password_hash", hashPassword(motDePasse, salt));
            values.put("salt", salt);
            values.put("wilaya", wilaya);
            values.put("role", role.name());
            db.insertOrThrow(TABLE_USERS, null, values);
        } catch (Exception e) {
            throw new IllegalStateException("Impossible de créer le compte initial", e);
        }
    }

    public boolean register(String nom, String email, String telephone,
                            String motDePasse, String wilaya) {
        SQLiteDatabase db = getWritableDatabase();
        String salt = createSalt();
        String hash;
        try {
            hash = hashPassword(motDePasse, salt);
        } catch (Exception e) {
            return false;
        }
        ContentValues values = new ContentValues();
        values.put("full_name", nom.trim());
        values.put("email", email.trim().toLowerCase());
        values.put("telephone", telephone.trim());
        values.put("password_hash", hash);
        values.put("salt", salt);
        values.put("wilaya", wilaya);
        values.put("role", Role.USER.name());
        return db.insert(TABLE_USERS, null, values) != -1;
    }

    public UserProfile login(String email, String motDePasse) {
        SQLiteDatabase db = getReadableDatabase();
        String[] colonnes = {"id", "full_name", "email", "telephone", "wilaya",
                "password_hash", "salt", "role"};
        try (Cursor c = db.query(TABLE_USERS, colonnes, "email = ?", new String[]{email.trim()},
                null, null, null, "1")) {
            if (!c.moveToFirst()) return null;
            String hashStocke = c.getString(c.getColumnIndexOrThrow("password_hash"));
            String salt = c.getString(c.getColumnIndexOrThrow("salt"));
            if (!constantTimeEquals(hashStocke, hashPassword(motDePasse, salt))) return null;
            return lireCompte(c);
        } catch (Exception e) {
            return null;
        }
    }

    public List<UserProfile> getAllUsers() {
        List<UserProfile> patients = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query(TABLE_USERS,
                new String[]{"id", "full_name", "email", "telephone", "wilaya", "role"},
                null, null, null, null, "full_name COLLATE NOCASE ASC")) {
            while (c.moveToNext()) patients.add(lireCompte(c));
        }
        return patients;
    }

    private UserProfile lireCompte(Cursor c) {
        return new UserProfile(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("full_name")),
                c.getString(c.getColumnIndexOrThrow("email")),
                c.getString(c.getColumnIndexOrThrow("telephone")),
                c.getString(c.getColumnIndexOrThrow("wilaya")),
                Role.valueOf(c.getString(c.getColumnIndexOrThrow("role"))));
    }

    public String wilayaDuPatient(long userId) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query(TABLE_USERS, new String[]{"wilaya"}, "id = ?",
                new String[]{String.valueOf(userId)}, null, null, null, "1")) {
            if (c.moveToFirst()) return c.getString(0);
        }
        return "Sidi Bouzid";
    }

    // ------------------------------------------------------------ Agenda

    public int genererSemaine() {
        return genererSemaine(getWritableDatabase());
    }

    // Six jours ouvres a venir : dimanche ferme, apres-midi ferme le samedi.
    private int genererSemaine(SQLiteDatabase db) {
        int crees = 0;
        for (String jour : joursOuvres()) {
            boolean matinSeule = calendrierDeJour(jour).get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY;
            crees += insererCreneaux(db, jour, MATIN, Creneau.LIBRE);
            crees += insererCreneaux(db, jour, APRES_MIDI, matinSeule ? Creneau.BLOQUE : Creneau.LIBRE);
        }
        return crees;
    }

    private Calendar calendrierDeJour(String jourIso) {
        Calendar cal = Calendar.getInstance();
        try {
            cal.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.FRANCE).parse(jourIso));
        } catch (Exception e) {
            // Date invalide : on garde la date du jour plutot que de faire planter l'agenda.
        }
        return cal;
    }

    private int insererCreneaux(SQLiteDatabase db, String jour, String[] heures, String statut) {
        int ajoutes = 0;
        for (String heure : heures) {
            ContentValues values = new ContentValues();
            values.put("jour", jour);
            values.put("heure", heure);
            values.put("statut", statut);
            // CONFLICT_IGNORE : recharger l'agenda ne doit jamais effacer un rendez-vous deja pris.
            if (db.insertWithOnConflict("creneaux", null, values, SQLiteDatabase.CONFLICT_IGNORE) != -1) {
                ajoutes++;
            }
        }
        return ajoutes;
    }

    // Le statut visible d'un creneau est calcule, jamais stocke : une seule source de verite.
    public List<Creneau> creneauxDuJour(String jour, long userId) {
        List<Creneau> liste = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String sql = "SELECT c.id, c.heure, c.statut, r.id, r.motif, r.user_id, u.full_name " +
                "FROM creneaux c " +
                "LEFT JOIN rendez_vous r ON r.creneau_id = c.id AND r.etat = 'CONFIRME' " +
                "LEFT JOIN users u ON u.id = r.user_id " +
                "WHERE c.jour = ? ORDER BY c.heure";
        try (Cursor c = db.rawQuery(sql, new String[]{jour})) {
            while (c.moveToNext()) {
                long rdvId = c.getLong(3);
                long porteur = c.isNull(5) ? -1 : c.getLong(5);
                String statut;
                if (Creneau.BLOQUE.equals(c.getString(2))) statut = Creneau.BLOQUE;
                else if (rdvId == 0) statut = Creneau.LIBRE;
                else statut = porteur == userId ? Creneau.MIEN : Creneau.PRIS;
                liste.add(new Creneau(c.getLong(0), jour, c.getString(1), statut, rdvId,
                        c.isNull(6) ? null : c.getString(6), c.isNull(4) ? null : c.getString(4)));
            }
        }
        return liste;
    }

    public boolean basculerStatutCreneau(long creneauId) {
        SQLiteDatabase db = getWritableDatabase();
        try (Cursor c = db.rawQuery("SELECT statut FROM creneaux WHERE id = ?",
                new String[]{String.valueOf(creneauId)})) {
            if (!c.moveToFirst()) return false;
            ContentValues values = new ContentValues();
            values.put("statut", Creneau.BLOQUE.equals(c.getString(0)) ? Creneau.LIBRE : Creneau.BLOQUE);
            return db.update("creneaux", values, "id = ?", new String[]{String.valueOf(creneauId)}) > 0;
        }
    }

    // ------------------------------------------------------------ Rendez-vous

    // Transaction : on relit le creneau verrouille, puis on insere. Si un autre patient
    // a ete plus rapide, l'insertion echoue (UNIQUE) et la transaction est annulee.
    public boolean reserver(long creneauId, long userId, String motif) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            try (Cursor c = db.rawQuery("SELECT c.statut, r.id FROM creneaux c " +
                    "LEFT JOIN rendez_vous r ON r.creneau_id = c.id AND r.etat = 'CONFIRME' " +
                    "WHERE c.id = ?", new String[]{String.valueOf(creneauId)})) {
                if (!c.moveToFirst()) return false;
                if (Creneau.BLOQUE.equals(c.getString(0)) || c.getLong(1) != 0) return false;
            }
            ContentValues values = new ContentValues();
            values.put("creneau_id", creneauId);
            values.put("user_id", userId);
            values.put("motif", motif);
            values.put("etat", "CONFIRME");
            if (db.insert("rendez_vous", null, values) == -1) return false;
            db.setTransactionSuccessful();
            return true;
        } catch (SQLException e) {
            return false;
        } finally {
            db.endTransaction();
        }
    }

    // Le patient n'annule que SON rendez-vous : la clause WHERE porte aussi sur user_id.
    // userId = 0 laisse la main au secretaire, qui peut annuler n'importe lequel.
    public boolean annulerRendezVous(long rdvId, long userId) {
        ContentValues values = new ContentValues();
        values.put("etat", "ANNULE");
        if (userId > 0) {
            return getWritableDatabase().update("rendez_vous", values, "id = ? AND user_id = ?",
                    new String[]{String.valueOf(rdvId), String.valueOf(userId)}) > 0;
        }
        return getWritableDatabase().update("rendez_vous", values, "id = ?",
                new String[]{String.valueOf(rdvId)}) > 0;
    }

    public List<RendezVous> mesRendezVous(long userId) {
        return rendezVous(null, userId);
    }

    public List<RendezVous> rendezVousDuJour(String jour) {
        return rendezVous(jour, 0);
    }

    public List<RendezVous> tousLesRendezVous() {
        return rendezVous(null, 0);
    }

    private List<RendezVous> rendezVous(String jour, long userId) {
        List<RendezVous> liste = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        StringBuilder sql = new StringBuilder("SELECT r.id, r.creneau_id, r.user_id, c.jour, c.heure, " +
                "u.full_name, u.telephone, r.motif, r.etat, r.date_prise FROM rendez_vous r " +
                "JOIN creneaux c ON c.id = r.creneau_id " +
                "JOIN users u ON u.id = r.user_id WHERE r.etat = 'CONFIRME'");
        List<String> args = new ArrayList<>();
        if (jour != null) {
            sql.append(" AND c.jour = ?");
            args.add(jour);
        }
        if (userId > 0) {
            sql.append(" AND r.user_id = ?");
            args.add(String.valueOf(userId));
        }
        sql.append(" ORDER BY c.jour, c.heure");
        try (Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                liste.add(new RendezVous(c.getLong(0), c.getLong(1), c.getLong(2), c.getString(3),
                        c.getString(4), c.getString(5), c.getString(6), c.getString(7),
                        c.getString(8), c.getString(9)));
            }
        }
        return liste;
    }

    public String statistiques() {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT (SELECT COUNT(*) FROM creneaux), " +
                "(SELECT COUNT(*) FROM rendez_vous WHERE etat = 'CONFIRME'), " +
                "(SELECT COUNT(*) FROM creneaux WHERE statut = 'BLOQUE'), " +
                "(SELECT COUNT(*) FROM users WHERE role = 'USER')", null)) {
            if (c.moveToFirst()) {
                return c.getInt(0) + " créneaux · " + c.getInt(1) + " rendez-vous pris · "
                        + c.getInt(2) + " fermés · " + c.getInt(3) + " patients";
            }
        }
        return "Agenda vide";
    }

    // ------------------------------------------------------------ Dates

    public static String jourIso(Calendar cal) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.FRANCE).format(cal.getTime());
    }

    // "2026-11-30" -> "lun. 30 nov."
    public static String libelleJour(String jourIso) {
        try {
            Date date = new SimpleDateFormat("yyyy-MM-dd", Locale.FRANCE).parse(jourIso);
            return new SimpleDateFormat("EEE d MMM", Locale.FRANCE).format(date);
        } catch (Exception e) {
            return jourIso;
        }
    }

    public List<String> joursOuvres() {
        List<String> jours = new ArrayList<>();
        Calendar cal = Calendar.getInstance();
        for (int i = 0; i < 14 && jours.size() < 6; i++) {
            if (cal.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY) jours.add(jourIso(cal));
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        return jours;
    }

    public String aujourdhui() {
        return jourIso(Calendar.getInstance());
    }

    // Quelques reservations reelles des le premier lancement : la grille est vivante.
    private void severReservationDemo(SQLiteDatabase db) {
        Calendar cal = Calendar.getInstance();
        List<String> jours = new ArrayList<>();
        for (int i = 0; i < 14 && jours.size() < 4; i++) {
            if (cal.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY
                    && cal.get(Calendar.DAY_OF_WEEK) != Calendar.SATURDAY) jours.add(jourIso(cal));
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        if (jours.size() < 4) return;
        insererRdvDemo(db, jours.get(0), "10:00", "ahmed@gmail.com", "Suivi de traitement");
        insererRdvDemo(db, jours.get(0), "11:30", "salma@gmail.com", "Résultats d'analyses");
        insererRdvDemo(db, jours.get(1), "09:30", "mehdi@gmail.com", "Consultation générale");
        insererRdvDemo(db, jours.get(2), "15:00", "salma@gmail.com", "Renouvellement ordonnance");
    }

    private void insererRdvDemo(SQLiteDatabase db, String jour, String heure,
                                String email, String motif) {
        try (Cursor c = db.rawQuery("SELECT c.id, u.id FROM creneaux c, users u " +
                "WHERE c.jour = ? AND c.heure = ? AND u.email = ?",
                new String[]{jour, heure, email})) {
            if (!c.moveToFirst()) return;
            ContentValues values = new ContentValues();
            values.put("creneau_id", c.getLong(0));
            values.put("user_id", c.getLong(1));
            values.put("motif", motif);
            values.put("etat", "CONFIRME");
            db.insertWithOnConflict("rendez_vous", null, values, SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    // ------------------------------------------------------------ Sécurité

    // Un sel aleatoire par utilisateur : deux mots de passe identiques donnent deux haches differents.
    private String createSalt() {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        return Base64.encodeToString(salt, Base64.NO_WRAP);
    }

    // PBKDF2, 120 000 iterations : on ralentit volontairement le calcul contre la force brute.
    private String hashPassword(String motDePasse, String saltText) throws Exception {
        byte[] salt = Base64.decode(saltText, Base64.NO_WRAP);
        KeySpec spec = new PBEKeySpec(motDePasse.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        byte[] hash = factory.generateSecret(spec).getEncoded();
        return Base64.encodeToString(hash, Base64.NO_WRAP);
    }

    // equals() s'arrete au premier caractere different : la duree de comparaison
    // fuiterait la position du premier ecart. Le XOR parcourt toute la chaine.
    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        byte[] x = a.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] y = b.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (x.length != y.length) return false;
        int diff = 0;
        for (int i = 0; i < x.length; i++) diff |= x[i] ^ y[i];
        return diff == 0;
    }
}
