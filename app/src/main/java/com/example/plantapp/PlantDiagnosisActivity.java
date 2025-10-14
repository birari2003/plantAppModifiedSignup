package com.example.plantapp;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import android.provider.MediaStore;
import android.database.Cursor;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Button;
import androidx.appcompat.app.AlertDialog;
import org.json.JSONException;
import org.json.JSONObject;

import com.example.plantapp.ApiClient;
import com.example.plantapp.utils.RemediesManager;
import com.example.plantapp.utils.SessionManager;
import com.google.android.material.button.MaterialButton;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.ArrayList;
import java.util.Locale;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.InputStream;

public class PlantDiagnosisActivity extends AppCompatActivity {

    // View Groups
    private ConstraintLayout homeView, previewView, analyzingView;
    private View resultsView; // ScrollView is a View

    // UI Widgets
    private ImageView previewImageView;
    private TextView leafNameText, diseaseNameText, remediesText, invalidImageText;

    // State
    private Uri selectedImageUri;
    private String currentPhotoPath;
    private final OkHttpClient client = new OkHttpClient();
    private final Gson gson = new Gson();
    
    // Permissions
    private static final int PERMISSION_REQUEST_CODE = 1001;
    private static final String[] REQUIRED_PERMISSIONS = {
            Manifest.permission.CAMERA,
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
    };

    // Activity Result Launchers for Camera and Gallery
    private final ActivityResultLauncher<Uri> takePictureLauncher = registerForActivityResult(
            new ActivityResultContracts.TakePicture(),
            success -> {
                if (success) {
                    onImageSelected(selectedImageUri);
                }
            });

    private final ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    onImageSelected(uri);
                }
            });
    
    // Simple data class for Gson to parse the result
    static class PredictionResult {
        String disease;
        String confidence;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_plant_diagnosis);
        
        // Initialize history button
        Button viewHistoryButton = findViewById(R.id.viewHistoryButton);
        viewHistoryButton.setOnClickListener(v -> {
            Log.d("PlantDiagnosis", "1. History button clicked");
            try {
                Log.d("PlantDiagnosis", "2. Creating intent for HistoryActivity");
                Intent historyIntent = new Intent(PlantDiagnosisActivity.this, HistoryActivity.class);
                Log.d("PlantDiagnosis", "3. Starting HistoryActivity");
                startActivity(historyIntent);
                Log.d("PlantDiagnosis", "4. Successfully started HistoryActivity");
            } catch (Exception e) {
                String errorMsg = "Error: " + e.getClass().getSimpleName() + " - " + e.getMessage();
                Log.e("PlantDiagnosis", "ERROR: " + errorMsg, e);
                
                // Show a more detailed error message
                new AlertDialog.Builder(PlantDiagnosisActivity.this)
                    .setTitle("Error")
                    .setMessage("Could not open history. Please try again.\n\n" + errorMsg)
                    .setPositiveButton("OK", null)
                    .show();
            }
        });
        
        // Initialize the RemediesManager
        RemediesManager.initialize(this);
        
        // Initialize views
        initViews();
        
        // Set up click listeners
        setupClickListeners();
        
        // Request permissions if needed
        if (!allPermissionsGranted()) {
            ActivityCompat.requestPermissions(
                this,
                getRequiredPermissions(),
                PERMISSION_REQUEST_CODE
            );
        }
    }
    
    private boolean allPermissionsGranted() {
        for (String permission : getRequiredPermissions()) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }
    
    private String[] getRequiredPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return new String[]{
                    Manifest.permission.CAMERA,
                    Manifest.permission.READ_MEDIA_IMAGES
            };
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return new String[]{
                    Manifest.permission.CAMERA,
                    Manifest.permission.READ_EXTERNAL_STORAGE
            };
        } else {
            return new String[]{
                    Manifest.permission.CAMERA,
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            };
        }
    }
    
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (!allPermissionsGranted()) {
                Toast.makeText(this, "Permissions not granted by user.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void initViews() {
        homeView = findViewById(R.id.homeView);
        previewView = findViewById(R.id.previewView);
        analyzingView = findViewById(R.id.analyzingView);
        resultsView = findViewById(R.id.resultsView);
        resultsView = findViewById(R.id.resultsView);

        previewImageView = findViewById(R.id.previewImageView);
        leafNameText = findViewById(R.id.leafNameText);
        diseaseNameText = findViewById(R.id.diseaseNameText);
        remediesText = findViewById(R.id.remediesText);
        invalidImageText = findViewById(R.id.invalidImageText);
    }

    private void setupClickListeners() {
        findViewById(R.id.takePhotoCard).setOnClickListener(v -> {
            if (allPermissionsGranted()) {
                dispatchTakePictureIntent();
            } else {
                ActivityCompat.requestPermissions(
                        this,
                        getRequiredPermissions(),
                        PERMISSION_REQUEST_CODE
                );
            }
        });

        findViewById(R.id.uploadGalleryCard).setOnClickListener(v -> {
            if (allPermissionsGranted()) {
                pickImageLauncher.launch("image/*");
            } else {
                ActivityCompat.requestPermissions(
                        this,
                        getRequiredPermissions(),
                        PERMISSION_REQUEST_CODE
                );
            }
        });

        findViewById(R.id.startAnalysisButton).setOnClickListener(v -> startAnalysis());
        findViewById(R.id.diagnoseAnotherButton).setOnClickListener(v -> resetDiagnosis());
        findViewById(R.id.backButtonResults).setOnClickListener(v -> resetDiagnosis());
    }
    
    private File createImageFile() throws IOException {
        // Create an image file name
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        String imageFileName = "JPEG_" + timeStamp + "_";
        File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        File image = File.createTempFile(
            imageFileName,  /* prefix */
            ".jpg",         /* suffix */
            storageDir      /* directory */
        );

        // Save a file: path for use with ACTION_VIEW intents
        currentPhotoPath = image.getAbsolutePath();
        return image;
    }
    
    private void dispatchTakePictureIntent() {
        Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        // Ensure that there's a camera activity to handle the intent
        if (takePictureIntent.resolveActivity(getPackageManager()) != null) {
            // Create the File where the photo should go
            File photoFile = null;
            try {
                photoFile = createImageFile();
            } catch (IOException ex) {
                // Error occurred while creating the File
                ex.printStackTrace();
                Toast.makeText(this, "Error creating image file", Toast.LENGTH_SHORT).show();
                return;
            }
            
            // Continue only if the File was successfully created
            if (photoFile != null) {
                selectedImageUri = FileProvider.getUriForFile(this,
                        getPackageName() + ".fileprovider",
                        photoFile);
                takePictureLauncher.launch(selectedImageUri);
            }
        }
    }

    private void onImageSelected(Uri uri) {
        if (uri != null) {
            selectedImageUri = uri;
            previewImageView.setImageURI(uri);
            showView(previewView);
        } else {
            Toast.makeText(this, "Failed to capture image", Toast.LENGTH_SHORT).show();
        }
    }

    // Define possible endpoints to try
    private final String[] ENDPOINTS = {
        "/predict",
        "/predict/",
        "/classify",
        "/classify/",
        "/detect",
        "/detect/",
        "/api/predict",
        "/api/classify",
        "/api/detect"
    };
    
    private int currentEndpointIndex = 0;
    private File tempFile;
    private RequestBody requestBody;
    
    private void testServerConnection() {
        new Thread(() -> {
            try {
                String testUrl = ApiClient.getBaseUrl() + "/";
                Log.d("ServerTest", "Testing connection to: " + testUrl);
                
                // Log network state and connectivity
                Log.d("ServerTest", "Network info: " + getNetworkInfo());
                
                Request request = new Request.Builder()
                    .url(testUrl)
                    .header("Connection", "close")  // Ensure connection is closed after request
                    .get()
                    .build();
                
                Log.d("ServerTest", "Sending request to: " + request.url());
                Log.d("ServerTest", "Request headers: " + request.headers());
                
                OkHttpClient client = ApiClient.getClient();
                Log.d("ServerTest", "Client connection pool: " + client.connectionPool().connectionCount() + " connections");
                
                try (Response response = client.newCall(request).execute()) {
                    final String responseBody = response.body() != null ? response.body().string() : "";
                    Log.d("ServerTest", "Response code: " + response.code());
                    Log.d("ServerTest", "Response headers: " + response.headers());
                    Log.d("ServerTest", "Response body: " + responseBody);
                    
                    runOnUiThread(() -> {
                        if (response.isSuccessful()) {
                            Toast.makeText(this, "Server is reachable!", Toast.LENGTH_SHORT).show();
                        } else {
                            String errorMsg = "Server error: " + response.code() + " - " + response.message();
                            Log.e("ServerTest", errorMsg);
                            Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show();
                        }
                    });
                }
            } catch (Exception e) {
                Log.e("ServerTest", "Connection test failed", e);
                runOnUiThread(() -> 
                    Toast.makeText(this, "Failed to connect to server: " + e.getMessage(), 
                                 Toast.LENGTH_LONG).show()
                );
            }
        }).start();
    }
    
    private String getNetworkInfo() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
            return "Type: " + (activeNetwork != null ? activeNetwork.getTypeName() : "none") +
                   ", Connected: " + (activeNetwork != null && activeNetwork.isConnected());
        } catch (Exception e) {
            return "Error getting network info: " + e.getMessage();
        }
    }
    
    private void startAnalysis() {
        if (selectedImageUri == null) {
            Toast.makeText(this, "Please select an image first", Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Test server connection first
        testServerConnection();
        
        // Reset endpoint index when starting a new analysis
        currentEndpointIndex = 0;

        showView(analyzingView);
        File tempFile = null;

        try {
            ContentResolver contentResolver = getContentResolver();
            
            // Get the original file name if available
            String fileName = "image.jpg"; // default name
            String[] projection = {MediaStore.Images.Media.DISPLAY_NAME};
            Cursor cursor = contentResolver.query(selectedImageUri, projection, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int nameIndex = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME);
                if (nameIndex != -1) {
                    fileName = cursor.getString(nameIndex);
                }
                cursor.close();
            }

            // Copy the file to a temporary location
            try (InputStream inputStream = contentResolver.openInputStream(selectedImageUri)) {
                if (inputStream == null) {
                    throw new IOException("Unable to open input stream from URI");
                }
                // Create cache directory if it doesn't exist
                File cacheDir = getCacheDir();
                if (!cacheDir.exists()) {
                    if (!cacheDir.mkdirs()) {
                        Log.e("FileError", "Failed to create cache directory");
                    }
                }
                
                tempFile = File.createTempFile("upload_", ".jpg", cacheDir);
                Log.d("FileDebug", "Temp file path: " + tempFile.getAbsolutePath());
                Log.d("FileDebug", "Temp file exists: " + tempFile.exists());
                
                try (FileOutputStream outputStream = new FileOutputStream(tempFile)) {
                    byte[] buffer = new byte[4096];
                    int length;
                    while ((length = inputStream.read(buffer)) > 0) {
                        outputStream.write(buffer, 0, length);
                    }
                    outputStream.flush();
                    outputStream.getFD().sync();
                }
                
                Log.d("FileDebug", "File size after write: " + tempFile.length() + " bytes");
                if (tempFile.length() == 0) {
                    throw new IOException("Failed to write image data to temporary file");
                }
            }

            // Create request body with the correct MIME type
            if (!tempFile.exists() || tempFile.length() == 0) {
                throw new IOException("Temporary file is not valid or empty");
            }
            
            requestBody = new MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("file", fileName,
                            RequestBody.create(tempFile, MediaType.parse("image/jpeg")))
                    .build();
            
            // Get the current endpoint to try
            String baseUrl = ApiClient.getBaseUrl();
            String endpoint = ENDPOINTS[currentEndpointIndex];
            String fullUrl = baseUrl + endpoint;
            
            // Log the full request URL and headers for debugging
            Log.d("PlantDiagnosis", "Sending request to: " + fullUrl);
            Log.d("PlantDiagnosis", "Using temp file: " + tempFile.getAbsolutePath() + " (exists: " + tempFile.exists() + ", size: " + tempFile.length() + " bytes)");
            Log.d("PlantDiagnosis", "Request content type: " + requestBody.contentType());
            Log.d("PlantDiagnosis", "Request content length: " + requestBody.contentLength() + " bytes");
            
            Request request = new Request.Builder()
                .url(fullUrl)
                .header("Content-Type", "multipart/form-data")
                .post(requestBody)
                .build();
                
            Log.d("PlantDiagnosis", "Full request: " + request.toString());

        final File finalTempFile = tempFile; // For use inside the callback
        ApiClient.getClient().newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                Log.e("PlantDiagnosis", "API call failed: " + e.getMessage(), e);
                runOnUiThread(() -> {
                    String errorMessage = "Analysis failed: " + e.getMessage();
                    Log.d("PlantDiagnosis", "Request URL: " + call.request().url());
                    Log.d("PlantDiagnosis", "Error details: " + errorMessage);
                    Toast.makeText(PlantDiagnosisActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                    resetDiagnosis();
                });
                if (finalTempFile != null) {
                    finalTempFile.delete();
                }
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                // Ensure the response body is read and closed to free resources
                String responseBody = response.body().string();
                if (!response.isSuccessful()) {
                    String errorMsg = "Server error: " + response.code() + " - " + response.message();
                    Log.e("PlantDiagnosis", errorMsg + "\nURL: " + call.request().url() + "\nResponse: " + responseBody);
                    
                    // If we get a 404, try the next endpoint
                    if (response.code() == 404 && currentEndpointIndex < ENDPOINTS.length - 1) {
                        currentEndpointIndex++;
                        Log.d("PlantDiagnosis", "Trying next endpoint: " + ENDPOINTS[currentEndpointIndex]);
                        startAnalysis();
                        return;
                    }
                    
                    runOnUiThread(() -> {
                        // Try to get error message from response if available
                        String userMessage = errorMsg;
                        try {
                            JSONObject jsonResponse = new JSONObject(responseBody);
                            String serverMessage = jsonResponse.optString("message", "");
                            if (!serverMessage.isEmpty()) {
                                userMessage += "\n" + serverMessage;
                            }
                        } catch (JSONException e) {
                            // If we can't parse the error message, just use the default
                        }
                        
                        // If we've tried all endpoints, show a more specific message
                        if (currentEndpointIndex >= ENDPOINTS.length - 1) {
                            userMessage += "\n\nTried all available endpoints. Please check the server configuration.";
                        }
                        
                        Toast.makeText(PlantDiagnosisActivity.this, userMessage, Toast.LENGTH_LONG).show();
                        resetDiagnosis();
                    });
                    return;
                }
                // Clean up resources after handling the response
                response.close();
                if (finalTempFile != null) {
                    finalTempFile.delete();
                }
                
                runOnUiThread(() -> {
                    if (response.isSuccessful() && responseBody != null) {
                        processResponse(responseBody, call.request().url().toString());
                    } else {
                        // Toast.makeText(PlantDiagnosisActivity.this, "Server Error: " + response.code(), Toast.LENGTH_SHORT).show();
                        resetDiagnosis();
                    }
                });
            }
        });

    } catch (Exception e) {
        Log.e("AnalysisError", "Error preparing or sending image", e);
        runOnUiThread(() -> {
            Toast.makeText(this, "Error processing image: " + e.getMessage(), Toast.LENGTH_LONG).show();
            resetDiagnosis();
        });
        if (tempFile != null && tempFile.exists()) {
            tempFile.delete();
        }
    }
}

    private void processResponse(String jsonResponse, String url) {
        Log.d("PlantDiagnosis", "Success! Endpoint worked: " + url);
        try {
            JSONObject jsonObject = new JSONObject(jsonResponse);
            
            // Check for both "disease" (Flutter) and "prediction" (Android) fields
            String disease = jsonObject.optString("disease", 
                               jsonObject.optString("prediction", ""));
            
            String confidenceStr = "0";
            if (jsonObject.has("confidence")) {
                confidenceStr = jsonObject.optString("confidence", "0").replace("%", "").trim();
            }

            double confidence = 0.0;
            try {
                confidence = Double.parseDouble(confidenceStr);
            } catch (NumberFormatException e) {
                Log.e("ResponseParse", "Could not parse confidence value", e);
            }

            if (!disease.isEmpty() && !disease.equals("No leaf detected") && confidence >= 90.0) {
            // --- SUCCESS: HIGH CONFIDENCE RESULT ---

            // Split "PlantName___DiseaseName" into parts
            String[] parts = disease.split("___");
            String leafName = parts.length > 0 ? parts[0] : "Unknown";
            String diseaseName = parts.length > 1 ? parts[1].replace('_', ' ') : "Healthy";

            // Update UI with the results
            leafNameText.setText("Plant: " + leafName);
            diseaseNameText.setText("Disease: " + diseaseName);

            // Get and display remedies for the detected disease
            String remedies = getRemediesForDisease(diseaseName);
            remediesText.setText(remedies);

            // Hide the "invalid image" message
            invalidImageText.setVisibility(View.GONE);
            
            // Save to history
            savePredictionToHistory(leafName, diseaseName, remedies);

            // Show the "Chat with AI" button and set its click listener
            Button chatButton = findViewById(R.id.chatButton);
            chatButton.setVisibility(View.VISIBLE);
            chatButton.setOnClickListener(v -> {
                Intent chatIntent = new Intent(PlantDiagnosisActivity.this, ChatActivity.class);
                chatIntent.putExtra("plant_name", leafName);
                chatIntent.putExtra("disease_name", diseaseName);
                startActivity(chatIntent);
            });

        } else {
            // --- FAILURE: LOW CONFIDENCE OR INVALID IMAGE ---

            // Show the "invalid image" message
            invalidImageText.setText("Could not diagnose with high confidence.\nPlease use a clearer image and try again.");
            invalidImageText.setVisibility(View.VISIBLE);

            // Clear any previous results
            leafNameText.setText("");
            diseaseNameText.setText("");
            remediesText.setText("");

            // Hide the chat button as there's no valid diagnosis
            Button chatButton = findViewById(R.id.chatButton);
            chatButton.setVisibility(View.GONE);
        }

        // Switch the view to show the results screen
        showView(resultsView);

    } catch (Exception e) {
        // --- ERROR: FAILED TO PARSE JSON RESPONSE ---
        Log.e("ProcessResponse", "Error processing JSON response", e);
        runOnUiThread(() -> {
            Toast.makeText(this, "Error: Could not read analysis results.", Toast.LENGTH_SHORT).show();
            // Go back to the home screen on error
            resetDiagnosis();
        });
    }
}
    
    private String getRemediesForDisease(String diseaseName) {
        try {
            // Get the plant name from the UI
            String plantName = leafNameText.getText().toString()
                .replace("Plant: ", "")  // Remove the "Plant: " prefix if present
                .trim();
                
            // Special case for healthy plants
            if (diseaseName.equalsIgnoreCase("healthy")) {
                List<String> remedies = RemediesManager.getRemedies(plantName, "healthy");
                if (remedies != null && !remedies.isEmpty()) {
                    return formatRemedies(remedies);
                }
                return "Your plant looks healthy! Continue with regular care.";
            }
            
            // Try to find remedies for the disease
            List<String> remedies = RemediesManager.getRemedies(plantName, diseaseName);
            
            // If no remedies found, try with a more generic disease name (remove special characters and extra spaces)
            if ((remedies == null || remedies.isEmpty()) && diseaseName != null) {
                String simplifiedDisease = diseaseName
                    .replaceAll("[-_.]", " ")  // Replace underscores and dashes with spaces
                    .replaceAll("\\s+", " ")    // Replace multiple spaces with single space
                    .trim()
                    .toLowerCase();
                    
                // Try again with simplified disease name
                remedies = RemediesManager.getRemedies(plantName, simplifiedDisease);
            }
            
            // Format the remedies as a numbered list
            if (remedies != null && !remedies.isEmpty()) {
                return formatRemedies(remedies);
            } else {
                return "1. No specific remedies found for " + diseaseName + ". Please consult a local expert for advice.";
            }
        } catch (Exception e) {
            Log.e("RemediesError", "Error getting remedies: " + e.getMessage());
            return "Error loading remedies. Please try again later.";
        }
    }
    
    private String formatRemedies(List<String> remedies) {
        if (remedies == null || remedies.isEmpty()) {
            return "No remedies available.";
        }
        
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < remedies.size(); i++) {
            sb.append(i + 1).append(". ").append(remedies.get(i));
            if (i < remedies.size() - 1) {
                sb.append("\n");
            }
        }
        return sb.toString();
    }

    private void resetDiagnosis() {
        selectedImageUri = null;
        showView(homeView);
    }

    private void showView(View viewToShow) {
        homeView.setVisibility(viewToShow == homeView ? View.VISIBLE : View.GONE);
        previewView.setVisibility(viewToShow == previewView ? View.VISIBLE : View.GONE);
        analyzingView.setVisibility(viewToShow == analyzingView ? View.VISIBLE : View.GONE);
        if (resultsView != null) {
            resultsView.setVisibility(viewToShow == resultsView ? View.VISIBLE : View.GONE);
        }
    }

    private void savePredictionToHistory(String leafName, String diseaseName, String remedies) {
        SessionManager session = SessionManager.getInstance(this);
        int userId = session.getUserId();
        
        Log.d("HistoryDebug", "Attempting to save history for user: " + userId);
        
        if (userId == -1) {
            Log.e("HistoryError", "User not logged in, cannot save history");
            runOnUiThread(() -> 
                Toast.makeText(this, "Please log in to save history", Toast.LENGTH_SHORT).show()
            );
            return;
        }
        
        try {
            // Get current timestamp
            String currentTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                    .format(new Date());
            
            // Create request body
            JSONObject jsonBody = new JSONObject();
            jsonBody.put("userId", userId);
            jsonBody.put("leafName", leafName);
            jsonBody.put("diseaseName", diseaseName);
            jsonBody.put("remedies", remedies);
            jsonBody.put("checkedAt", currentTime);
            
            String requestBody = jsonBody.toString();
            Log.d("HistoryDebug", "Request body: " + requestBody);
            
            RequestBody body = RequestBody.create(requestBody, ApiClient.JSON);
            // Use getAuthBaseUrl() and remove the "/api/auth" part since we're already including it in the URL
            String baseUrl = ApiClient.getAuthBaseUrl().replace("/api/auth", "");
            String url = baseUrl + "/api/history/add";
            Log.d("HistoryDebug", "Sending request to: " + url);
            
            Request request = new Request.Builder()
                    .url(url)
                    .post(body)
                    .build();
            
            // Send the request asynchronously
            ApiClient.getClient().newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    Log.e("HistoryError", "Failed to save history: " + e.getMessage());
                    runOnUiThread(() -> 
                        Toast.makeText(PlantDiagnosisActivity.this, "Failed to save history: " + e.getMessage(), Toast.LENGTH_LONG).show()
                    );
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    String responseBody = response.body() != null ? response.body().string() : "";
                    if (!response.isSuccessful()) {
                        Log.e("HistoryError", "Failed to save history: " + response.code() + " - " + response.message() + " - " + responseBody);
                        runOnUiThread(() -> 
                            Toast.makeText(PlantDiagnosisActivity.this, "Failed to save history: " + response.message(), Toast.LENGTH_LONG).show()
                        );
                    } else {
                        Log.d("HistorySuccess", "Successfully saved prediction to history. Response: " + responseBody);
                        runOnUiThread(() -> 
                            Toast.makeText(PlantDiagnosisActivity.this, "History saved successfully!", Toast.LENGTH_SHORT).show()
                        );
                    }
                }
            });
            
        } catch (Exception e) {
            Log.e("HistoryError", "Error creating history request: " + e.getMessage(), e);
            runOnUiThread(() -> 
                Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show()
            );
        }
    }
}