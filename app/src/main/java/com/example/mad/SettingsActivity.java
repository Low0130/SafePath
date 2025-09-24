package com.example.mad;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class SettingsActivity extends AppCompatActivity {
    private EditText etEmergencyMessage;
    private static final String PREFS_NAME = "SafePathPrefs";
    private static final String MESSAGE_KEY = "emergency_message";
    private static final String DEFAULT_MESSAGE = "I've been in an accident. Please send help to my location.";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        etEmergencyMessage = findViewById(R.id.etEmergencyMessage);
        Button btnSave = findViewById(R.id.btnSaveMessage);

        loadMessage();

        btnSave.setOnClickListener(v -> saveMessage());
    }

    private void loadMessage() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String message = prefs.getString(MESSAGE_KEY, DEFAULT_MESSAGE);
        etEmergencyMessage.setText(message);
    }

    private void saveMessage() {
        SharedPreferences.Editor editor = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit();
        editor.putString(MESSAGE_KEY, etEmergencyMessage.getText().toString());
        editor.apply();
        Toast.makeText(this, "Message Saved!", Toast.LENGTH_SHORT).show();
        finish(); // Go back to the previous screen
    }
}