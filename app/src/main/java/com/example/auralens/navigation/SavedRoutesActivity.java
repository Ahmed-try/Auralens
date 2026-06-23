package com.example.auralens.navigation;

import android.content.Intent;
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

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.data.Route;
import com.example.auralens.data.RouteDatabase;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * SavedRoutesActivity - Browse and launch saved navigation routes
 */
public class SavedRoutesActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private TextView emptyText;
    private FloatingActionButton recordNewFab;
    private RouteAdapter adapter;

    private VoiceManager voiceManager;
    private HapticManager hapticManager;
    private RouteDatabase db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_saved_routes);

        voiceManager = VoiceManager.getInstance(this);
        hapticManager = HapticManager.getInstance(this);
        db = RouteDatabase.getInstance(this);

        recyclerView = findViewById(R.id.routesRecyclerView);
        emptyText = findViewById(R.id.emptyText);
        recordNewFab = findViewById(R.id.recordNewFab);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RouteAdapter();
        recyclerView.setAdapter(adapter);

        recordNewFab.setOnClickListener(v -> {
            startActivity(new Intent(this, RouteRecordingActivity.class));
        });

        loadRoutes();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadRoutes(); // Refresh in case a new route was recorded
    }

    private void loadRoutes() {
        List<Route> routes = db.routeDao().getAllRoutes();
        adapter.setRoutes(routes);

        if (routes.isEmpty()) {
            emptyText.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
            voiceManager.speak("No saved routes. Record a new route to get started.");
        } else {
            emptyText.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
            voiceManager.speak(routes.size() + " saved routes found.");
        }
    }

    // ──────────────────────────── Adapter ────────────────────────────

    class RouteAdapter extends RecyclerView.Adapter<RouteAdapter.ViewHolder> {

        private List<Route> routes = new ArrayList<>();

        void setRoutes(List<Route> routes) {
            this.routes = routes;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_route, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Route route = routes.get(position);
            holder.bind(route);
        }

        @Override
        public int getItemCount() {
            return routes.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView nameText, metaText, dateText;
            ImageButton navigateBtn, deleteBtn;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                nameText = itemView.findViewById(R.id.routeNameText);
                metaText = itemView.findViewById(R.id.routeMetaText);
                dateText = itemView.findViewById(R.id.routeDateText);
                navigateBtn = itemView.findViewById(R.id.navigateButton);
                deleteBtn = itemView.findViewById(R.id.deleteButton);
            }

            void bind(Route route) {
                nameText.setText(route.getName());
                metaText.setText(
                        route.getStartLocation() + "  →  " + route.getEndLocation()
                                + "   |   " + route.getAnchorCount() + " waypoints"
                                + "   |   " + String.format(Locale.US, "%.1fm", route.getTotalDistance())
                );
                dateText.setText(formatDate(route.getCreatedTimestamp()));

                navigateBtn.setOnClickListener(v -> {
                    hapticManager.vibrateSuccess();
                    voiceManager.speak("Starting navigation for " + route.getName());
                    Intent intent = new Intent(SavedRoutesActivity.this, NavigationActivity.class);
                    intent.putExtra("route_id", route.getRouteId());
                    intent.putExtra("route_name", route.getName());
                    startActivity(intent);
                });

                deleteBtn.setOnClickListener(v -> {
                    new AlertDialog.Builder(SavedRoutesActivity.this)
                            .setTitle("Delete Route")
                            .setMessage("Delete \"" + route.getName() + "\"?")
                            .setPositiveButton("Delete", (d, w) -> {
                                db.routeDao().deleteRoute(route);
                                Toast.makeText(SavedRoutesActivity.this,
                                        "Route deleted", Toast.LENGTH_SHORT).show();
                                loadRoutes();
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                });

                // Accessibility: announce route when focused
                itemView.setOnFocusChangeListener((v, hasFocus) -> {
                    if (hasFocus) {
                        voiceManager.speak(route.getName() + ". "
                                + route.getStartLocation() + " to " + route.getEndLocation()
                                + ". " + route.getAnchorCount() + " waypoints.");
                    }
                });
            }

            private String formatDate(long timestamp) {
                return new SimpleDateFormat("MMM d, yyyy", Locale.US).format(new Date(timestamp));
            }
        }
    }
}