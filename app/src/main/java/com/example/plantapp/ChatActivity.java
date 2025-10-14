package com.example.plantapp;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.ai.client.generativeai.GenerativeModel;
import com.google.ai.client.generativeai.java.ChatFutures;
import com.google.ai.client.generativeai.java.GenerativeModelFutures;
import com.google.ai.client.generativeai.type.GenerateContentResponse;
import com.google.ai.client.generativeai.type.Content;
import java.io.IOException;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

public class ChatActivity extends AppCompatActivity {

    private RecyclerView chatRecyclerView;
    private EditText messageEditText;
    private FloatingActionButton sendButton;
    private ImageView backButton;

    private ChatAdapter chatAdapter;
    private List<ChatMessage> chatMessages;
    private Executor mainExecutor;

    private GenerativeModelFutures generativeModel;
    private ChatFutures chat;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        // Get plant and disease information from intent
        String plantName = getIntent().getStringExtra("plantName");
        String diseaseName = getIntent().getStringExtra("diseaseName");
        
        // Initialize the main executor for callbacks
        mainExecutor = ContextCompat.getMainExecutor(this);
        
        // Initialize views and Gemini
        initializeViews();
        
        // Initialize Gemini with plant and disease context
        initializeGemini(plantName, diseaseName);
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
        layoutManager.setStackFromEnd(true); // Start messages from bottom
        chatRecyclerView.setLayoutManager(layoutManager);
        chatRecyclerView.setAdapter(chatAdapter);
        
        // Add scroll listener to auto-scroll to bottom when new messages arrive
        chatAdapter.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
            @Override
            public void onItemRangeInserted(int positionStart, int itemCount) {
                int messageCount = chatAdapter.getItemCount();
                int lastVisiblePosition = layoutManager.findLastCompletelyVisibleItemPosition();
                
                // If the recycler view is already at the bottom, scroll to show the new message
                if (lastVisiblePosition == -1 ||
                    (positionStart >= (messageCount - 1) && lastVisiblePosition == (positionStart - 1))) {
                    chatRecyclerView.scrollToPosition(positionStart);
                }
            }
        });

        // Set click listeners
        backButton.setOnClickListener(v -> finish());
        sendButton.setOnClickListener(v -> sendMessage());
        
        // Handle enter key in the message input
        messageEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage();
                return true;
            }
            return false;
        });

        // Enable/disable send button based on input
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
        
        // Disable send button by default
        sendButton.setEnabled(false);
    }
    
    private void initializeGemini(String plantName, String diseaseName) {
        try {
            // Debug log the API key (don't log the actual key in production)
            String apiKey = BuildConfig.GEMINI_API_KEY;
            Log.d("ChatActivity", "API Key length: " + (apiKey != null ? apiKey.length() : 0));
            
            if (apiKey == null || apiKey.isEmpty() || apiKey.equals("")) {
                Log.e("ChatActivity", "API Key is empty or not set");
                runOnUiThread(() -> {
                    addMessage(new ChatMessage(
                        "API Key not configured. Please check your local.properties file.",
                        ChatMessage.MessageType.BOT
                    ));
                });
                return;
            }
            
            // Initialize the GenerativeModel with your API key
            GenerativeModel gm = new GenerativeModel(
                "gemini-1.5-flash-latest",
                apiKey
            );
            
            // Set up system instruction with plant and disease context
            String systemInstructionText = "You are Flora, a helpful plant care assistant. " +
                "The user has a " + plantName + " with " + diseaseName + ". " +
                "Provide specific advice about treating this condition. " +
                "Keep responses concise, friendly, and focused on plant care.";
                
            Content systemInstruction = new Content.Builder()
                .addText(systemInstructionText)
                .build();
                
            // Create the chat instance
            generativeModel = GenerativeModelFutures.from(gm);
            chat = generativeModel.startChat();
            // Set the system instruction as the first message
            chat.sendMessage(systemInstruction);
            
            Log.d("ChatActivity", "Gemini initialized successfully");
            
            // Add a welcome message from the bot
            runOnUiThread(() -> {
                String welcomeMessage = "Hello! I'm Flora, your plant care assistant. How can I help you with your plants today?";
                addMessage(new ChatMessage(welcomeMessage, ChatMessage.MessageType.BOT));
            });
            
        } catch (Exception e) {
            Log.e("ChatActivity", "Error initializing Gemini", e);
            runOnUiThread(() -> {
                addMessage(new ChatMessage(
                    "Error initializing chat: " + e.getMessage() + ". Please check your API key and internet connection.",
                    ChatMessage.MessageType.BOT
                ));
            });
        }
    }

    private void sendMessage() {
        String messageText = messageEditText.getText().toString().trim();
        if (messageText.isEmpty() || chat == null) {
            return;
        }

        // Add user message to UI
        runOnUiThread(() -> {
            addMessage(new ChatMessage(messageText, ChatMessage.MessageType.USER));
            messageEditText.setText("");
            addMessage(new ChatMessage("Typing...", ChatMessage.MessageType.TYPING));
        });

        try {
            // Create content for the API using the Builder pattern
            Content userContent = new Content.Builder()
                .addText(messageText)
                .build();
            
            // Send the message to the Gemini API
            ListenableFuture<GenerateContentResponse> responseFuture = chat.sendMessage(userContent);
            
            Futures.addCallback(responseFuture, new FutureCallback<GenerateContentResponse>() {
                @Override
                public void onSuccess(GenerateContentResponse response) {
                    // Process the response from the bot
                    String botResponse = response.getText();
                    runOnUiThread(() -> {
                        removeTypingIndicator();
                        if (botResponse != null && !botResponse.isEmpty()) {
                            // Clean up the response
                            String cleanedResponse = botResponse
                                .replace("*", "")  // Remove markdown bold/italic
                                .replace("```", "") // Remove code blocks
                                .trim();
                            addMessage(new ChatMessage(cleanedResponse, ChatMessage.MessageType.BOT));
                        } else {
                            addMessage(new ChatMessage(
                                "I didn't get that. Could you please rephrase?", 
                                ChatMessage.MessageType.BOT
                            ));
                        }
                    });
                }

                @Override
                public void onFailure(Throwable t) {
                    runOnUiThread(() -> {
                        removeTypingIndicator();
                        Log.e("ChatActivity", "Error sending message", t);
                        
                        // More detailed error message
                        String errorMessage = "Sorry, I'm having trouble connecting. ";
                        
                        if (t instanceof IOException) {
                            errorMessage += "Please check your internet connection.";
                        } else if (t.getCause() != null && t.getCause().getMessage() != null) {
                            if (t.getCause().getMessage().contains("API key not valid")) {
                                errorMessage = "Invalid API key. Please check your configuration.";
                            } else if (t.getCause().getMessage().contains("PERMISSION_DENIED")) {
                                errorMessage = "API access denied. Please check your API key and permissions.";
                            } else {
                                errorMessage += "Error: " + t.getCause().getMessage();
                            }
                        } else if (t.getMessage() != null) {
                            errorMessage += t.getMessage();
                        }
                        
                        addMessage(new ChatMessage(
                            errorMessage,
                            ChatMessage.MessageType.BOT
                        ));
                    });
                }
            }, mainExecutor);
        } catch (Exception e) {
            runOnUiThread(() -> {
                removeTypingIndicator();
                Log.e("ChatActivity", "Error in sendMessage", e);
                addMessage(new ChatMessage(
                    "An error occurred. Please try again.", 
                    ChatMessage.MessageType.BOT
                ));
            });
        }
    }
    
    private void addMessage(ChatMessage message) {
        chatAdapter.addMessage(message);
        scrollToBottom();
    }

    private void removeTypingIndicator() {
        chatAdapter.removeTypingIndicator();
    }
    
    private void scrollToBottom() {
        int itemCount = chatAdapter.getItemCount();
        if (itemCount > 0) {
            chatRecyclerView.scrollToPosition(itemCount - 1);
        }
    }
}