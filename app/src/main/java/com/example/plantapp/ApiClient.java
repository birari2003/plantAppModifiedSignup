package com.example.plantapp;

import android.content.Context;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.MediaType;
import okhttp3.Interceptor;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import android.util.Log;
import java.io.IOException;

public class ApiClient {
    // Base URL for plant disease prediction API
    private static final String BASE_URL = "https://updated-plant-disease.onrender.com";
    // Base URL for authentication endpoints
    private static final String AUTH_BASE_URL = "http://192.168.43.43:5000/api/auth";
    private static OkHttpClient client;
    private static String authToken = "";
    
    public static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    
    /**
     * Get base URL for authentication endpoints (login/signup)
     */
    public static String getAuthBaseUrl() {
        return AUTH_BASE_URL;
    }
    
    /**
     * Get base URL for plant disease prediction API
     */
    public static String getBaseUrl() {
        return BASE_URL;
    }
    
    // Get client with authentication and logging interceptors
    public static OkHttpClient getClient() {
        if (client == null) {
            HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
            loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.BODY);
            
            client = new OkHttpClient.Builder()
                .addInterceptor(chain -> {
                    Request original = chain.request();
                    Log.d("ApiClient", "Sending request to: " + original.url());
                    Log.d("ApiClient", "Headers: " + original.headers());
                    
                    Request.Builder requestBuilder = original.newBuilder();
                    if (!authToken.isEmpty()) {
                        requestBuilder.header("Authorization", "Bearer " + authToken);
                    }
                    
                    // Add common headers
                    requestBuilder.header("Accept", "application/json");
                    requestBuilder.header("Cache-Control", "no-cache");
                    
                    Request request = requestBuilder.build();
                    Log.d("ApiClient", "Request headers: " + request.headers());
                    
                    Response response = chain.proceed(request);
                    Log.d("ApiClient", "Response code: " + response.code());
                    Log.d("ApiClient", "Response headers: " + response.headers());
                    
                    return response;
                })
                .addInterceptor(loggingInterceptor)
                .build();
        }
        return client;
    }
    
    // Set the authentication token for future requests
    public static void setAuthToken(String token) {
        authToken = token != null ? token : "";
        // Reset client to apply new auth token
        client = null;
    }
    
    // Clear the authentication token
    public static void clearAuthToken() {
        authToken = "";
        client = null;
    }
}
