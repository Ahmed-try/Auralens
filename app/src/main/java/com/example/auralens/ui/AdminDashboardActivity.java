package com.example.auralens.ui;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.example.auralens.data.AuthManager;
import com.example.auralens.utils.NetworkStateManager;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.PercentFormatter;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class AdminDashboardActivity extends AppCompatActivity {

    // ─── Managers ────────────────────────────────────────────────────────────
    private VoiceManager voiceManager;
    private HapticManager hapticManager;
    private AuthManager authManager;
    private FirebaseFirestore db;

    // ─── Stat TextViews ───────────────────────────────────────────────────────
    private TextView totalUsersText, totalUsersTrend;
    private TextView activeUsersText, activeUsersTrend;
    private TextView totalRoutesText, routesTrend;
    private TextView pendingAlertsText, alertsSub;
    private TextView lastRefreshText;
    private TextView adminEmailText;

    // ─── Cards ────────────────────────────────────────────────────────────────
    private CardView totalUsersCard, activeUsersCard, routesCard, alertsCard;

    // ─── Charts ───────────────────────────────────────────────────────────────
    private LineChart userGrowthChart;
    private BarChart  featureUsageChart;
    private PieChart  navModePieChart;

    // ─── Buttons / Navigation ─────────────────────────────────────────────────
    private MaterialButton btnUserMgmt, btnPOIMgmt, btnAlerts, btnAnalytics;
    private MaterialButton btnSettings, btnLogout;
    private SwipeRefreshLayout swipeRefresh;

    // ─── State ────────────────────────────────────────────────────────────────
    private int totalUsers       = 0;
    private int pendingAlerts    = 0;
    private boolean voiceEnabled = true;

    // ══════════════════════════════════════════════════════════════════════════
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        initManagers();
        bindViews();
        setupClickListeners();
        loadDashboardData();
        showAdminInfo();
        observeNetworkState();
        speak("Welcome to Admin Dashboard.");
    }

    // ─── Init ────────────────────────────────────────────────────────────────
    private void initManagers() {
        voiceManager  = VoiceManager.getInstance(this);
        hapticManager = HapticManager.getInstance(this);
        authManager   = AuthManager.getInstance();
        db            = FirebaseFirestore.getInstance();
    }

    private void bindViews() {
        // Stats
        totalUsersText   = findViewById(R.id.totalUsersText);
        totalUsersTrend  = findViewById(R.id.totalUsersTrend);
        activeUsersText  = findViewById(R.id.activeUsersText);
        activeUsersTrend = findViewById(R.id.activeUsersTrend);
        totalRoutesText  = findViewById(R.id.totalRoutesText);
        routesTrend      = findViewById(R.id.routesTrend);
        pendingAlertsText = findViewById(R.id.pendingAlertsText);
        alertsSub        = findViewById(R.id.alertsSub);
        lastRefreshText  = findViewById(R.id.lastRefreshText);
        adminEmailText   = findViewById(R.id.adminEmailText);

        // Cards
        totalUsersCard  = findViewById(R.id.totalUsersCard);
        activeUsersCard = findViewById(R.id.activeUsersCard);
        routesCard      = findViewById(R.id.routesCard);
        alertsCard      = findViewById(R.id.alertsCard);

        // Charts
        userGrowthChart   = findViewById(R.id.userGrowthChart);
        featureUsageChart = findViewById(R.id.featureUsageChart);
        navModePieChart   = findViewById(R.id.navModePieChart);

        // Action buttons
        btnUserMgmt  = findViewById(R.id.btnUserMgmt);
        btnPOIMgmt   = findViewById(R.id.btnPOIMgmt);
        btnAlerts    = findViewById(R.id.btnAlerts);
        btnAnalytics = findViewById(R.id.btnAnalytics);
        btnSettings  = findViewById(R.id.btnSettings);
        btnLogout    = findViewById(R.id.btnLogout);

        // SwipeRefresh
        swipeRefresh = findViewById(R.id.swipeRefresh);
        swipeRefresh.setColorSchemeColors(Color.parseColor("#4FC3F7"), Color.parseColor("#29B6F6"));
        swipeRefresh.setOnRefreshListener(() -> {
            loadDashboardData();
            speak("Refreshing dashboard.");
        });
    }

    // ─── Click Listeners ─────────────────────────────────────────────────────
    private void setupClickListeners() {
        totalUsersCard.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            navigateTo(UserManagementActivity.class);
        });
        activeUsersCard.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            navigateTo(UserManagementActivity.class);
        });
        routesCard.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            navigateTo(AnalyticsActivity.class);
        });
        alertsCard.setOnClickListener(v -> {
            hapticManager.vibrateWarning();
            navigateTo(AlertsActivity.class);
        });

        btnUserMgmt.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            speak("Opening User Management");
            navigateTo(UserManagementActivity.class);
        });
        btnPOIMgmt.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            speak("Opening POI Management");
            navigateTo(POIManagementActivity.class);
        });
        btnAlerts.setOnClickListener(v -> {
            hapticManager.vibrateWarning();
            speak("Opening Alerts");
            navigateTo(AlertsActivity.class);
        });
        btnAnalytics.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            speak("Opening Analytics");
            navigateTo(AnalyticsActivity.class);
        });
        btnSettings.setOnClickListener(v -> {
            hapticManager.vibrateSuccess();
            speak("Opening Settings");
            navigateTo(AdminSettingsActivity.class);
        });
        btnLogout.setOnClickListener(v -> confirmLogout());
    }

    // ─── Data Loading ────────────────────────────────────────────────────────
    private void loadDashboardData() {
        loadUserStats();
        loadRouteStats();
        loadAlerts();
        loadCharts();
        updateRefreshTime();
    }

    private void loadUserStats() {
        db.collection("users").get()
            .addOnSuccessListener(snap -> {
                totalUsers = snap.size();
                totalUsersText.setText(String.valueOf(totalUsers));

                // Count active: logged in within last 7 days
                long sevenDaysAgo = System.currentTimeMillis() - (7L * 24 * 60 * 60 * 1000);
                int active = 0;
                for (QueryDocumentSnapshot doc : snap) {
                    Long lastLogin = doc.getLong("lastLoginAt");
                    if (lastLogin != null && lastLogin > sevenDaysAgo) active++;
                }
                activeUsersText.setText(String.valueOf(active));

                // Trend vs last month (mock: compare new users this month)
                long monthStart = getMonthStartMillis();
                int newThisMonth = 0;
                for (QueryDocumentSnapshot doc : snap) {
                    Long created = doc.getLong("createdAt");
                    if (created != null && created > monthStart) newThisMonth++;
                }
                totalUsersTrend.setText(newThisMonth > 0 ? "↗ +" + newThisMonth + " this month" : "→ No new users");
                activeUsersTrend.setText(active > 0 ? (int)((active * 100.0 / totalUsers)) + "% activity rate" : "No activity");

                swipeRefresh.setRefreshing(false);
            })
            .addOnFailureListener(e -> {
                showError("Failed to load users: " + e.getMessage());
                swipeRefresh.setRefreshing(false);
            });
    }

    private void loadRouteStats() {
        db.collection("routes").get()
            .addOnSuccessListener(snap -> {
                int count = snap.size();
                totalRoutesText.setText(String.valueOf(count));
                long weekStart = System.currentTimeMillis() - (7L * 24 * 60 * 60 * 1000);
                int recent = 0;
                for (QueryDocumentSnapshot doc : snap) {
                    Long ts = doc.getLong("createdTimestamp");
                    if (ts != null && ts > weekStart) recent++;
                }
                routesTrend.setText(recent > 0 ? "↗ +" + recent + " this week" : "→ Stable");
            })
            .addOnFailureListener(e -> {
                totalRoutesText.setText("–");
                routesTrend.setText("Error loading");
            });
    }

    private void loadAlerts() {
        db.collection("alerts")
            .whereEqualTo("status", "pending")
            .get()
            .addOnSuccessListener(snap -> {
                pendingAlerts = snap.size();
                pendingAlertsText.setText(String.valueOf(pendingAlerts));
                if (pendingAlerts > 0) {
                    alertsSub.setText(pendingAlerts + " require attention");
                    alertsCard.setCardBackgroundColor(Color.parseColor("#1A2A1A"));
                } else {
                    alertsSub.setText("All clear");
                    alertsCard.setCardBackgroundColor(Color.parseColor("#1A1A2E"));
                }
            })
            .addOnFailureListener(e -> {
                pendingAlertsText.setText("–");
                alertsSub.setText("Could not load");
            });
    }

    // ─── Charts ──────────────────────────────────────────────────────────────
    private void loadCharts() {
        buildUserGrowthChart();
        buildFeatureUsageChart();
        buildNavModePieChart();
    }

    private void buildUserGrowthChart() {
        // Query users grouped by month (last 6 months)
        db.collection("users").get().addOnSuccessListener(snap -> {
            // Build monthly buckets
            Map<Integer, Integer> monthly = new HashMap<>();
            Calendar cal = Calendar.getInstance();
            int currentMonth = cal.get(Calendar.MONTH);
            int currentYear  = cal.get(Calendar.YEAR);
            // Init 6 months
            for (int i = 5; i >= 0; i--) {
                cal.set(currentYear, currentMonth - i, 1);
                monthly.put(cal.get(Calendar.MONTH), 0);
            }
            for (QueryDocumentSnapshot doc : snap) {
                Long created = doc.getLong("createdAt");
                if (created == null) continue;
                Calendar c = Calendar.getInstance();
                c.setTimeInMillis(created);
                int m = c.get(Calendar.MONTH);
                if (monthly.containsKey(m)) monthly.put(m, monthly.get(m) + 1);
            }

            // Build chart entries
            List<Entry> entries = new ArrayList<>();
            String[] labels = new String[6];
            String[] monthNames = {"Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"};
            cal = Calendar.getInstance();
            for (int i = 5; i >= 0; i--) {
                Calendar c2 = Calendar.getInstance();
                c2.add(Calendar.MONTH, -i);
                int idx = 5 - i;
                int m = c2.get(Calendar.MONTH);
                entries.add(new Entry(idx, monthly.getOrDefault(m, 0)));
                labels[idx] = monthNames[m];
            }

            LineDataSet ds = new LineDataSet(entries, "New Users");
            ds.setColor(Color.parseColor("#4FC3F7"));
            ds.setCircleColor(Color.parseColor("#4FC3F7"));
            ds.setLineWidth(2.5f);
            ds.setCircleRadius(5f);
            ds.setDrawCircleHole(false);
            ds.setValueTextSize(0f);
            ds.setMode(LineDataSet.Mode.CUBIC_BEZIER);
            ds.setDrawFilled(true);
            ds.setFillColor(Color.parseColor("#224FC3F7"));

            LineData data = new LineData(ds);
            userGrowthChart.setData(data);
            styleLineChart(userGrowthChart, labels);
            userGrowthChart.invalidate();
        });
    }

    private void buildFeatureUsageChart() {
        // Pull navigation_logs or derive from users' counters
        db.collection("users").get().addOnSuccessListener(snap -> {
            long indoorTotal = 0, outdoorTotal = 0, detectionTotal = 0;
            for (QueryDocumentSnapshot doc : snap) {
                Long n = doc.getLong("navigationCount");
                Long d = doc.getLong("objectsDetected");
                Long indoor = doc.getLong("indoorNavCount");
                Long outdoor = doc.getLong("outdoorNavCount");
                if (indoor  != null) indoorTotal   += indoor;
                if (outdoor != null) outdoorTotal  += outdoor;
                if (d       != null) detectionTotal+= d;
                // fallback: split navigationCount 40/60 if no specific fields
                if (n != null && indoor == null) {
                    indoorTotal  += (long)(n * 0.4);
                    outdoorTotal += (long)(n * 0.6);
                }
            }

            List<BarEntry> entries = new ArrayList<>();
            entries.add(new BarEntry(0, indoorTotal));
            entries.add(new BarEntry(1, outdoorTotal));
            entries.add(new BarEntry(2, detectionTotal));

            BarDataSet ds = new BarDataSet(entries, "Feature Usage");
            ds.setColors(
                Color.parseColor("#4FC3F7"),
                Color.parseColor("#26C6DA"),
                Color.parseColor("#AB47BC")
            );
            ds.setValueTextColor(Color.WHITE);
            ds.setValueTextSize(10f);

            BarData data = new BarData(ds);
            data.setBarWidth(0.6f);
            featureUsageChart.setData(data);

            // Style
            featureUsageChart.getDescription().setEnabled(false);
            featureUsageChart.getLegend().setEnabled(false);
            featureUsageChart.setDrawGridBackground(false);
            featureUsageChart.setDrawBorders(false);
            featureUsageChart.getAxisRight().setEnabled(false);
            featureUsageChart.getAxisLeft().setTextColor(Color.WHITE);
            featureUsageChart.getAxisLeft().setDrawGridLines(true);
            featureUsageChart.getAxisLeft().setGridColor(Color.parseColor("#333333"));

            XAxis xAxis = featureUsageChart.getXAxis();
            xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
            xAxis.setTextColor(Color.WHITE);
            xAxis.setDrawGridLines(false);
            xAxis.setGranularity(1f);
            xAxis.setValueFormatter(new IndexAxisValueFormatter(new String[]{"Indoor Nav","Outdoor Nav","Detection"}));
            featureUsageChart.setFitBars(true);
            featureUsageChart.invalidate();
        });
    }

    private void buildNavModePieChart() {
        db.collection("users").get().addOnSuccessListener(snap -> {
            float indoor = 0, outdoor = 0;
            for (QueryDocumentSnapshot doc : snap) {
                Long i = doc.getLong("indoorNavCount");
                Long o = doc.getLong("outdoorNavCount");
                Long n = doc.getLong("navigationCount");
                if (i != null) indoor  += i;
                if (o != null) outdoor += o;
                if (n != null && i == null) {
                    indoor  += n * 0.4f;
                    outdoor += n * 0.6f;
                }
            }
            if (indoor == 0 && outdoor == 0) { indoor = 40; outdoor = 60; }

            List<PieEntry> entries = new ArrayList<>();
            entries.add(new PieEntry(indoor,  "Indoor"));
            entries.add(new PieEntry(outdoor, "Outdoor"));

            PieDataSet ds = new PieDataSet(entries, "Navigation Mode");
            ds.setColors(Color.parseColor("#4FC3F7"), Color.parseColor("#AB47BC"));
            ds.setValueTextColor(Color.WHITE);
            ds.setValueTextSize(12f);
            ds.setSliceSpace(3f);

            PieData data = new PieData(ds);
            data.setValueFormatter(new PercentFormatter(navModePieChart));
            navModePieChart.setData(data);
            navModePieChart.setUsePercentValues(true);
            navModePieChart.getDescription().setEnabled(false);
            navModePieChart.setDrawHoleEnabled(true);
            navModePieChart.setHoleColor(Color.TRANSPARENT);
            navModePieChart.setHoleRadius(45f);
            navModePieChart.setCenterText("Nav\nMode");
            navModePieChart.setCenterTextColor(Color.WHITE);
            navModePieChart.setCenterTextSize(13f);
            navModePieChart.setTransparentCircleRadius(50f);
            Legend legend = navModePieChart.getLegend();
            legend.setTextColor(Color.WHITE);
            legend.setTextSize(12f);
            navModePieChart.invalidate();
        });
    }

    private void styleLineChart(LineChart chart, String[] labels) {
        chart.getDescription().setEnabled(false);
        chart.setTouchEnabled(true);
        chart.setDragEnabled(true);
        chart.setScaleEnabled(false);
        chart.setDrawGridBackground(false);
        chart.getLegend().setEnabled(false);
        XAxis xAxis = chart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setTextColor(Color.WHITE);
        xAxis.setDrawGridLines(false);
        xAxis.setValueFormatter(new IndexAxisValueFormatter(labels));
        xAxis.setGranularity(1f);
        chart.getAxisLeft().setTextColor(Color.WHITE);
        chart.getAxisLeft().setDrawGridLines(true);
        chart.getAxisLeft().setGridColor(Color.parseColor("#333333"));
        chart.getAxisRight().setEnabled(false);
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────
    private void observeNetworkState() {
        NetworkStateManager.getInstance(this)
            .getIsConnected()
            .observe(this, online -> {
                android.view.View banner = findViewById(R.id.offlineBanner);
                if (banner != null) {
                    banner.setVisibility(online ? android.view.View.GONE : android.view.View.VISIBLE);
                }
                if (online) loadDashboardData();
            });
    }

    private void showAdminInfo() {
        if (authManager.getCurrentUser() != null) {
            adminEmailText.setText(authManager.getCurrentUser().getEmail());
        }
    }

    private void updateRefreshTime() {
        String time = new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date());
        lastRefreshText.setText("Last updated: " + time);
    }

    private long getMonthStartMillis() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        return c.getTimeInMillis();
    }

    private void navigateTo(Class<?> cls) {
        startActivity(new Intent(this, cls));
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Are you sure you want to logout?")
            .setPositiveButton("Logout", (d, w) -> {
                hapticManager.vibrateSuccess();
                authManager.signOut();
                Intent intent = new Intent(this, LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void speak(String text) {
        if (voiceEnabled && voiceManager != null) voiceManager.speak(text);
    }

    private void showError(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (voiceManager != null) voiceManager.shutdown();
    }
}
