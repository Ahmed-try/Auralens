package com.example.auralens.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class POIManagementActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private HapticManager hapticManager;

    private RecyclerView recyclerView;
    private POIAdapter adapter;
    private SwipeRefreshLayout swipeRefresh;
    private TextView poiCountText;
    private FloatingActionButton fabAddPoi;

    private final List<POIItem> pois = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_poi_management);

        db            = FirebaseFirestore.getInstance();
        hapticManager = HapticManager.getInstance(this);

        bindViews();
        loadPOIs();
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        poiCountText  = findViewById(R.id.poiCountText);
        recyclerView  = findViewById(R.id.poisRecyclerView);
        swipeRefresh  = findViewById(R.id.swipeRefresh);
        fabAddPoi     = findViewById(R.id.fabAddPoi);

        adapter = new POIAdapter(pois,
            this::onEditPoi,
            this::onDeletePoi
        );
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        swipeRefresh.setOnRefreshListener(this::loadPOIs);
        fabAddPoi.setOnClickListener(v -> showAddEditDialog(null));
    }

    private void loadPOIs() {
        db.collection("points_of_interest")
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener(snap -> {
                pois.clear();
                for (QueryDocumentSnapshot doc : snap) {
                    POIItem p = new POIItem();
                    p.docId       = doc.getId();
                    p.name        = doc.getString("name");
                    p.description = doc.getString("description");
                    p.category    = doc.getString("category");
                    p.floor       = doc.getString("floor");
                    p.building    = doc.getString("building");
                    p.latitude    = doc.getDouble("latitude");
                    p.longitude   = doc.getDouble("longitude");
                    p.createdAt   = doc.getLong("createdAt");
                    pois.add(p);
                }
                adapter.notifyDataSetChanged();
                poiCountText.setText(pois.size() + " POIs");
                swipeRefresh.setRefreshing(false);
            })
            .addOnFailureListener(e -> {
                Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                swipeRefresh.setRefreshing(false);
            });
    }

    private void showAddEditDialog(POIItem existing) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_poi, null);
        TextInputEditText etName     = dialogView.findViewById(R.id.etPoiName);
        TextInputEditText etDesc     = dialogView.findViewById(R.id.etPoiDescription);
        TextInputEditText etCategory = dialogView.findViewById(R.id.etPoiCategory);
        TextInputEditText etFloor    = dialogView.findViewById(R.id.etPoiFloor);
        TextInputEditText etBuilding = dialogView.findViewById(R.id.etPoiBuilding);
        TextInputEditText etLat      = dialogView.findViewById(R.id.etPoiLat);
        TextInputEditText etLng      = dialogView.findViewById(R.id.etPoiLng);

        boolean isEdit = existing != null;
        if (isEdit) {
            setText(etName,     existing.name);
            setText(etDesc,     existing.description);
            setText(etCategory, existing.category);
            setText(etFloor,    existing.floor);
            setText(etBuilding, existing.building);
            if (existing.latitude  != null) etLat.setText(String.valueOf(existing.latitude));
            if (existing.longitude != null) etLng.setText(String.valueOf(existing.longitude));
        }

        new AlertDialog.Builder(this)
            .setTitle(isEdit ? "Edit POI" : "Add POI")
            .setView(dialogView)
            .setPositiveButton("Save", (d, w) -> {
                String name = getText(etName);
                if (TextUtils.isEmpty(name)) {
                    Toast.makeText(this, "Name is required", Toast.LENGTH_SHORT).show();
                    return;
                }
                Map<String, Object> data = new HashMap<>();
                data.put("name",        name);
                data.put("description", getText(etDesc));
                data.put("category",    getText(etCategory));
                data.put("floor",       getText(etFloor));
                data.put("building",    getText(etBuilding));
                data.put("createdAt",   isEdit && existing.createdAt != null
                    ? existing.createdAt : System.currentTimeMillis());
                data.put("updatedAt",   System.currentTimeMillis());

                // Parse coords
                try { data.put("latitude",  Double.parseDouble(getText(etLat)));  } catch (Exception ignored) {}
                try { data.put("longitude", Double.parseDouble(getText(etLng))); } catch (Exception ignored) {}

                String docId = isEdit ? existing.docId : UUID.randomUUID().toString();
                db.collection("points_of_interest").document(docId)
                    .set(data)
                    .addOnSuccessListener(v -> {
                        hapticManager.vibrateSuccess();
                        Toast.makeText(this, isEdit ? "POI updated" : "POI added", Toast.LENGTH_SHORT).show();
                        loadPOIs();
                    })
                    .addOnFailureListener(e -> showError(e.getMessage()));
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void onEditPoi(POIItem poi) {
        showAddEditDialog(poi);
    }

    private void onDeletePoi(POIItem poi) {
        new AlertDialog.Builder(this)
            .setTitle("Delete POI")
            .setMessage("Delete \"" + poi.name + "\"?")
            .setPositiveButton("Delete", (d, w) -> {
                db.collection("points_of_interest").document(poi.docId)
                    .delete()
                    .addOnSuccessListener(v -> {
                        hapticManager.vibrateWarning();
                        pois.remove(poi);
                        adapter.notifyDataSetChanged();
                        poiCountText.setText(pois.size() + " POIs");
                        Toast.makeText(this, "POI deleted", Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> showError(e.getMessage()));
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────
    private void setText(TextInputEditText et, String v) { if (v != null) et.setText(v); }
    private String getText(TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }
    private void showError(String msg) {
        Toast.makeText(this, "Error: " + msg, Toast.LENGTH_SHORT).show();
    }

    // ─── Data Model ───────────────────────────────────────────────────────────
    public static class POIItem {
        String docId, name, description, category, floor, building;
        Double latitude, longitude;
        Long createdAt;
    }

    // ─── Adapter ──────────────────────────────────────────────────────────────
    static class POIAdapter extends RecyclerView.Adapter<POIAdapter.VH> {
        interface OnEdit   { void onEdit(POIItem poi);   }
        interface OnDelete { void onDelete(POIItem poi); }
        private final List<POIItem> items;
        private final OnEdit onEdit;
        private final OnDelete onDelete;

        POIAdapter(List<POIItem> items, OnEdit onEdit, OnDelete onDelete) {
            this.items    = items;
            this.onEdit   = onEdit;
            this.onDelete = onDelete;
        }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_poi, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            POIItem p = items.get(pos);
            h.nameText.setText(p.name != null ? p.name : "Unnamed");
            h.categoryText.setText(p.category != null ? p.category : "General");
            h.locationText.setText(buildLocationString(p));
            String date = p.createdAt != null
                ? new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(new Date(p.createdAt))
                : "";
            h.dateText.setText(date);
            h.btnEdit.setOnClickListener(v -> onEdit.onEdit(p));
            h.btnDelete.setOnClickListener(v -> onDelete.onDelete(p));
        }

        private String buildLocationString(POIItem p) {
            StringBuilder sb = new StringBuilder();
            if (p.building != null) sb.append(p.building);
            if (p.floor    != null) { if (sb.length() > 0) sb.append(", "); sb.append("Floor ").append(p.floor); }
            if (p.latitude != null && p.longitude != null) {
                if (sb.length() > 0) sb.append(" | ");
                sb.append(String.format(Locale.US, "%.4f, %.4f", p.latitude, p.longitude));
            }
            return sb.length() > 0 ? sb.toString() : "No location set";
        }

        @Override public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            TextView nameText, categoryText, locationText, dateText;
            ImageButton btnEdit, btnDelete;
            VH(@NonNull View v) {
                super(v);
                nameText     = v.findViewById(R.id.poiName);
                categoryText = v.findViewById(R.id.poiCategory);
                locationText = v.findViewById(R.id.poiLocation);
                dateText     = v.findViewById(R.id.poiDate);
                btnEdit      = v.findViewById(R.id.btnEditPoi);
                btnDelete    = v.findViewById(R.id.btnDeletePoi);
            }
        }
    }
}
