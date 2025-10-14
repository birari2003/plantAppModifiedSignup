package com.example.plantapp;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int VIEW_TYPE_USER = 0;
    private static final int VIEW_TYPE_BOT = 1;
    private static final int VIEW_TYPE_TYPING = 2;

    private final List<ChatMessage> chatMessages;
    private final LayoutInflater inflater;

    public ChatAdapter(LayoutInflater inflater, List<ChatMessage> chatMessages) {
        this.inflater = inflater;
        this.chatMessages = chatMessages;
    }

    @Override
    public int getItemViewType(int position) {
        ChatMessage message = chatMessages.get(position);
        switch (message.getMessageType()) {
            case USER:
                return VIEW_TYPE_USER;
            case BOT:
                return VIEW_TYPE_BOT;
            case TYPING:
                return VIEW_TYPE_TYPING;
            default:
                return -1;
        }
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        switch (viewType) {
            case VIEW_TYPE_USER:
                return new UserViewHolder(
                    inflater.inflate(R.layout.item_chat_user, parent, false)
                );
            case VIEW_TYPE_BOT:
                return new BotViewHolder(
                    inflater.inflate(R.layout.item_chat_bot, parent, false)
                );
            case VIEW_TYPE_TYPING:
                return new TypingViewHolder(
                    inflater.inflate(R.layout.item_chat_typing, parent, false)
                );
            default:
                throw new IllegalArgumentException("Unknown view type: " + viewType);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ChatMessage message = chatMessages.get(position);
        switch (holder.getItemViewType()) {
            case VIEW_TYPE_USER:
                ((UserViewHolder) holder).bind(message);
                break;
            case VIEW_TYPE_BOT:
                ((BotViewHolder) holder).bind(message);
                break;
            // No binding needed for typing indicator
        }
    }

    @Override
    public int getItemCount() {
        return chatMessages.size();
    }

    public void addMessage(@NonNull ChatMessage message) {
        chatMessages.add(message);
        notifyItemInserted(chatMessages.size() - 1);
        notifyItemRangeChanged(chatMessages.size() - 1, 1);
    }

    public void removeTypingIndicator() {
        for (int i = chatMessages.size() - 1; i >= 0; i--) {
            if (chatMessages.get(i).getMessageType() == ChatMessage.MessageType.TYPING) {
                chatMessages.remove(i);
                notifyItemRemoved(i);
                notifyItemRangeChanged(i, chatMessages.size() - i);
                break;
            }
        }
    }

    public void clear() {
        int size = chatMessages.size();
        chatMessages.clear();
        notifyItemRangeRemoved(0, size);
    }

    // ViewHolder classes
    static class UserViewHolder extends RecyclerView.ViewHolder {
        private final TextView userMessageText;

        UserViewHolder(@NonNull View itemView) {
            super(itemView);
            userMessageText = itemView.findViewById(R.id.userMessageText);
        }

        void bind(@NonNull ChatMessage message) {
            userMessageText.setText(message.getMessage());
        }
    }

    static class BotViewHolder extends RecyclerView.ViewHolder {
        private final TextView botMessageText;

        BotViewHolder(@NonNull View itemView) {
            super(itemView);
            botMessageText = itemView.findViewById(R.id.botMessageText);
        }

        void bind(@NonNull ChatMessage message) {
            botMessageText.setText(message.getMessage());
        }
    }

    static class TypingViewHolder extends RecyclerView.ViewHolder {
        TypingViewHolder(@NonNull View itemView) {
            super(itemView);
        }
    }
}