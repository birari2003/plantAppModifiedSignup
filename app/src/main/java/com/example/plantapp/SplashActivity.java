package com.example.plantapp;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plantapp.utils.SessionManager;
import com.example.plantapp.ApiClient;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.splash_screen);

        ImageView logo = findViewById(R.id.splash_logo);
        TextView title = findViewById(R.id.splash_title);
        TextView tag = findViewById(R.id.splash_tag);

        // Check if user is already logged in
        SessionManager session = SessionManager.getInstance(this);
        final boolean isLoggedIn = session.isLoggedIn();

        // Load animations
        Animation logoAnim = AnimationUtils.loadAnimation(this, R.anim.fade_in_zoom);
        Animation textAnim = AnimationUtils.loadAnimation(this, R.anim.slide_up_slow);

        // Start logo animation
        logo.startAnimation(logoAnim);
        
        // Set auth token if user is logged in
        if (isLoggedIn) {
            String token = session.getAuthToken();
            if (!token.isEmpty()) {
                ApiClient.setAuthToken(token);
                Log.d("SplashActivity", "Restored auth token for user: " + session.getUserEmail());
            }
        }

        // After logo animation ends → show text
        logoAnim.setAnimationListener(new Animation.AnimationListener() {
            @Override
            public void onAnimationStart(Animation animation) {}

            @Override
            public void onAnimationEnd(Animation animation) {
                // Start text animations after a delay
                new Handler().postDelayed(() -> {
                    title.setVisibility(View.VISIBLE);
                    title.startAnimation(textAnim);

                    tag.setVisibility(View.VISIBLE);
                    tag.startAnimation(textAnim);
                    
                    // Always navigate to MainActivity
                    new Handler().postDelayed(() -> {
                        Intent intent = new Intent(SplashActivity.this, MainActivity.class);
                        startActivity(intent);
                        finish();
                    }, 1000); // Additional delay after animation
                }, 500);
            }

            @Override
            public void onAnimationRepeat(Animation animation) {}
        });
    }
}
