package com.example.plantapp;

public class ChatMessage {
    public enum MessageType {
        USER,
        BOT,
        TYPING
    }

    private final String message;
    private final MessageType messageType;

    public ChatMessage(String message, MessageType messageType) {
        this.message = message;
        this.messageType = messageType;
    }

    public String getMessage() {
        return message;
    }

    public MessageType getMessageType() {
        return messageType;
    }
}