package com.example.auralens.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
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
import com.example.auralens.data.User;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class UserManagementActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private HapticManager hapticManager;

    private RecyclerView recyclerView;
    private UserAdapter adapter;
    private SwipeRefreshLayout swipeRefresh;
    private EditText searchInput;
    private TextView userCountText;
    private ChipGroup filterChips;

    private final List<UserItem> allUsers   = new ArrayList<>();
    private final List<UserItem> filtered   = new ArrayList<>();
    private String currentFilter = "all";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_management);

        db            = FirebaseFirestore.getInstance();
        hapticManager = HapticManager.getInstance(this);

        bindViews();
        setupSearch();
        setupFilters();
        loadUsers();
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        userCountText = findViewById(R.id.userCountText);
        recyclerView  = findViewById(R.id.usersRecyclerView);
        swipeRefresh  = findViewById(R.id.swipeRefresh);
        searchInput   = findViewById(R.id.searchInput);
        filterChips   = findViewById(R.id.filterChips);

        adapter = new UserAdapter(filtered, this::onUserAction);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        swipeRefresh.setOnRefreshListener(this::loadUsers);
    }

    private void setupSearch() {
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilter(currentFilter, s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void setupFilters() {
        filterChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) { currentFilter = "all"; }
            else {
                int id = checkedIds.get(0);
                Chip chip = group.findViewById(id);
                if (chip != null) {
                    String tag = (String) chip.getTag();
                    currentFilter = tag != null ? tag : "all";
                }
            }
            applyFilter(currentFilter, searchInput.getText().toString());
        });
    }

    private void loadUsers() {
        db.collection("users")
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener(snap -> {
                allUsers.clear();
                for (QueryDocumentSnapshot doc : snap) {
                    UserItem item = new UserItem();
                    item.userId    = doc.getId();
                    item.email     = doc.getString("email");
                    item.role      = doc.getString("role");
                    item.status    = doc.getString("status"); // "active" | "banned"
                    item.createdAt = doc.getLong("createdAt");
                    item.lastLogin = doc.getLong("lastLoginAt");
                    item.navCount  = doc.getLong("navigationCount");
                    item.detCount  = doc.getLong("objectsDetected");
                    allUsers.add(item);
                }
                applyFilter(currentFilter, searchInput.getText().toString());
                userCountText.setText(allUsers.size() + " total users");
                swipeRefresh.setRefreshing(false);
            })
            .addOnFailureListener(e -> {
                Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                swipeRefresh.setRefreshing(false);
            });
    }

    private void applyFilter(String filter, String query) {
        filtered.clear();
        String q = query.toLowerCase().trim();
        for (UserItem u : allUsers) {
            boolean matchFilter = "all".equals(filter)
                || (filter.equals("admin")  && "admin".equals(u.role))
                || (filter.equals("user")   && !"admin".equals(u.role))
                || (filter.equals("banned") && "banned".equals(u.status));
            boolean matchSearch = q.isEmpty()
                || (u.email != null && u.email.toLowerCase().contains(q))
                || (u.userId != null && u.userId.toLowerCase().contains(q));
            if (matchFilter && matchSearch) filtered.add(u);
        }
        adapter.notifyDataSetChanged();
        userCountText.setText(filtered.size() + " / " + allUsers.size() + " users");
    }

    private void onUserAction(UserItem user) {
        String banLabel = "banned".equals(user.status) ? "Unban User" : "Ban User";
        String roleLabel = "admin".equals(user.role) ? "Demote to User" : "Promote to Admin";

        String[] options = {
            "View Details",
            roleLabel,
            banLabel,
            "Delete User"
        };
        new AlertDialog.Builder(this)
            .setTitle(user.email)
            .setItems(options, (dialog, which) -> {
                switch (which) {
                    case 0: showUserDetails(user);    break;
                    case 1: toggleAdminRole(user);    break;
                    case 2: toggleBanStatus(user);    break;
                    case 3: confirmDeleteUser(user);  break;
                }
            })
            .show();
    }

    private void showUserDetails(UserItem u) {
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault());
        String created  = u.createdAt != null ? sdf.format(new Date(u.createdAt)) : "Unknown";
        String lastSeen = u.lastLogin != null  ? sdf.format(new Date(u.lastLogin)) : "Never";
        long nav = u.navCount  != null ? u.navCount  : 0;
        long det = u.detCount  != null ? u.detCount  : 0;

        String msg =
            "Email: " + u.email + "\n" +
            "User ID: " + u.userId + "\n" +
            "Role: " + u.role + "\n" +
            "Status: " + (u.status != null ? u.status : "active") + "\n" +
            "Registered: " + created + "\n" +
            "Last Active: " + lastSeen + "\n" +
            "Navigations: " + nav + "\n" +
            "Objects Detected: " + det;

        new AlertDialog.Builder(this)
            .setTitle("User Details")
            .setMessage(msg)
            .setPositiveButton("Close", null)
            .show();
    }

    private void toggleAdminRole(UserItem u) {
        String newRole = "admin".equals(u.role) ? "user" : "admin";
        String msg = "admin".equals(newRole) ? "Promote to admin?" : "Demote to regular user?";
        new AlertDialog.Builder(this)
            .setTitle("Change Role")
            .setMessage(msg)
            .setPositiveButton("Confirm", (d, w) -> {
                db.collection("users").document(u.userId)
                    .update("role", newRole)
                    .addOnSuccessListener(v -> {
                        u.role = newRole;
                        adapter.notifyDataSetChanged();
                        hapticManager.vibrateSuccess();
                        Toast.makeText(this, "Role updated to " + newRole, Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> showError(e.getMessage()));
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void toggleBanStatus(UserItem u) {
        boolean isBanned = "banned".equals(u.status);
        String newStatus = isBanned ? "active" : "banned";
        String msg = isBanned ? "Unban this user?" : "Ban this user? They will be unable to login.";
        new AlertDialog.Builder(this)
            .setTitle(isBanned ? "Unban User" : "Ban User")
            .setMessage(msg)
            .setPositiveButton("Confirm", (d, w) -> {
                db.collection("users").document(u.userId)
                    .update("status", newStatus)
                    .addOnSuccessListener(v -> {
                        u.status = newStatus;
                        adapter.notifyDataSetChanged();
                        hapticManager.vibrateSuccess();
                        Toast.makeText(this, "User " + newStatus, Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> showError(e.getMessage()));
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void confirmDeleteUser(UserItem u) {
        new AlertDialog.Builder(this)
            .setTitle("Delete User")
            .setMessage("Permanently delete " + u.email + "? This cannot be undone.")
            .setPositiveButton("Delete", (d, w) -> {
                db.collection("users").document(u.userId)
                    .delete()
                    .addOnSuccessListener(v -> {
                        allUsers.remove(u);
                        applyFilter(currentFilter, searchInput.getText().toString());
                        hapticManager.vibrateWarning();
                        Toast.makeText(this, "User deleted", Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> showError(e.getMessage()));
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showError(String msg) {
        Toast.makeText(this, "Error: " + msg, Toast.LENGTH_SHORT).show();
    }

    // ─── Data Model ───────────────────────────────────────────────────────────
    public static class UserItem {
        String userId, email, role, status;
        Long createdAt, lastLogin, navCount, detCount;
    }

    // ─── Adapter ──────────────────────────────────────────────────────────────
    static class UserAdapter extends RecyclerView.Adapter<UserAdapter.VH> {
        interface OnActionListener { void onAction(UserItem user); }
        private final List<UserItem> items;
        private final OnActionListener listener;

        UserAdapter(List<UserItem> items, OnActionListener listener) {
            this.items    = items;
            this.listener = listener;
        }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_user, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            UserItem u = items.get(pos);
            h.emailText.setText(u.email != null ? u.email : "Unknown");
            h.roleText.setText(u.role  != null ? u.role  : "user");
            h.statusText.setText("banned".equals(u.status) ? "🚫 Banned" : "✓ Active");
            h.statusText.setTextColor("banned".equals(u.status)
                ? 0xFFFF5252 : 0xFF69F0AE);
            boolean isAdmin = "admin".equals(u.role);
            h.avatar.setBackgroundResource(isAdmin ? R.drawable.ic_admin : R.drawable.ic_person);
            if (u.navCount != null) h.navText.setText("Nav: " + u.navCount);
            h.itemView.setOnClickListener(v -> listener.onAction(u));
        }

        @Override public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            TextView emailText, roleText, statusText, navText;
            ImageView avatar;
            VH(@NonNull View v) {
                super(v);
                emailText  = v.findViewById(R.id.userEmail);
                roleText   = v.findViewById(R.id.userRole);
                statusText = v.findViewById(R.id.userStatus);
                navText    = v.findViewById(R.id.userNavCount);
                avatar     = v.findViewById(R.id.userAvatar);
            }
        }
    }
}
