package com.example.mad; // Or your package name

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SosActivity extends AppCompatActivity {

    private TextView tvLocationStatus, tvSosMessageEnglish, tvLanguageNameLocal, tvSosMessageTranslated;
    private Button btnToggleSpeaking;
    private TextToSpeech tts;
    private FusedLocationProviderClient fusedLocationClient;
    private Map<String, String> countryToLanguageMap = new HashMap<>();
    private Map<String, String> languageCodeToNameMap = new HashMap<>();

    // Looping and Volume Logic
    private final Handler speechHandler = new Handler(Looper.getMainLooper());
    private Runnable speechRunnable;
    private boolean isSpeakingLoopActive = false;
    private boolean isNextSpeechEnglish = false;
    private String englishText;
    private String translatedText;
    private String localLangCode;
    private AudioManager audioManager;
    private int originalVolume;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sos);

        tvLocationStatus = findViewById(R.id.tvLocationStatus);
        tvSosMessageEnglish = findViewById(R.id.tvSosMessageEnglish);
        tvLanguageNameLocal = findViewById(R.id.tvLanguageNameLocal);
        tvSosMessageTranslated = findViewById(R.id.tvSosMessageTranslated);
        btnToggleSpeaking = findViewById(R.id.btnToggleSpeaking);

        // --- NEW TOGGLE LOGIC ---
        btnToggleSpeaking.setOnClickListener(v -> {
            if (isSpeakingLoopActive) {
                stopSpeechLoop();
            } else {
                startSpeechLoop();
            }
        });

        setupVolumeControl();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        initializeMaps();
        initializeTTS();
        initiateAutomaticSos();
    }

    private void initiateAutomaticSos() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Location permission not granted.", Toast.LENGTH_LONG).show(); return;
        }
        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null) {
                determineLanguageAndProceed(location);
            } else {
                tvLocationStatus.setText("Could not get location. Using default language.");
                translateAndStartLoop(TranslateLanguage.ENGLISH);
            }
        });
    }

    private void determineLanguageAndProceed(Location location) {
        Geocoder geocoder = new Geocoder(this, Locale.getDefault());
        try {
            List<Address> addresses = geocoder.getFromLocation(location.getLatitude(), location.getLongitude(), 1);
            if (addresses == null || addresses.isEmpty()) throw new IOException("No address found");
            Address address = addresses.get(0);
            String countryCode = address.getCountryCode();
            String countryName = address.getCountryName();

            String targetLanguage = countryToLanguageMap.getOrDefault(countryCode, TranslateLanguage.ENGLISH);
            String languageName = languageCodeToNameMap.getOrDefault(targetLanguage, "English").toUpperCase();

            tvLocationStatus.setText("Location: " + countryName);
            tvLanguageNameLocal.setText(languageName);
            translateAndStartLoop(targetLanguage);
        } catch (IOException e) {
            Log.e("Geocoder", "Failed to get country from location", e);
            tvLocationStatus.setText("Location unavailable. Using default language.");
            translateAndStartLoop(TranslateLanguage.ENGLISH);
        }
    }

    private void translateAndStartLoop(String targetLangCode) {
        SharedPreferences prefs = getSharedPreferences("SafePathPrefs", MODE_PRIVATE);
        this.englishText = prefs.getString("emergency_message", "I have been in an accident. Please send help.");
        this.localLangCode = targetLangCode;
        tvSosMessageEnglish.setText(englishText);

        if (targetLangCode.equals(TranslateLanguage.ENGLISH)) {
            this.translatedText = this.englishText;
            tvSosMessageTranslated.setText(this.translatedText);
            startSpeechLoop();
            return;
        }

        TranslatorOptions options = new TranslatorOptions.Builder().setSourceLanguage(TranslateLanguage.ENGLISH).setTargetLanguage(targetLangCode).build();
        final Translator translator = Translation.getClient(options);

        translator.downloadModelIfNeeded(new DownloadConditions.Builder().build())
                .addOnSuccessListener(v -> translator.translate(englishText)
                        .addOnSuccessListener(translatedTextResult -> {
                            this.translatedText = translatedTextResult;
                            tvSosMessageTranslated.setText(this.translatedText);
                            startSpeechLoop();
                        })
                        .addOnFailureListener(e -> tvSosMessageTranslated.setText("Translation failed.")))
                .addOnFailureListener(e -> tvSosMessageTranslated.setText("Model download failed."));
    }

    // --- MODIFIED SPEECH LOOP METHODS ---
    private void startSpeechLoop() {
        if (isSpeakingLoopActive) return; // Prevent multiple loops
        isSpeakingLoopActive = true;
        btnToggleSpeaking.setText("Stop Speaking");
        btnToggleSpeaking.setVisibility(View.VISIBLE);

        speechRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isSpeakingLoopActive) return;
                if (isNextSpeechEnglish) {
                    speakMessage(englishText, TranslateLanguage.ENGLISH);
                } else {
                    speakMessage(translatedText, localLangCode);
                }
                isNextSpeechEnglish = !isNextSpeechEnglish;
                speechHandler.postDelayed(this, 5000);
            }
        };
        speechHandler.post(speechRunnable); // Start the first iteration immediately
    }

    private void stopSpeechLoop() {
        if (!isSpeakingLoopActive) return;
        isSpeakingLoopActive = false;
        btnToggleSpeaking.setText("Continue Speaking");
        speechHandler.removeCallbacks(speechRunnable);
        if (tts != null) tts.stop();
    }

    // --- HELPER AND LIFECYCLE METHODS (MOSTLY UNCHANGED) ---
    private void initializeTTS() {
        tts = new TextToSpeech(this, status -> {
            if (status != TextToSpeech.SUCCESS) Log.e("TTS", "Initialization failed.");
        });
    }

    private void speakMessage(String textToSpeak, String langCode) {
        Locale locale = new Locale(langCode);
        tts.setLanguage(locale);
        tts.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, null);
    }

    private void setupVolumeControl() {
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            originalVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            int maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxVolume, 0);
        }
    }

    private void initializeMaps() {
        countryToLanguageMap.put("ES", TranslateLanguage.SPANISH);
        countryToLanguageMap.put("FR", TranslateLanguage.FRENCH);
        countryToLanguageMap.put("DE", TranslateLanguage.GERMAN);
        countryToLanguageMap.put("IT", TranslateLanguage.ITALIAN);
        countryToLanguageMap.put("JP", TranslateLanguage.JAPANESE);
        countryToLanguageMap.put("CN", TranslateLanguage.CHINESE);
        countryToLanguageMap.put("MY", TranslateLanguage.MALAY);

        languageCodeToNameMap.put(TranslateLanguage.SPANISH, "Spanish");
        languageCodeToNameMap.put(TranslateLanguage.FRENCH, "French");
        languageCodeToNameMap.put(TranslateLanguage.GERMAN, "German");
        languageCodeToNameMap.put(TranslateLanguage.ITALIAN, "Italian");
        languageCodeToNameMap.put(TranslateLanguage.JAPANESE, "Japanese");
        languageCodeToNameMap.put(TranslateLanguage.CHINESE, "Chinese");
        languageCodeToNameMap.put(TranslateLanguage.MALAY, "Malay");
        languageCodeToNameMap.put(TranslateLanguage.ENGLISH, "English");
    }

    @Override
    protected void onDestroy() {
        if (audioManager != null) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, originalVolume, 0);
        }
        stopSpeechLoop(); // Ensure callbacks are removed
        if (tts != null) {
            tts.shutdown();
        }
        super.onDestroy();
    }
}