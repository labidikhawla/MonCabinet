package com.example.moncabinet;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.List;

// Adapter sur mesure pour la ListView des rendez-vous.
public class RdvAdapter extends BaseAdapter {

    private final Context context;
    private final List<RendezVous> rendezVous;
    private final boolean vueSecretaire;
    private final LayoutInflater inflater;

    public RdvAdapter(Context context, List<RendezVous> rendezVous, boolean vueSecretaire) {
        this.context = context;
        this.rendezVous = rendezVous;
        this.vueSecretaire = vueSecretaire;
        this.inflater = LayoutInflater.from(context);
    }

    @Override
    public int getCount() {
        return rendezVous.size();
    }

    @Override
    public RendezVous getItem(int position) {
        return rendezVous.get(position);
    }

    @Override
    public long getItemId(int position) {
        return rendezVous.get(position).getId();
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder h;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_rdv, parent, false);
            h = new ViewHolder();
            h.badge = convertView.findViewById(R.id.txtBadgeHeure);
            h.patient = convertView.findViewById(R.id.txtRdvPatient);
            h.motif = convertView.findViewById(R.id.txtRdvMotif);
            h.infos = convertView.findViewById(R.id.txtRdvInfos);
            h.jour = convertView.findViewById(R.id.txtRdvJour);
            convertView.setTag(h);
        } else {
            h = (ViewHolder) convertView.getTag();
        }

        RendezVous rdv = getItem(position);
        String datePrise = rdv.getDatePrise() == null || rdv.getDatePrise().length() < 10
                ? rdv.getDatePrise() : rdv.getDatePrise().substring(0, 10);
        h.badge.setText(rdv.getHeure());
        // Cote secretaire : on veut savoir QUI vient. Cote patient : on veut savoir QUAND.
        h.patient.setText(vueSecretaire ? rdv.getPatient() : CabinetDbHelper.libelleJour(rdv.getJour()));
        h.motif.setText(vueSecretaire ? rdv.getMotif() : rdv.getPatient());
        h.infos.setText(vueSecretaire ? rdv.getTelephone() + " · pris le " + datePrise
                : rdv.getHeure() + " · " + rdv.getMotif());
        h.jour.setText(vueSecretaire ? CabinetDbHelper.libelleJour(rdv.getJour()) : "y aller");
        return convertView;
    }

    static class ViewHolder {
        TextView badge;
        TextView patient;
        TextView motif;
        TextView infos;
        TextView jour;
    }
}
