package com.zeustata.cuadernopolicial;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.zeustata.cuadernopolicial.data.AreaModel;
import com.zeustata.cuadernopolicial.data.NoteModel;
import com.zeustata.cuadernopolicial.data.NotebookStore;

import java.util.ArrayList;
import java.util.List;

public class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.NoteVH> {
    public interface Listener {
        void onNoteSelected(NoteModel note);
        default void onNoteLongPressed(NoteModel note) {}
    }

    private final NotebookStore store;
    private final Listener listener;
    private final List<NoteModel> items = new ArrayList<>();

    public NoteAdapter(NotebookStore store, Listener listener) {
        this.store = store;
        this.listener = listener;
    }

    public void submitList(List<NoteModel> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public NoteVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_note_card, parent, false);
        return new NoteVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull NoteVH h, int position) {
        NoteModel note = items.get(position);
        AreaModel area = store.getAreaById(note.areaId);
        int areaColor = Color.parseColor("#38BDF8");
        if (area != null) {
            try {
                areaColor = Color.parseColor(area.colorHex);
            } catch (Exception ignored) {
            }
        }

        h.stripe.setBackgroundColor(areaColor);
        StringBuilder badges = new StringBuilder();
        if (note.hasPhoto()) badges.append("📷 Foto");
        if (note.hasInk()) {
            if (badges.length() > 0) badges.append(" · ");
            badges.append("✏️ Lápiz");
        }
        if (note.content != null && !note.content.trim().isEmpty()) {
            if (badges.length() > 0) badges.append(" · ");
            badges.append("⌨️ Texto");
        }
        if (badges.length() == 0) badges.append("Tutorial");

        h.tag.setText(badges.toString());
        h.tag.setTextColor(areaColor);
        h.pin.setVisibility(note.pinned ? View.VISIBLE : View.GONE);
        h.date.setText(note.getFormattedDate());
        h.title.setText(note.title != null && !note.title.trim().isEmpty() ? note.title : "Tutorial sin título");
        h.submodule.setVisibility(View.GONE);

        String preview = note.content != null ? note.content.replace('\n', ' ').trim() : "";
        if (preview.isEmpty() && note.hasPhoto()) {
            preview = "Foto anotada con lápiz";
        } else if (preview.isEmpty() && note.hasInk()) {
            preview = "Apunte a mano con lápiz";
        }
        h.preview.setText(preview.isEmpty() ? "Toca para abrir…" : preview);

        h.itemView.setOnClickListener(v -> listener.onNoteSelected(note));
        h.itemView.setOnLongClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            listener.onNoteLongPressed(note);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class NoteVH extends RecyclerView.ViewHolder {
        final View stripe;
        final TextView tag;
        final TextView pin;
        final TextView date;
        final TextView title;
        final TextView submodule;
        final TextView preview;

        NoteVH(@NonNull View itemView) {
            super(itemView);
            stripe = itemView.findViewById(R.id.view_area_stripe);
            tag = itemView.findViewById(R.id.tv_note_tag);
            pin = itemView.findViewById(R.id.tv_note_pin);
            date = itemView.findViewById(R.id.tv_note_date);
            title = itemView.findViewById(R.id.tv_note_title);
            submodule = itemView.findViewById(R.id.tv_note_submodule);
            preview = itemView.findViewById(R.id.tv_note_preview);
        }
    }
}
