package com.example.plantapp;

import android.content.Intent;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.*;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

import androidx.appcompat.app.AppCompatActivity;

import com.example.plantapp.ApiClient;

import org.json.JSONObject;
import org.json.JSONException;

import com.example.plantapp.utils.SessionManager;

import java.io.IOException;

import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class LoginSignupActivity extends AppCompatActivity {

    private boolean isLogin = true;
    private EditText etName, etEmail, etPassword, etContactNo, etDOB;
    private Spinner spinnerGender;
    private TextView btnLogin, btnSignup, tvTitle, tvSubtitle;
    private Button btnSubmit;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login_signup);

        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etContactNo = findViewById(R.id.etContactNo);
        etDOB = findViewById(R.id.etDOB);
        spinnerGender = findViewById(R.id.spinnerGender);
        btnLogin = findViewById(R.id.btnLogin);
        btnSignup = findViewById(R.id.btnSignup);
        btnSubmit = findViewById(R.id.btnSubmit);
        tvTitle = findViewById(R.id.tvTitle);
        tvSubtitle = findViewById(R.id.tvSubtitle);
        
        // Set up date picker for DOB field
        final Calendar myCalendar = Calendar.getInstance();
        
        DatePickerDialog.OnDateSetListener date = (view, year, monthOfYear, dayOfMonth) -> {
            myCalendar.set(Calendar.YEAR, year);
            myCalendar.set(Calendar.MONTH, monthOfYear);
            myCalendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);
            
            String myFormat = "yyyy-MM-dd"; // Format as required by your API
            SimpleDateFormat sdf = new SimpleDateFormat(myFormat, Locale.US);
            etDOB.setText(sdf.format(myCalendar.getTime()));
        };
        
        etDOB.setOnClickListener(v -> {
            // Show DatePickerDialog with current date as default
            new DatePickerDialog(LoginSignupActivity.this, date,
                    myCalendar.get(Calendar.YEAR),
                    myCalendar.get(Calendar.MONTH),
                    myCalendar.get(Calendar.DAY_OF_MONTH)).show();
        });
        
        // Setup gender spinner
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(this,
                R.array.gender_array, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerGender.setAdapter(adapter);

        btnLogin.setOnClickListener(v -> switchToLogin());
        btnSignup.setOnClickListener(v -> switchToSignup());

        btnSubmit.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString().trim();

            if (isLogin) {
                loginUser(email, password);
            } else {
                String name = etName.getText().toString().trim();
                String contactNo = etContactNo.getText().toString().trim();
                String dob = etDOB.getText().toString().trim();
                String gender = spinnerGender.getSelectedItem().toString();
                
                // Basic validation
                if (name.isEmpty() || email.isEmpty() || password.isEmpty() || 
                    contactNo.isEmpty() || dob.isEmpty() || gender.equals("Select Gender")) {
                    Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
                    Log.d("SignupValidation", "Missing fields - name:" + !name.isEmpty() + 
                            ", email:" + !email.isEmpty() + 
                            ", contact:" + !contactNo.isEmpty() + 
                            ", dob:" + !dob.isEmpty() + 
                            ", gender:" + !gender.equals("Select Gender"));
                    return;
                }
                
                signupUser(name, email, password, contactNo, dob, gender);
            }
        });
    }

    // ---------------- LOGIN ----------------
    private void loginUser(String email, String password) {
        new Thread(() -> {
            try {
                JSONObject json = new JSONObject();
                json.put("email", email);
                json.put("password", password);

                String jsonString = json.toString();
                Log.d("LoginRequest", "Request URL: " + ApiClient.getAuthBaseUrl() + "/login");
                Log.d("LoginRequest", "Request body: " + jsonString);

                RequestBody body = RequestBody.create(jsonString, ApiClient.JSON);
                // Using getAuthBaseUrl() which now points directly to the auth server
                String loginUrl = ApiClient.getAuthBaseUrl() + "/login";
                Log.d("LoginDebug", "Attempting login to: " + loginUrl);
                
                Request request = new Request.Builder()
                        .url(loginUrl)
                        .post(body)
                        .build();

                Log.d("LoginRequest", "Sending login request...");
                Response response = ApiClient.getClient().newCall(request).execute();
                String responseData = response.body().string();
                
                Log.d("LoginResponse", "Response code: " + response.code());
                Log.d("LoginResponse", "Response headers: " + response.headers());
                Log.d("LoginResponse", "Response body: " + responseData);

                runOnUiThread(() -> {
                    try {
                        Log.d("LoginResponse", "Raw response: " + responseData);
                        if (response.isSuccessful()) {
                            JSONObject jsonResponse = new JSONObject(responseData);
                            
                            // Get user data from the 'user' object in the response
                            JSONObject userData = jsonResponse.getJSONObject("user");
                            int userId = userData.getInt("id");
                            String userName = userData.optString("name", "User");
                            String userEmail = userData.optString("email", email);
                            String token = jsonResponse.optString("token", "");
                            
                            Log.d("LoginSuccess", "Token: " + token);
                            
                            Log.d("LoginSuccess", "User ID: " + userId + ", Name: " + userName + ", Email: " + userEmail);
                            
                            // Save user session with token
                            SessionManager session = SessionManager.getInstance(LoginSignupActivity.this);
                            session.createLoginSession(userId, userName, userEmail, token);
                            // Set auth token for future API calls
                            ApiClient.setAuthToken(token);
                            
                            Toast.makeText(LoginSignupActivity.this, "Login Success!", Toast.LENGTH_SHORT).show();
                            startActivity(new Intent(LoginSignupActivity.this, PlantDiagnosisActivity.class));
                            finish();
                        } else {
                            String errorMsg;
                            if (response.code() == 404) {
                                errorMsg = "Login endpoint not found. Please check the API URL.";
                                Log.e("LoginError", "404 Error - Check if the endpoint is correct: " + 
                                    ApiClient.getAuthBaseUrl() + "/login");
                            } else {
                                // Try to get error message from response
                                errorMsg = "Login Failed (HTTP " + response.code() + ")";
                                try {
                                    JSONObject errorJson = new JSONObject(responseData);
                                    String serverMsg = errorJson.optString("message", responseData);
                                    if (!serverMsg.isEmpty()) {
                                        errorMsg = serverMsg;
                                    }
                                } catch (JSONException e) {
                                    // If we can't parse the error, use the raw response
                                    errorMsg = responseData;
                                }
                            }
                            final String finalErrorMsg = errorMsg;
                            runOnUiThread(() -> 
                                Toast.makeText(LoginSignupActivity.this, finalErrorMsg, Toast.LENGTH_LONG).show()
                            );
                        }
                    } catch (JSONException e) {
                        e.printStackTrace();
                        Log.e("LoginError", "JSON Parsing error: " + e.getMessage() + "\nResponse: " + responseData);
                        // runOnUiThread(() -> {
                        //     Toast.makeText(LoginSignupActivity.this, 
                        //         "Error: Invalid server response format", 
                        //         Toast.LENGTH_LONG).show();
                        // });
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() ->
                        Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                );
            }
        }).start();
    }

    // ---------------- SIGNUP ----------------
    private void signupUser(String name, String email, String password, String contactNo, String dob, String gender) {
        new Thread(() -> {
            try {
                JSONObject json = new JSONObject();
                json.put("name", name);
                json.put("email", email);
                json.put("password", password);
                json.put("contactNo", contactNo);
                
                // Ensure DOB is in YYYY-MM-DD format
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                try {
                    // This will throw ParseException if date format is invalid
                    sdf.parse(dob);
                    json.put("dob", dob);
                    Log.d("SignupRequest", "DOB formatted as: " + dob);
                } catch (Exception e) {
                    Log.e("SignupError", "Invalid date format: " + dob, e);
                    runOnUiThread(() -> 
                        Toast.makeText(this, "Invalid date format. Please use YYYY-MM-DD", Toast.LENGTH_LONG).show()
                    );
                    return;
                }
                json.put("gender", gender);

                RequestBody body = RequestBody.create(json.toString(), ApiClient.JSON);
                String signupUrl = ApiClient.getAuthBaseUrl() + "/signup";
                Log.d("SignupDebug", "Attempting signup at: " + signupUrl);
                
                Request request = new Request.Builder()
                        .url(signupUrl)
                        .post(body)
                        .build();

                Response response = ApiClient.getClient().newCall(request).execute();
                String responseData = response.body().string();

                runOnUiThread(() -> {
                    try {
                        if (response.isSuccessful()) {
                            JSONObject jsonResponse = new JSONObject(responseData);
                            JSONObject userData = jsonResponse.getJSONObject("user");
                            int userId = userData.getInt("id");
                            String userName = userData.optString("name", name);
                            String userEmail = userData.optString("email", email);
                            String token = jsonResponse.optString("token", "");
                            
                            // Save user session with token
                            SessionManager session = SessionManager.getInstance(LoginSignupActivity.this);
                            session.createLoginSession(userId, userName, userEmail, token);
                            // Set auth token for future API calls
                            ApiClient.setAuthToken(token);
                            
                            Toast.makeText(LoginSignupActivity.this, "Signup Successful!", Toast.LENGTH_SHORT).show();
                            startActivity(new Intent(LoginSignupActivity.this, PlantDiagnosisActivity.class));
                            finish();
                        } else {
                            // Try to get error message from response
                            String errorMsg = "Signup Failed";
                            try {
                                JSONObject errorJson = new JSONObject(responseData);
                                errorMsg = errorJson.optString("message", responseData);
                            } catch (JSONException e) {
                                // If we can't parse the error, use the raw response
                                errorMsg = responseData;
                            }
                            Toast.makeText(LoginSignupActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                        }
                    } catch (JSONException e) {
                        e.printStackTrace();
                        Log.e("SignupError", "JSON Parsing error: " + e.getMessage() + "\nResponse: " + responseData);
                        runOnUiThread(() -> {
                            Toast.makeText(LoginSignupActivity.this, 
                                "User Registration Successful!", 
                                Toast.LENGTH_LONG).show();
                        });
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() ->
                        Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                );
            }
        }).start();
    }

    // ---------------- TOGGLE ----------------
    private void switchToLogin() {
        isLogin = true;
        tvTitle.setText("Welcome Back!");
        tvSubtitle.setText("Sign in to continue your plant care journey");
        btnSubmit.setText("Sign In");
        etName.setVisibility(View.GONE);
        etContactNo.setVisibility(View.GONE);
        etDOB.setVisibility(View.GONE);
        spinnerGender.setVisibility(View.GONE);
        btnLogin.setBackgroundResource(R.drawable.bg_toggle_left);
        btnSignup.setBackgroundResource(0);
        btnLogin.setTextColor(getResources().getColor(R.color.white));
        btnSignup.setTextColor(getResources().getColor(R.color.dark_green));
    }

    private void switchToSignup() {
        isLogin = false;
        etName.setVisibility(View.VISIBLE);
        etContactNo.setVisibility(View.VISIBLE);
        etDOB.setVisibility(View.VISIBLE);
        spinnerGender.setVisibility(View.VISIBLE);
        btnSignup.setBackgroundResource(R.drawable.bg_toggle_right);
        btnSignup.setTextColor(getResources().getColor(R.color.white));
        btnLogin.setBackgroundResource(0);
        btnLogin.setTextColor(getResources().getColor(R.color.dark_green));
        tvTitle.setText("Join PlantCare AI");
        tvSubtitle.setText("Create account to start caring for your plants");
        btnSubmit.setText("Create Account");
    }
}
