package com.zeustata.cuadernopolicial;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.zeustata.cuadernopolicial.data.AreaModel;
import com.zeustata.cuadernopolicial.data.NotebookStore;

import java.util.ArrayList;
import java.util.List;

public class NotebookAdapter extends RecyclerView.Adapter<NotebookAdapter.VH> {
    public interface Listener {
        void onNotebookClicked(AreaModel area);
        void onNotebookLongClicked(AreaModel area);
    }

    private final NotebookStore store;
    private final Listener listener;
    private final List<AreaModel> items = new ArrayList<>();

    public NotebookAdapter(NotebookStore store, Listener listener) {
        this.store = store;
        this.listener = listener;
    }

    public void submitList(List<AreaModel> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_notebook_card, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        AreaModel area = items.get(position);
        int color = Color.parseColor("#38BDF8");
        try {
            color = Color.parseColor(area.colorHex);
        } catch (Exception ignored) {
        }
        h.spine.setBackgroundColor(color);
        h.title.setText(area.name);
        h.subtitle.setText(area.subtitle != null && !area.subtitle.isEmpty()
                ? area.subtitle
                : "Libreta de apuntes");
        int count = store.countNotesForArea(area.id);
        h.count.setText(count == 1 ? "1 tutorial" : count + " tutoriales");
        h.count.setTextColor(color);
        h.itemView.setOnClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(70)
                    .withEndAction(() -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(90).start();
                        listener.onNotebookClicked(area);
                    }).start();
        });
        h.itemView.setOnLongClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            listener.onNotebookLongClicked(area);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final View spine;
        final TextView count;
        final TextView title;
        final TextView subtitle;

        VH(@NonNull View itemView) {
            super(itemView);
            spine = itemView.findViewById(R.id.view_notebook_spine);
            count = itemView.findViewById(R.id.tv_notebook_count);
            title = itemView.findViewById(R.id.tv_notebook_title);
            subtitle = itemView.findViewById(R.id.tv_notebook_subtitle);
        }
    }
}
