package com.example.auralens.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.auralens.R;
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
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AnalyticsActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private SwipeRefreshLayout swipeRefresh;

    // KPI cards
    private TextView kpiTotalUsers, kpiTotalRoutes, kpiAvgNav, kpiObjectsDetected;

    // Charts
    private LineChart chartUserRegistrations;
    private PieChart  chartUserRoles;
    private BarChart  chartTopFeatures;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analytics);

        db = FirebaseFirestore.getInstance();

        bindViews();
        loadAnalytics();
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        swipeRefresh = findViewById(R.id.swipeRefresh);
        swipeRefresh.setOnRefreshListener(this::loadAnalytics);

        kpiTotalUsers       = findViewById(R.id.kpiTotalUsers);
        kpiTotalRoutes      = findViewById(R.id.kpiTotalRoutes);
        kpiAvgNav           = findViewById(R.id.kpiAvgNav);
        kpiObjectsDetected  = findViewById(R.id.kpiObjectsDetected);

        chartUserRegistrations = findViewById(R.id.chartUserRegistrations);
        chartUserRoles         = findViewById(R.id.chartUserRoles);
        chartTopFeatures       = findViewById(R.id.chartTopFeatures);
    }

    private void loadAnalytics() {
        db.collection("users").get()
                .addOnSuccessListener(snap -> {
                    int total = snap.size();
                    long totalNav = 0, totalDet = 0, adminCount = 0, indoorTotal = 0, outdoorTotal = 0;

                    // Monthly buckets for registration chart (12 months)
                    Map<Integer, Integer> monthlyReg = new HashMap<>();
                    for (int i = 0; i < 12; i++) monthlyReg.put(i, 0);

                    for (QueryDocumentSnapshot doc : snap) {
                        Long n  = doc.getLong("navigationCount");
                        Long d  = doc.getLong("objectsDetected");
                        Long in = doc.getLong("indoorNavCount");
                        Long ou = doc.getLong("outdoorNavCount");
                        Long ca = doc.getLong("createdAt");

                        if (n  != null) totalNav  += n;
                        if (d  != null) totalDet  += d;
                        if (in != null) indoorTotal  += in;
                        if (ou != null) outdoorTotal += ou;
                        if (n  != null && in == null) {
                            indoorTotal  += (long)(n * 0.4);
                            outdoorTotal += (long)(n * 0.6);
                        }
                        String role = doc.getString("role");
                        if ("admin".equals(role)) adminCount++;

                        if (ca != null) {
                            Calendar c = Calendar.getInstance();
                            c.setTimeInMillis(ca);
                            int m = c.get(Calendar.MONTH);
                            monthlyReg.put(m, monthlyReg.getOrDefault(m, 0) + 1);
                        }
                    }

                    // KPIs
                    kpiTotalUsers.setText(String.valueOf(total));
                    kpiAvgNav.setText(total > 0 ? String.valueOf(totalNav / total) : "0");
                    kpiObjectsDetected.setText(String.valueOf(totalDet));

                    // Charts
                    buildRegistrationChart(monthlyReg);
                    buildUserRolesPie((int) adminCount, total - (int) adminCount);
                    buildFeaturesChart(indoorTotal, outdoorTotal, totalDet);

                    swipeRefresh.setRefreshing(false);
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    swipeRefresh.setRefreshing(false);
                });

        db.collection("routes").get()
                .addOnSuccessListener(snap -> kpiTotalRoutes.setText(String.valueOf(snap.size())))
                .addOnFailureListener(e -> kpiTotalRoutes.setText("–"));
    }

    private void buildRegistrationChart(Map<Integer, Integer> monthly) {
        String[] labels = {"Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"};
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            entries.add(new Entry(i, monthly.getOrDefault(i, 0)));
        }
        LineDataSet ds = new LineDataSet(entries, "Registrations");
        ds.setColor(Color.parseColor("#4FC3F7"));
        ds.setCircleColor(Color.parseColor("#4FC3F7"));
        ds.setLineWidth(2f);
        ds.setCircleRadius(4f);
        ds.setDrawCircleHole(false);
        ds.setValueTextSize(0f);
        ds.setMode(LineDataSet.Mode.CUBIC_BEZIER);
        ds.setDrawFilled(true);
        ds.setFillColor(Color.parseColor("#224FC3F7"));

        chartUserRegistrations.setData(new LineData(ds));
        styleLineChart(chartUserRegistrations, labels);
        chartUserRegistrations.invalidate();
    }

    private void buildUserRolesPie(int admins, int users) {
        List<PieEntry> entries = new ArrayList<>();
        if (admins > 0) entries.add(new PieEntry(admins, "Admins"));
        if (users  > 0) entries.add(new PieEntry(users,  "Users"));
        if (entries.isEmpty()) entries.add(new PieEntry(1, "No Data"));

        PieDataSet ds = new PieDataSet(entries, "");
        ds.setColors(Color.parseColor("#AB47BC"), Color.parseColor("#4FC3F7"));
        ds.setValueTextColor(Color.WHITE);
        ds.setValueTextSize(12f);
        ds.setSliceSpace(3f);

        PieData data = new PieData(ds);
        data.setValueFormatter(new PercentFormatter(chartUserRoles));
        chartUserRoles.setData(data);
        chartUserRoles.setUsePercentValues(true);
        chartUserRoles.getDescription().setEnabled(false);
        chartUserRoles.setDrawHoleEnabled(true);
        chartUserRoles.setHoleColor(Color.TRANSPARENT);
        chartUserRoles.setHoleRadius(40f);
        chartUserRoles.setCenterText("Roles");
        chartUserRoles.setCenterTextColor(Color.WHITE);
        chartUserRoles.setCenterTextSize(12f);
        Legend leg = chartUserRoles.getLegend();
        leg.setTextColor(Color.WHITE);
        chartUserRoles.invalidate();
    }

    private void buildFeaturesChart(long indoor, long outdoor, long detection) {
        List<BarEntry> entries = new ArrayList<>();
        entries.add(new BarEntry(0, indoor));
        entries.add(new BarEntry(1, outdoor));
        entries.add(new BarEntry(2, detection));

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
        chartTopFeatures.setData(data);

        chartTopFeatures.getDescription().setEnabled(false);
        chartTopFeatures.getLegend().setEnabled(false);
        chartTopFeatures.setDrawGridBackground(false);
        chartTopFeatures.getAxisRight().setEnabled(false);
        chartTopFeatures.getAxisLeft().setTextColor(Color.WHITE);
        chartTopFeatures.getAxisLeft().setGridColor(Color.parseColor("#333333"));

        XAxis x = chartTopFeatures.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setTextColor(Color.WHITE);
        x.setDrawGridLines(false);
        x.setGranularity(1f);
        x.setValueFormatter(new IndexAxisValueFormatter(
                new String[]{"Indoor Nav", "Outdoor Nav", "Obj. Detect."}));
        chartTopFeatures.setFitBars(true);
        chartTopFeatures.invalidate();
    }

    private void styleLineChart(LineChart chart, String[] labels) {
        chart.getDescription().setEnabled(false);
        chart.setTouchEnabled(true);
        chart.setDragEnabled(true);
        chart.setScaleEnabled(false);
        chart.setDrawGridBackground(false);
        chart.getLegend().setEnabled(false);
        XAxis x = chart.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setTextColor(Color.WHITE);
        x.setDrawGridLines(false);
        x.setValueFormatter(new IndexAxisValueFormatter(labels));
        x.setGranularity(1f);
        chart.getAxisLeft().setTextColor(Color.WHITE);
        chart.getAxisLeft().setGridColor(Color.parseColor("#333333"));
        chart.getAxisRight().setEnabled(false);
    }
}