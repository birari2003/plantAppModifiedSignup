package com.example.plantapp;

import android.content.Context;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.content.Intent;
import android.widget.Toast;
import android.widget.TextView;

import com.example.plantapp.utils.SessionManager;
import com.google.android.material.appbar.MaterialToolbar;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import android.content.SharedPreferences;

public class MainActivity extends AppCompatActivity {
    private MenuItem profileMenuItem;
    private MenuItem logoutMenuItem;
    private SessionManager session;
    private SharedPreferences pref;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        
        // Initialize session and preferences
        session = SessionManager.getInstance(this);
        pref = getSharedPreferences("PlantAppPrefs", Context.MODE_PRIVATE);
        
        // Set up toolbar
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        Objects.requireNonNull(getSupportActionBar()).setDisplayShowTitleEnabled(false);

        // Handle system window insets for immersive UI
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Animate UI elements
        animateViews();
        
        // Set up click listener for Get Started button
        findViewById(R.id.btnGetStarted).setOnClickListener(v -> {
            Intent intent;
            
            if (session.isLoggedIn()) {
                // If user is logged in, go directly to PlantDiagnosisActivity
                intent = new Intent(MainActivity.this, PlantDiagnosisActivity.class);
            } else {
                // If user is not logged in, go to LoginSignupActivity
                intent = new Intent(MainActivity.this, LoginSignupActivity.class);
            }
            startActivity(intent);
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        profileMenuItem = menu.findItem(R.id.action_profile);
        logoutMenuItem = menu.findItem(R.id.action_logout);
        
        // Update menu based on login status
        updateMenuItems();
        
        // Set click listener for profile icon
        View actionView = profileMenuItem.getActionView();
        if (actionView != null) {
            actionView.setOnClickListener(v -> onOptionsItemSelected(profileMenuItem));
        }
        
        return true;
    }
    
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        
        if (id == R.id.action_profile) {
            if (session.isLoggedIn()) {
                // Show profile options (logout will be visible if logged in)
                return true;
            } else {
                // Redirect to login screen
                startActivity(new Intent(this, LoginSignupActivity.class));
                return true;
            }
        } else if (id == R.id.action_logout) {
            // Handle logout
            session.logoutUser();
            updateMenuItems();
            Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show();
            
            // Restart activity to reflect changes
            finish();
            startActivity(getIntent());
            return true;
        }
        
        return super.onOptionsItemSelected(item);
    }
    
    // Constants for SharedPreferences keys
    private static final String PREF_NAME = "PlantAppPrefs";
    private static final String KEY_USER_NAME = "userName";
    
    private void updateMenuItems() {
        if (profileMenuItem != null && logoutMenuItem != null) {
            boolean isLoggedIn = session.isLoggedIn();
            
            // Show/hide logout option
            logoutMenuItem.setVisible(isLoggedIn);
            
            // Update profile icon to show first letter of username if logged in
            if (isLoggedIn) {
                // Get user's name from session
                String username = pref.getString(KEY_USER_NAME, "");
                if (!username.isEmpty()) {
                    String firstLetter = username.substring(0, 1).toUpperCase();
                    TextView textView = new TextView(this);
                    textView.setText(firstLetter);
                    textView.setTextSize(18);
                    textView.setTextColor(getResources().getColor(android.R.color.white));
                    profileMenuItem.setActionView(textView);
                    
                    // Make the text view clickable
                    textView.setOnClickListener(v -> onOptionsItemSelected(profileMenuItem));
                    return;
                }
            }
            
            // Reset to default icon if not logged in or username not available
            profileMenuItem.setIcon(R.drawable.ic_person);
            profileMenuItem.setActionView(null);
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        // Update menu items when returning to this activity
        if (profileMenuItem != null) {
            updateMenuItems();
        }
    }
    
    private void animateViews() {
        // Animate header
        View header = findViewById(R.id.header_layout);
        if (header != null) {
            Animation slideIn = AnimationUtils.loadAnimation(this, R.anim.slide_in_bottom);
            header.startAnimation(slideIn);
        }

        // Animate all CardViews with staggered effect
        List<View> cards = new ArrayList<>();
        ViewGroup rootView = findViewById(android.R.id.content);
        findCardViews(rootView, cards);

        for (View card : cards) {
            card.setAlpha(0f);
            card.setScaleX(0.9f);
            card.setScaleY(0.9f);
        }

        for (int i = 0; i < cards.size(); i++) {
            final View card = cards.get(i);
            card.postDelayed(() -> {
                card.animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(600)
                        .setInterpolator(AnimationUtils.loadInterpolator(
                                this, android.R.interpolator.fast_out_slow_in
                        ))
                        .start();
            }, 150 + (i * 150)); // nice staggered delay
        }

        // Animate "Get Started" button
        View getStartedBtn = findViewById(R.id.btnGetStarted);
        if (getStartedBtn != null) {
            getStartedBtn.setAlpha(0f);
            getStartedBtn.animate()
                    .alpha(1f)
                    .setStartDelay(1000)
                    .setDuration(1000)
                    .start();
        }
    }

    private void findCardViews(ViewGroup viewGroup, List<View> cardViews) {
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View child = viewGroup.getChildAt(i);

            if (child instanceof CardView) {
                cardViews.add(child);
            }

            if (child instanceof ViewGroup) {
                findCardViews((ViewGroup) child, cardViews);
            }
        }
    }

    // Removed duplicate onResume method
}
