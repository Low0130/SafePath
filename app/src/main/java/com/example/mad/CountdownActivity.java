package com.example.mad;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class CountdownActivity extends AppCompatActivity {
    private TextView tvCountdown;
    private Button btnCancel;
    private CountDownTimer countDownTimer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_countdown);

        tvCountdown = findViewById(R.id.tvCountdown);
        btnCancel = findViewById(R.id.btnCancel);

        btnCancel.setOnClickListener(v -> {
            cancelAction();
        });

        startCountdown();
    }

    private void startCountdown() {
        countDownTimer = new CountDownTimer(20000, 1000) { // 20 seconds total, 1 second interval
            public void onTick(long millisUntilFinished) {
                tvCountdown.setText(String.valueOf(millisUntilFinished / 1000));
            }

            public void onFinish() {
                // Timer finished, launch the automatic SOS action screen
                startActivity(new Intent(CountdownActivity.this, SosActivity.class));
                finish(); // Close this screen
            }
        }.start();
    }

    private void cancelAction() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        finish(); // Go back to the previous page
    }

    @Override
    protected void onDestroy() {
        // Ensure the timer is always cancelled when the activity is destroyed
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        super.onDestroy();
    }
}