package com.example.plantapp.utils;

import android.content.Context;
import android.util.Log;

import com.example.plantapp.R;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RemediesManager {
    private static final String TAG = "RemediesManager";
    private static Map<String, Map<String, List<String>>> remediesMap;
    private static final Gson gson = new Gson();

    public static void initialize(Context context) {
        if (remediesMap == null) {
            try {
                InputStream is = context.getResources().openRawResource(R.raw.remedies);
                BufferedReader reader = new BufferedReader(new InputStreamReader(is));
                
                Type type = new TypeToken<Map<String, Map<String, List<String>>>>(){}.getType();
                remediesMap = gson.fromJson(reader, type);
                
                if (remediesMap == null) {
                    Log.e(TAG, "Failed to parse remedies.json");
                    remediesMap = new HashMap<>();
                }
                
                reader.close();
                is.close();
            } catch (IOException e) {
                Log.e(TAG, "Error reading remedies.json", e);
                remediesMap = new HashMap<>();
            }
        }
    }

    public static List<String> getRemedies(String plantName, String diseaseName) {
        if (remediesMap == null) {
            Log.w(TAG, "Remedies not initialized. Call initialize() first.");
            return getDefaultRemedies();
        }

        // Try exact match first
        if (remediesMap.containsKey(plantName)) {
            Map<String, List<String>> plantDiseases = remediesMap.get(plantName);
            if (plantDiseases == null) {
                Log.d(TAG, "No diseases found for plant: " + plantName);
                return getDefaultRemedies();
            }
            
            // Try exact match
            if (plantDiseases.containsKey(diseaseName)) {
                return plantDiseases.get(diseaseName);
            }
            
            // Try case-insensitive match
            String lowerDisease = diseaseName.toLowerCase();
            for (Map.Entry<String, List<String>> entry : plantDiseases.entrySet()) {
                if (entry.getKey().equalsIgnoreCase(diseaseName)) {
                    return entry.getValue();
                }
                
                // Try partial match
                if (entry.getKey().toLowerCase().contains(lowerDisease) || 
                    lowerDisease.contains(entry.getKey().toLowerCase())) {
                    return entry.getValue();
                }
                
                // Try matching without special characters
                String cleanDisease = entry.getKey().replaceAll("[-_.]", " ").toLowerCase();
                if (cleanDisease.contains(lowerDisease) || 
                    lowerDisease.contains(cleanDisease)) {
                    return entry.getValue();
                }
            }
            
            Log.d(TAG, "No matching disease found for: " + diseaseName);
        } else {
            Log.d(TAG, "Plant not found: " + plantName);
        }
        
        // If we get here, no remedies were found
        return getDefaultRemedies();
    }

    private static List<String> getDefaultRemedies() {
        List<String> defaultRemedies = new ArrayList<>();
        defaultRemedies.add("No specific remedies found. Please consult a local expert for advice.");
        return defaultRemedies;
    }
}
