package com.example.plantapp;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class ChatActivity extends AppCompatActivity {

    // OkHttp client for making network requests with timeout settings
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .build();

    private RecyclerView chatRecyclerView;
    private EditText messageEditText;
    private FloatingActionButton sendButton;
    private ImageView backButton;

    private ChatAdapter chatAdapter;
    private List<ChatMessage> chatMessages;

    // To store the context for the chat
    private String plantName;
    private String diseaseName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        // Get plant and disease information from intent
        plantName = getIntent().getStringExtra("plantName");
        diseaseName = getIntent().getStringExtra("diseaseName");

        // Initialize views
        initializeViews();
        // Initialize the chat with a welcome message
        initializeChat();
    }

    private void initializeViews() {
        // Initialize views
        chatRecyclerView = findViewById(R.id.chatRecyclerView);
        messageEditText = findViewById(R.id.messageEditText);
        sendButton = findViewById(R.id.sendButton);
        backButton = findViewById(R.id.backButton);

        // Initialize chat messages list
        chatMessages = new ArrayList<>();

        // Initialize chat adapter
        chatAdapter = new ChatAdapter(LayoutInflater.from(this), chatMessages);

        // Set up RecyclerView
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        chatRecyclerView.setLayoutManager(layoutManager);
        chatRecyclerView.setAdapter(chatAdapter);

        chatAdapter.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
            @Override
            public void onItemRangeInserted(int positionStart, int itemCount) {
                chatRecyclerView.scrollToPosition(positionStart);
            }
        });

        // Set click listeners
        backButton.setOnClickListener(v -> finish());
        sendButton.setOnClickListener(v -> sendMessage());

        messageEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage();
                return true;
            }
            return false;
        });

        messageEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                boolean hasNoText = s.toString().trim().isEmpty();
                sendButton.setEnabled(!hasNoText);
                sendButton.setBackgroundTintList(ColorStateList.valueOf(
                    hasNoText ? Color.GRAY : ContextCompat.getColor(ChatActivity.this, R.color.dark_green)
                ));
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        sendButton.setEnabled(false);
    }

    private void initializeChat() {
        // Add a welcome message from the bot
        String welcomeMessage = "Hello! I'm Flora, your plant care assistant. How can I help you with your " + plantName + "?";
        addMessage(new ChatMessage(welcomeMessage, ChatMessage.MessageType.BOT));
    }

    private void sendMessage() {
        String messageText = messageEditText.getText().toString().trim();
        if (messageText.isEmpty()) {
            return;
        }

        // Add user message to UI
        addMessage(new ChatMessage(messageText, ChatMessage.MessageType.USER));
        messageEditText.setText("");
        addMessage(new ChatMessage("Typing...", ChatMessage.MessageType.TYPING));

        // Call the SambaNova API function
        sendMessageToSambaNova(messageText);
    }

    private void sendMessageToSambaNova(String userMessage) {
        // 1. Set up the API endpoint and your API key
        String apiUrl = "https://api.sambanova.ai/api/v1/chat/completions"; // Updated endpoint path
        String apiKey = BuildConfig.SAMBA_API_KEY;
        
        Log.d("ChatActivity", "Sending message to SambaNova API");
        Log.d("ChatActivity", "API Key exists: " + (apiKey != null && !apiKey.isEmpty()));
        Log.d("ChatActivity", "Message length: " + userMessage.length());

        if (apiKey == null || apiKey.isEmpty()) {
            Log.e("ChatActivity", "SambaNova API Key is not configured.");
            addMessage(new ChatMessage("API Key is not configured. Please check your setup.", ChatMessage.MessageType.BOT));
            return;
        }

        // 2. Create the JSON request body
        MediaType JSON = MediaType.get("application/json; charset=utf-8");
        JSONObject jsonBody = new JSONObject();
        try {
            jsonBody.put("model", "Llama-4-Maverick-17B-128E-Instruct");

            // System prompt providing context about the plant and disease
            String systemPrompt = "You are Flora, a helpful plant care assistant. " +
                "The user has a " + plantName + " with " + diseaseName + ". " +
                "Provide specific advice about treating this condition. " +
                "Keep responses concise, friendly, and focused on plant care.";
            
            JSONObject systemMessage = new JSONObject();
            systemMessage.put("role", "system");
            systemMessage.put("content", systemPrompt);
            
            // The user's actual message
            JSONObject userMessageJson = new JSONObject();
            userMessageJson.put("role", "user");
            userMessageJson.put("content", userMessage);

            // Add both messages to the messages array
            JSONArray messagesArray = new JSONArray();
            messagesArray.put(systemMessage);
            messagesArray.put(userMessageJson);
            
            jsonBody.put("messages", messagesArray);

        } catch (JSONException e) {
            Log.e("ChatActivity", "Error creating JSON body", e);
            return;
        }
        
        RequestBody body = RequestBody.create(jsonBody.toString(), JSON);

        // 3. Build the HTTP Request with additional headers
        Request request = new Request.Builder()
                .url(apiUrl)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(body)
                .build();
                
        Log.d("ChatActivity", "Request URL: " + apiUrl);
        Log.d("ChatActivity", "Request Headers: " + request.headers());
        Log.d("ChatActivity", "Request Body: " + jsonBody.toString());
                
        // 4. Execute the request asynchronously
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                Log.e("ChatActivity", "API call failed: " + e.getMessage(), e);
                e.printStackTrace();
                runOnUiThread(() -> {
                    removeTypingIndicator();
                    String errorMsg = "Connection error: " + e.getMessage() + "\n\n" +
                                    "1. Check your internet connection\n" +
                                    "2. Verify the API key in local.properties\n" +
                                    "3. Ensure the API endpoint is correct";
                    addMessage(new ChatMessage(errorMsg, ChatMessage.MessageType.BOT));
                });
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                final String responseBody = response.body().string();
                Log.d("ChatActivity", "Response Code: " + response.code());
                Log.d("ChatActivity", "Response: " + responseBody);
                    
                if (response.isSuccessful()) {
                    try {
                        JSONObject responseObject = new JSONObject(responseBody);
                        JSONArray choices = responseObject.getJSONArray("choices");
                        if (choices.length() == 0) {
                            throw new JSONException("No choices in response");
                        }
                        String botResponse = choices.getJSONObject(0)
                                                .getJSONObject("message")
                                                .getString("content");
                    
                        runOnUiThread(() -> {
                            removeTypingIndicator();
                            addMessage(new ChatMessage(botResponse.trim(), ChatMessage.MessageType.BOT));
                        });

                    } catch (JSONException e) {
                        Log.e("ChatActivity", "Error parsing JSON response", e);
                         runOnUiThread(() -> {
                            removeTypingIndicator();
                            addMessage(new ChatMessage("Sorry, I couldn't understand the response.", ChatMessage.MessageType.BOT));
                        });
                    }
                } else {
                    Log.e("ChatActivity", "API call was not successful: " + response.code());
                    Log.e("ChatActivity", "Response body: " + responseBody);
                     runOnUiThread(() -> {
                        removeTypingIndicator();
                        addMessage(new ChatMessage("Error from server: " + response.code(), ChatMessage.MessageType.BOT));
                    });
                }
            }
        });
    }
    
    private void addMessage(ChatMessage message) {
        // Must run on UI thread
        runOnUiThread(() -> {
            chatAdapter.addMessage(message);
            scrollToBottom();
        });
    }

    private void removeTypingIndicator() {
        // Must run on UI thread
        runOnUiThread(() -> {
            chatAdapter.removeTypingIndicator();
        });
    }
    
    private void scrollToBottom() {
        int itemCount = chatAdapter.getItemCount();
        if (itemCount > 0) {
            chatRecyclerView.scrollToPosition(itemCount - 1);
        }
    }
}