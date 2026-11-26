package com.example.moncabinet;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.List;

// Adapter sur mesure pour la GridView des creneaux : chaque cellule a deux textes
// et un fond different selon son statut, ce qu'un ArrayAdapter ne sait pas faire.
public class CreneauAdapter extends BaseAdapter {

    private final Context context;
    private final List<Creneau> creneaux;
    private final LayoutInflater inflater;

    public CreneauAdapter(Context context, List<Creneau> creneaux) {
        this.context = context;
        this.creneaux = creneaux;
        this.inflater = LayoutInflater.from(context);
    }

    @Override
    public int getCount() {
        return creneaux.size();
    }

    @Override
    public Creneau getItem(int position) {
        return creneaux.get(position);
    }

    @Override
    public long getItemId(int position) {
        return creneaux.get(position).getId();
    }

    // Une cellule indisponible reste visible mais devient non cliquable.
    @Override
    public boolean isEnabled(int position) {
        return getItem(position).estLibre();
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder h;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_creneau, parent, false);
            h = new ViewHolder();
            h.heure = convertView.findViewById(R.id.txtHeure);
            h.etat = convertView.findViewById(R.id.txtEtat);
            convertView.setTag(h);
        } else {
            h = (ViewHolder) convertView.getTag();
        }

        Creneau creneau = getItem(position);
        h.heure.setText(creneau.getHeure());
        switch (creneau.getStatut()) {
            case Creneau.PRIS:
                h.etat.setText("pris");
                convertView.setBackgroundResource(R.drawable.cellule_prise);
                break;
            case Creneau.BLOQUE:
                h.etat.setText("fermé");
                convertView.setBackgroundResource(R.drawable.cellule_bloquee);
                break;
            case Creneau.MIEN:
                h.etat.setText("à moi");
                convertView.setBackgroundResource(R.drawable.cellule_mienne);
                break;
            default:
                h.etat.setText("libre");
                convertView.setBackgroundResource(R.drawable.cellule_libre);
                break;
        }
        return convertView;
    }

    // findViewById() n'est execute qu'a la creation de la cellule : le recyclage est reel.
    static class ViewHolder {
        TextView heure;
        TextView etat;
    }
}
