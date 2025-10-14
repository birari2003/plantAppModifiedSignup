package com.example.plantapp;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonArrayRequest;
import com.android.volley.toolbox.Volley;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.example.plantapp.utils.SessionManager;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonArrayRequest;
import com.android.volley.toolbox.Volley;

import com.example.plantapp.ApiClient;
import com.example.plantapp.utils.SessionManager;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class HistoryActivity extends AppCompatActivity implements HistoryAdapter.OnItemClickListener {

    private RecyclerView recyclerView;
    private SwipeRefreshLayout swipeRefreshLayout;
    private HistoryAdapter adapter;
    private List<HistoryItem> historyList = new ArrayList<>();
    private ProgressDialog progressDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        recyclerView = findViewById(R.id.recycler_history);
        swipeRefreshLayout = findViewById(R.id.swipe_refresh);
        ImageButton btnBack = findViewById(R.id.btn_back);
        
        // Set title in the action bar if needed
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Diagnosis History");
        }
        
        btnBack.setOnClickListener(v -> finish());

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HistoryAdapter(historyList, this);
        recyclerView.setAdapter(adapter);

        swipeRefreshLayout.setOnRefreshListener(this::loadHistory);

        loadHistory();
    }

    private void loadHistory() {
        // Show loading state
        if (progressDialog == null) {
            progressDialog = new ProgressDialog(this);
            progressDialog.setMessage("Loading history...");
            progressDialog.setCancelable(false);
        }
        progressDialog.show();

        // Get current user ID from session
        SessionManager session = SessionManager.getInstance(this);
        int userId = session.getUserId();
        
        if (userId == -1) {
            progressDialog.dismiss();
            Toast.makeText(this, "Please log in to view history", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        
        // Build the URL
        String baseUrl = ApiClient.getAuthBaseUrl().replace("/api/auth", "");
        String url = baseUrl + "/api/history/" + userId;
        Log.d("HistoryDebug", "Loading history from: " + url);

        // Create request queue
        RequestQueue queue = Volley.newRequestQueue(this);
        
        // Get auth token
        String token = SessionManager.getInstance(this).getAuthToken();
        if (TextUtils.isEmpty(token)) {
            progressDialog.dismiss();
            Toast.makeText(this, "Authentication required", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        // Create request with authentication
        JsonArrayRequest request = new JsonArrayRequest(
            Request.Method.GET, 
            url, 
            null,
            response -> {
                try {
                    Log.d("HistoryDebug", "Response received: " + response.toString());
                    
                    // Clear existing data
                    historyList.clear();
                    
                    // Parse response
                    for (int i = 0; i < response.length(); i++) {
                        JSONObject obj = response.getJSONObject(i);
                        Log.d("HistoryDebug", "Parsing item: " + obj.toString());
                        
                        try {
                            HistoryItem item = new HistoryItem(
                                obj.getInt("id"),
                                obj.getInt("user_id"),
                                obj.optString("leaf_name", "Unknown Plant"),
                                obj.optString("disease_name", "Not specified"),
                                obj.optString("remedies", "No remedies suggested"),
                                obj.optString("checked_at", "Unknown date")
                            );
                            historyList.add(item);
                        } catch (Exception e) {
                            Log.e("HistoryError", "Error creating history item: " + e.getMessage(), e);
                        }
                    }
                    
                    // Update UI
                    runOnUiThread(() -> {
                        if (historyList.isEmpty()) {
                            Toast.makeText(HistoryActivity.this, "No history found", Toast.LENGTH_SHORT).show();
                        } else {
                            adapter.notifyDataSetChanged();
                        }
                    });
                    
                } catch (JSONException e) {
                    Log.e("HistoryError", "Error parsing JSON: " + e.getMessage(), e);
                    runOnUiThread(() -> 
                        Toast.makeText(HistoryActivity.this, "Error loading history data", Toast.LENGTH_SHORT).show()
                    );
                } finally {
                    runOnUiThread(() -> {
                        if (swipeRefreshLayout != null) {
                            swipeRefreshLayout.setRefreshing(false);
                        }
                        if (progressDialog != null && progressDialog.isShowing()) {
                            progressDialog.dismiss();
                        }
                    });
                }
            },
            error -> {
                final String finalErrorMsg;
                if (error.networkResponse != null) {
                    int statusCode = error.networkResponse.statusCode;
                    if (statusCode == 401) {
                        finalErrorMsg = "Session expired. Please login again.";
                        // Handle session expiration
                        SessionManager.getInstance(HistoryActivity.this).logout();
                        startActivity(new Intent(HistoryActivity.this, LoginSignupActivity.class));
                        finish();
                    } else {
                        finalErrorMsg = "Failed to load history (" + statusCode + ")";
                    }
                } else {
                    finalErrorMsg = "Failed to load history";
                }
                
                Log.e("HistoryError", finalErrorMsg, error);
                
                runOnUiThread(() -> {
                    Toast.makeText(HistoryActivity.this, finalErrorMsg, Toast.LENGTH_LONG).show();
                    
                    if (swipeRefreshLayout != null) {
                        swipeRefreshLayout.setRefreshing(false);
                    }
                    if (progressDialog != null && progressDialog.isShowing()) {
                        progressDialog.dismiss();
                    }
                });
            }
        ) {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();
                String token = SessionManager.getInstance(HistoryActivity.this).getAuthToken();
                if (token != null && !token.isEmpty()) {
                    headers.put("Authorization", "Bearer " + token);
                }
                return headers;
            }
        };

        // Add the request to the RequestQueue.
        request.setRetryPolicy(new DefaultRetryPolicy(
            10000,
            DefaultRetryPolicy.DEFAULT_MAX_RETRIES,
            DefaultRetryPolicy.DEFAULT_BACKOFF_MULT));
            
        queue.add(request);
    }

    @Override
    public void onItemClick(HistoryItem item) {
        // Handle item click here
        Toast.makeText(this, "Selected: " + item.getLeafName(), Toast.LENGTH_SHORT).show();
    }
}
