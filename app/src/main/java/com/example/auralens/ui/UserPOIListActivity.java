package com.example.auralens.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class UserPOIListActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private HapticManager hapticManager;
    private VoiceManager voiceManager;

    private RecyclerView recyclerView;
    private POIUserAdapter adapter;
    private SwipeRefreshLayout swipeRefresh;
    private TextInputEditText searchInput;
    private ChipGroup categoryChips;
    private TextView poiCountText;

    private final List<POIEntry> allPOIs    = new ArrayList<>();
    private final List<POIEntry> filtered   = new ArrayList<>();
    private String activeCategory = "All";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_poi_list);

        db            = FirebaseFirestore.getInstance();
        hapticManager = HapticManager.getInstance(this);
        voiceManager  = VoiceManager.getInstance(this);

        bindViews();
        loadPOIs();
        voiceManager.speak("Points of Interest. Browse or search for a location.");
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        poiCountText  = findViewById(R.id.poiCountText);
        recyclerView  = findViewById(R.id.poisRecyclerView);
        swipeRefresh  = findViewById(R.id.swipeRefresh);
        searchInput   = findViewById(R.id.searchInput);
        categoryChips = findViewById(R.id.categoryChips);

        adapter = new POIUserAdapter(filtered, this::onPOISelected);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        swipeRefresh.setOnRefreshListener(this::loadPOIs);

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                applyFilter(activeCategory, s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void loadPOIs() {
        db.collection("points_of_interest")
            .orderBy("name")
            .get()
            .addOnSuccessListener(snap -> {
                allPOIs.clear();
                Set<String> categories = new LinkedHashSet<>();
                categories.add("All");

                for (QueryDocumentSnapshot doc : snap) {
                    POIEntry p = new POIEntry();
                    p.docId       = doc.getId();
                    p.name        = doc.getString("name");
                    p.description = doc.getString("description");
                    p.category    = doc.getString("category");
                    p.floor       = doc.getString("floor");
                    p.building    = doc.getString("building");
                    p.latitude    = doc.getDouble("latitude");
                    p.longitude   = doc.getDouble("longitude");
                    allPOIs.add(p);
                    if (p.category != null && !p.category.isEmpty())
                        categories.add(p.category);
                }
                buildCategoryChips(categories);
                applyFilter(activeCategory, searchInput.getText() != null
                    ? searchInput.getText().toString() : "");
                swipeRefresh.setRefreshing(false);
            })
            .addOnFailureListener(e -> {
                Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                swipeRefresh.setRefreshing(false);
            });
    }

    private void buildCategoryChips(Set<String> categories) {
        categoryChips.removeAllViews();
        for (String cat : categories) {
            Chip chip = new Chip(this);
            chip.setText(cat);
            chip.setCheckable(true);
            chip.setChecked("All".equals(cat));
            chip.setTag(cat);
            chip.setOnClickListener(v -> {
                activeCategory = cat;
                applyFilter(cat, searchInput.getText() != null
                    ? searchInput.getText().toString() : "");
            });
            categoryChips.addView(chip);
        }
    }

    private void applyFilter(String category, String query) {
        filtered.clear();
        String q = query.toLowerCase().trim();
        for (POIEntry p : allPOIs) {
            boolean catMatch = "All".equals(category)
                || category.equals(p.category);
            boolean searchMatch = q.isEmpty()
                || (p.name        != null && p.name.toLowerCase().contains(q))
                || (p.description != null && p.description.toLowerCase().contains(q))
                || (p.building    != null && p.building.toLowerCase().contains(q));
            if (catMatch && searchMatch) filtered.add(p);
        }
        adapter.notifyDataSetChanged();
        poiCountText.setText(filtered.size() + " location" + (filtered.size() != 1 ? "s" : ""));
    }

    private void onPOISelected(POIEntry poi) {
        hapticManager.vibrateSuccess();
        String name = poi.name != null ? poi.name : "this location";
        voiceManager.speak("Navigating to " + name);

        // Launch indoor navigation with the selected POI
        Intent i = new Intent(this, com.example.auralens.navigation.IndoorNavigationMenuActivity.class);
        i.putExtra("poi_name",      poi.name);
        i.putExtra("poi_floor",     poi.floor);
        i.putExtra("poi_building",  poi.building);
        if (poi.latitude  != null) i.putExtra("poi_lat", poi.latitude);
        if (poi.longitude != null) i.putExtra("poi_lng", poi.longitude);
        startActivity(i);
    }

    // ── Data Model ─────────────────────────────────────────────────────────
    static class POIEntry {
        String docId, name, description, category, floor, building;
        Double latitude, longitude;
    }

    // ── Adapter ────────────────────────────────────────────────────────────
    static class POIUserAdapter extends RecyclerView.Adapter<POIUserAdapter.VH> {
        interface OnSelect { void onSelect(POIEntry poi); }
        private final List<POIEntry> items;
        private final OnSelect listener;

        POIUserAdapter(List<POIEntry> items, OnSelect listener) {
            this.items    = items;
            this.listener = listener;
        }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_user_poi, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            POIEntry p = items.get(pos);
            h.nameText.setText(p.name != null ? p.name : "Unnamed");
            h.categoryText.setText(p.category != null ? p.category : "");
            h.descText.setText(p.description != null ? p.description : "");

            // Location line
            StringBuilder loc = new StringBuilder();
            if (p.building != null) loc.append(p.building);
            if (p.floor    != null) { if (loc.length()>0) loc.append(" · "); loc.append("Floor ").append(p.floor); }
            h.locationText.setText(loc.length() > 0 ? "📍 " + loc : "");

            h.itemView.setOnClickListener(v -> listener.onSelect(p));
        }

        @Override public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            TextView nameText, categoryText, descText, locationText;
            VH(@NonNull View v) {
                super(v);
                nameText     = v.findViewById(R.id.poiName);
                categoryText = v.findViewById(R.id.poiCategory);
                descText     = v.findViewById(R.id.poiDescription);
                locationText = v.findViewById(R.id.poiLocation);
            }
        }
    }
}
