package com.winterfarmer.mysofalizer;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

public class SplashActivity extends Activity {

    private static final long SPLASH_DURATION_MS = 2400L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable launchMainRunnable = () -> {
        Intent intent = new Intent(SplashActivity.this, MainActivity.class);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Pastikan status bar & navigation bar menyatu gelap (#0D1117)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            Window window = getWindow();
            window.setStatusBarColor(0xFF0D1117);
            window.setNavigationBarColor(0xFF0D1117);
        }

        setContentView(R.layout.activity_splash);

        // Warnai "My " putih dan "SofaLizeR" oranye hangat
        TextView tvTitle = findViewById(R.id.tvSplashTitle);
        SpannableString titleSpan = new SpannableString("My SofaLizeR");
        titleSpan.setSpan(new ForegroundColorSpan(Color.parseColor("#F0F6FC")),
                0, 3, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        titleSpan.setSpan(new ForegroundColorSpan(Color.parseColor("#FF6B2B")),
                3, titleSpan.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        tvTitle.setText(titleSpan);

        // Animasi masuk lembut untuk judul & footer
        View brandContainer = findViewById(R.id.splashBrandContainer);
        View footer = findViewById(R.id.tvSplashFooter);

        float density = getResources().getDisplayMetrics().density;
        brandContainer.setAlpha(0f);
        brandContainer.setTranslationY(10f * density);
        brandContainer.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(700L)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        footer.setAlpha(0f);
        footer.animate()
                .alpha(1f)
                .setStartDelay(320L)
                .setDuration(600L)
                .start();

        handler.postDelayed(launchMainRunnable, SPLASH_DURATION_MS);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(launchMainRunnable);
        super.onDestroy();
    }
}
