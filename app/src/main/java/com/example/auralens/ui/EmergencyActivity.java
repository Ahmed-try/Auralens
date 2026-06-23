package com.example.auralens.ui;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.telephony.SmsManager;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.auralens.R;
import com.example.auralens.accessibility.HapticManager;
import com.example.auralens.accessibility.VoiceManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;

import java.util.Locale;

public class EmergencyActivity extends AppCompatActivity {

    private static final int SMS_PERMISSION_CODE = 201;
    private static final int CALL_PERMISSION_CODE = 202;
    private static final String PREFS_NAME = "auralens_user_prefs";

    private SharedPreferences prefs;
    private HapticManager hapticManager;
    private VoiceManager voiceManager;
    private FusedLocationProviderClient locationClient;

    // Contact config
    private TextInputEditText etContactName;
    private TextInputEditText etContactPhone;
    private MaterialButton btnSaveContact;

    // Current contact display
    private TextView tvContactName;
    private TextView tvContactPhone;

    // Action buttons
    private MaterialButton btnCallContact;
    private MaterialButton btnShareLocation;
    private MaterialButton btnCallEmergency;

    // GPS data
    private double lastLat = 0, lastLng = 0;
    private boolean hasLocation = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_emergency);

        prefs          = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        hapticManager  = HapticManager.getInstance(this);
        voiceManager   = VoiceManager.getInstance(this);
        locationClient = LocationServices.getFusedLocationProviderClient(this);

        bindViews();
        loadContact();
        setupListeners();
        fetchLocation();

        voiceManager.speak("Emergency Help. Your emergency contact is shown below.");
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        etContactName  = findViewById(R.id.etContactName);
        etContactPhone = findViewById(R.id.etContactPhone);
        btnSaveContact = findViewById(R.id.btnSaveContact);

        tvContactName  = findViewById(R.id.tvContactName);
        tvContactPhone = findViewById(R.id.tvContactPhone);

        btnCallContact    = findViewById(R.id.btnCallContact);
        btnShareLocation  = findViewById(R.id.btnShareLocation);
        btnCallEmergency  = findViewById(R.id.btnCallEmergency);
    }

    private void loadContact() {
        String name  = prefs.getString("emergency_contact_name", "");
        String phone = prefs.getString("emergency_contact_phone", "");

        etContactName.setText(name);
        etContactPhone.setText(phone);

        if (!TextUtils.isEmpty(name) && !TextUtils.isEmpty(phone)) {
            tvContactName.setText(name);
            tvContactPhone.setText(phone);
            btnCallContact.setEnabled(true);
            btnShareLocation.setEnabled(true);
        } else {
            tvContactName.setText("No contact set");
            tvContactPhone.setText("Add your emergency contact below");
            btnCallContact.setEnabled(false);
            btnShareLocation.setEnabled(false);
        }
    }

    private void setupListeners() {
        btnSaveContact.setOnClickListener(v -> saveContact());

        btnCallContact.setOnClickListener(v -> {
            String phone = prefs.getString("emergency_contact_phone", "");
            if (TextUtils.isEmpty(phone)) return;
            hapticManager.vibrateWarning();
            voiceManager.speak("Calling " + prefs.getString("emergency_contact_name", "your emergency contact"));
            dialNumber(phone);
        });

        btnShareLocation.setOnClickListener(v -> {
            hapticManager.vibrateWarning();
            sendLocationSMS();
        });

        btnCallEmergency.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                .setTitle("Call Emergency Services")
                .setMessage("This will call 115 (emergency services). Proceed?")
                .setPositiveButton("Call Now", (d, w) -> {
                    hapticManager.vibrateWarning();
                    voiceManager.speak("Calling emergency services");
                    dialNumber("115");
                })
                .setNegativeButton("Cancel", null)
                .show();
        });
    }

    private void saveContact() {
        String name  = etContactName.getText() != null ? etContactName.getText().toString().trim() : "";
        String phone = etContactPhone.getText() != null ? etContactPhone.getText().toString().trim() : "";

        if (TextUtils.isEmpty(name) || TextUtils.isEmpty(phone)) {
            Toast.makeText(this, "Enter both name and phone number", Toast.LENGTH_SHORT).show();
            return;
        }
        prefs.edit()
            .putString("emergency_contact_name", name)
            .putString("emergency_contact_phone", phone)
            .apply();

        hapticManager.vibrateSuccess();
        voiceManager.speak("Emergency contact saved: " + name);
        loadContact(); // refresh display
        Toast.makeText(this, "✓ Contact saved", Toast.LENGTH_SHORT).show();
    }

    private void dialNumber(String phone) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE)
                == PackageManager.PERMISSION_GRANTED) {
            Intent intent = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + phone));
            startActivity(intent);
        } else {
            ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.CALL_PHONE}, CALL_PERMISSION_CODE);
        }
    }

    private void sendLocationSMS() {
        String phone = prefs.getString("emergency_contact_phone", "");
        String name  = prefs.getString("emergency_contact_name", "contact");
        if (TextUtils.isEmpty(phone)) return;

        String locMsg;
        if (hasLocation) {
            locMsg = String.format(Locale.US,
                "EMERGENCY: I need help! My location: https://maps.google.com/?q=%.6f,%.6f",
                lastLat, lastLng);
        } else {
            locMsg = "EMERGENCY: I need help! I am using AuraLens navigation app. " +
                     "Location unavailable — please call me.";
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                == PackageManager.PERMISSION_GRANTED) {
            try {
                SmsManager sms = SmsManager.getDefault();
                sms.sendTextMessage(phone, null, locMsg, null, null);
                hapticManager.vibrateSuccess();
                voiceManager.speak("Location sent to " + name);
                Toast.makeText(this, "✓ Location sent to " + name, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "SMS failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        } else {
            ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.SEND_SMS}, SMS_PERMISSION_CODE);
        }
    }

    private void fetchLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            locationClient.getLastLocation().addOnSuccessListener(loc -> {
                if (loc != null) {
                    lastLat = loc.getLatitude();
                    lastLng = loc.getLongitude();
                    hasLocation = true;
                }
            });
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        if (code == SMS_PERMISSION_CODE  && granted) sendLocationSMS();
        if (code == CALL_PERMISSION_CODE && granted) {
            String phone = prefs.getString("emergency_contact_phone", "");
            if (!TextUtils.isEmpty(phone)) dialNumber(phone);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (voiceManager != null) voiceManager.shutdown();
    }
}
