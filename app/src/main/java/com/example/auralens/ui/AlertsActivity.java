package com.example.auralens.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AlertsActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private HapticManager hapticManager;

    private RecyclerView recyclerView;
    private AlertAdapter adapter;
    private SwipeRefreshLayout swipeRefresh;
    private TextView alertCountText;
    private ChipGroup filterChips;
    private MaterialButton btnResolveAll;

    private final List<AlertItem> alerts   = new ArrayList<>();
    private final List<AlertItem> filtered = new ArrayList<>();
    private String currentFilter = "pending";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_alerts);

        db            = FirebaseFirestore.getInstance();
        hapticManager = HapticManager.getInstance(this);

        bindViews();
        loadAlerts();
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        alertCountText = findViewById(R.id.alertCountText);
        recyclerView   = findViewById(R.id.alertsRecyclerView);
        swipeRefresh   = findViewById(R.id.swipeRefresh);
        filterChips    = findViewById(R.id.filterChips);
        btnResolveAll  = findViewById(R.id.btnResolveAll);

        adapter = new AlertAdapter(filtered,
            this::resolveAlert,
            this::dismissAlert,
            this::viewAlertDetails
        );
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        swipeRefresh.setOnRefreshListener(this::loadAlerts);

        filterChips.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) currentFilter = "pending";
            else {
                var chip = group.findViewById(ids.get(0));
                if (chip != null && chip.getTag() != null) {
                    currentFilter = chip.getTag().toString();
                }
            }
            applyFilter();
        });

        btnResolveAll.setOnClickListener(v -> resolveAllPending());
    }

    private void loadAlerts() {
        db.collection("alerts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .addOnSuccessListener(snap -> {
                alerts.clear();
                for (QueryDocumentSnapshot doc : snap) {
                    AlertItem a = new AlertItem();
                    a.docId     = doc.getId();
                    a.title     = doc.getString("title");
                    a.message   = doc.getString("message");
                    a.type      = doc.getString("type");   // "error" | "warning" | "info"
                    a.status    = doc.getString("status"); // "pending" | "resolved" | "dismissed"
                    a.userId    = doc.getString("userId");
                    a.createdAt = doc.getLong("createdAt");
                    alerts.add(a);
                }
                applyFilter();
                swipeRefresh.setRefreshing(false);
            })
            .addOnFailureListener(e -> {
                Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                swipeRefresh.setRefreshing(false);
            });
    }

    private void applyFilter() {
        filtered.clear();
        for (AlertItem a : alerts) {
            if ("all".equals(currentFilter) || currentFilter.equals(a.status)) {
                filtered.add(a);
            }
        }
        adapter.notifyDataSetChanged();
        long pending = alerts.stream().filter(a -> "pending".equals(a.status)).count();
        alertCountText.setText(filtered.size() + " alerts | " + pending + " pending");
    }

    private void resolveAlert(AlertItem alert) {
        updateAlertStatus(alert, "resolved", "✓ Alert resolved");
    }

    private void dismissAlert(AlertItem alert) {
        updateAlertStatus(alert, "dismissed", "Alert dismissed");
    }

    private void updateAlertStatus(AlertItem alert, String newStatus, String msg) {
        Map<String, Object> upd = new HashMap<>();
        upd.put("status",     newStatus);
        upd.put("resolvedAt", System.currentTimeMillis());

        db.collection("alerts").document(alert.docId)
            .update(upd)
            .addOnSuccessListener(v -> {
                alert.status = newStatus;
                applyFilter();
                hapticManager.vibrateSuccess();
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            })
            .addOnFailureListener(e -> showError(e.getMessage()));
    }

    private void resolveAllPending() {
        long pending = alerts.stream().filter(a -> "pending".equals(a.status)).count();
        if (pending == 0) {
            Toast.makeText(this, "No pending alerts", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
            .setTitle("Resolve All")
            .setMessage("Mark all " + pending + " pending alerts as resolved?")
            .setPositiveButton("Resolve All", (d, w) -> {
                for (AlertItem a : alerts) {
                    if ("pending".equals(a.status)) {
                        resolveAlert(a);
                    }
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void viewAlertDetails(AlertItem a) {
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy HH:mm:ss", Locale.getDefault());
        String time = a.createdAt != null ? sdf.format(new Date(a.createdAt)) : "Unknown";
        String msg =
            "Title: " + (a.title   != null ? a.title   : "–") + "\n" +
            "Type: "  + (a.type    != null ? a.type    : "–") + "\n" +
            "Status: "+ (a.status  != null ? a.status  : "–") + "\n" +
            "User: "  + (a.userId  != null ? a.userId  : "–") + "\n" +
            "Time: "  + time + "\n\n" +
            (a.message != null ? a.message : "");

        new AlertDialog.Builder(this)
            .setTitle("Alert Details")
            .setMessage(msg)
            .setPositiveButton("Resolve",  (d, w) -> resolveAlert(a))
            .setNegativeButton("Dismiss",  (d, w) -> dismissAlert(a))
            .setNeutralButton("Close",     null)
            .show();
    }

    private void showError(String msg) {
        Toast.makeText(this, "Error: " + msg, Toast.LENGTH_SHORT).show();
    }

    // ─── Data Model ───────────────────────────────────────────────────────────
    public static class AlertItem {
        String docId, title, message, type, status, userId;
        Long createdAt;
    }

    // ─── Adapter ──────────────────────────────────────────────────────────────
    static class AlertAdapter extends RecyclerView.Adapter<AlertAdapter.VH> {
        interface OnResolve  { void onResolve(AlertItem a);  }
        interface OnDismiss  { void onDismiss(AlertItem a);  }
        interface OnDetails  { void onDetails(AlertItem a);  }

        private final List<AlertItem> items;
        private final OnResolve  resolve;
        private final OnDismiss  dismiss;
        private final OnDetails  details;

        AlertAdapter(List<AlertItem> items, OnResolve r, OnDismiss d, OnDetails det) {
            this.items   = items;
            this.resolve = r;
            this.dismiss = d;
            this.details = det;
        }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_alert, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            AlertItem a = items.get(pos);
            h.titleText.setText(a.title != null ? a.title : "Alert");
            h.messageText.setText(a.message != null ? a.message : "");
            h.statusText.setText(a.status != null ? a.status.toUpperCase() : "PENDING");
            h.typeText.setText(a.type != null ? a.type : "info");

            // Color coding
            int color;
            switch (a.type != null ? a.type : "") {
                case "error":   color = 0xFFFF5252; break;
                case "warning": color = 0xFFFFD740; break;
                default:        color = 0xFF4FC3F7; break;
            }
            h.typeBadge.setBackgroundColor(color);

            if ("resolved".equals(a.status)) {
                h.btnResolve.setVisibility(View.GONE);
            } else {
                h.btnResolve.setVisibility(View.VISIBLE);
                h.btnResolve.setOnClickListener(v -> resolve.onResolve(a));
            }
            h.btnDismiss.setOnClickListener(v -> dismiss.onDismiss(a));
            h.itemView.setOnClickListener(v -> details.onDetails(a));

            String time = "";
            if (a.createdAt != null) {
                time = new SimpleDateFormat("MMM dd HH:mm", Locale.getDefault())
                    .format(new Date(a.createdAt));
            }
            h.timeText.setText(time);
        }

        @Override public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            TextView titleText, messageText, statusText, typeText, timeText;
            View typeBadge;
            MaterialButton btnResolve, btnDismiss;
            VH(@NonNull View v) {
                super(v);
                titleText   = v.findViewById(R.id.alertTitle);
                messageText = v.findViewById(R.id.alertMessage);
                statusText  = v.findViewById(R.id.alertStatus);
                typeText    = v.findViewById(R.id.alertType);
                timeText    = v.findViewById(R.id.alertTime);
                typeBadge   = v.findViewById(R.id.alertTypeBadge);
                btnResolve  = v.findViewById(R.id.btnResolveAlert);
                btnDismiss  = v.findViewById(R.id.btnDismissAlert);
            }
        }
    }
}
