package uk.wlv.offlinebloggingapp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.text.format.DateUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.MessageViewHolder> {

    private Context context;
    private List<Message> messageList;
    private List<Message> selectedMessages;
    private boolean isSelectionMode = false;
    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(int position);
        void onItemLongClick(int position);
        void onSelectionChanged(int selectedCount);
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    public MessageAdapter(Context context) {
        this.context = context;
        this.messageList = new ArrayList<>();
        this.selectedMessages = new ArrayList<>();
    }

    public void setMessages(List<Message> messages) {
        this.messageList = messages;
        notifyDataSetChanged();
    }

    public Message getItemAt(int position) {
        if (position >= 0 && position < messageList.size()) {
            return messageList.get(position);
        }
        return null;
    }


    @NonNull
    @Override
    public MessageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_message, parent, false);
        return new MessageViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MessageViewHolder holder, int position) {

        Message message = messageList.get(position);

        holder.textViewTitle.setText(message.getTitle());

        String content = message.getContent();
        if (content.length() > 100) {
            content = content.substring(0, 100) + "...";
        }
        holder.textViewContent.setText(content);

        holder.textViewCategory.setText(message.getCategory());

        String timeAgo = getTimeAgo(message.getCreatedAt());
        holder.textViewDate.setText(timeAgo);

        if (message.getImage() != null) {
            holder.imageViewThumbnail.setImageBitmap(message.getImage());
        } else {
            holder.imageViewThumbnail.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        if (message.isPublished()) {
            holder.imageViewPublished.setVisibility(View.VISIBLE);
        } else {
            holder.imageViewPublished.setVisibility(View.GONE);
        }

        // Handle selection mode
        if (isSelectionMode) {
            holder.checkboxSelect.setVisibility(View.VISIBLE);
            holder.checkboxSelect.setChecked(selectedMessages.contains(message));
        } else {
            holder.checkboxSelect.setVisibility(View.GONE);
            holder.checkboxSelect.setChecked(false);
        }

        // Store position in tag to avoid position issues
        holder.itemView.setTag(position);
        holder.checkboxSelect.setTag(position);

        // Clear previous listeners
        holder.checkboxSelect.setOnCheckedChangeListener(null);
        holder.itemView.setOnClickListener(null);
        holder.itemView.setOnLongClickListener(null);

        // Set checkbox listener
        holder.checkboxSelect.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                int pos = holder.getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && pos < messageList.size()) {
                    Message msg = messageList.get(pos);
                    if (isChecked) {
                        if (!selectedMessages.contains(msg)) {
                            selectedMessages.add(msg);
                        }
                    } else {
                        selectedMessages.remove(msg);
                    }

                    if (listener != null) {
                        listener.onSelectionChanged(selectedMessages.size());
                    }
                }
            }
        });

        // Set item click listener
        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int pos = holder.getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    if (isSelectionMode) {
                        // In selection mode, toggle checkbox
                        boolean isChecked = !selectedMessages.contains(messageList.get(pos));
                        holder.checkboxSelect.setChecked(isChecked);
                    } else if (listener != null) {
                        listener.onItemClick(pos);
                    }
                }
            }
        });


        holder.itemView.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                int pos = holder.getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && context instanceof SearchActivity) {

                    Toast.makeText(context, "Cannot select messages in search", Toast.LENGTH_SHORT).show();
                    return true;
                }

                if (pos != RecyclerView.NO_POSITION && !isSelectionMode) {
                    isSelectionMode = true;
                    if (!selectedMessages.contains(messageList.get(pos))) {
                        selectedMessages.add(messageList.get(pos));
                    }
                    if (listener != null) {
                        listener.onItemLongClick(pos);
                        listener.onSelectionChanged(selectedMessages.size());
                    }

                    notifyDataSetChanged();
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    public int getItemCount() {
        return messageList.size();
    }

    public List<Message> getSelectedMessages() {
        return new ArrayList<>(selectedMessages);
    }

    public List<Long> getSelectedMessageIds() {
        List<Long> ids = new ArrayList<>();
        for (Message message : selectedMessages) {
            ids.add((long) message.getId());
        }
        return ids;
    }

    public void clearSelection() {
        selectedMessages.clear();
        notifyDataSetChanged();

        if (listener != null) {
            listener.onSelectionChanged(0);
        }
    }

    public void selectAll() {
        selectedMessages.clear();
        selectedMessages.addAll(messageList);
        isSelectionMode = true;
        notifyDataSetChanged();
    }

    public void exitSelectionMode() {
        isSelectionMode = false;
        selectedMessages.clear();
        notifyDataSetChanged();

        if (listener != null) {
            listener.onSelectionChanged(0);
        }
    }
    public boolean isSelectionMode() {
        return isSelectionMode;
    }

    private String getTimeAgo(String dateString) {
        if (dateString == null || dateString.isEmpty()) {
            return "Just now";
        }

        try {
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = format.parse(dateString);

            if (date == null) {
                return "Just now";
            }

            long timeInMillis = date.getTime();
            long now = System.currentTimeMillis();


            CharSequence timeAgo = DateUtils.getRelativeTimeSpanString(
                    timeInMillis,
                    now,
                    DateUtils.MINUTE_IN_MILLIS,
                    DateUtils.FORMAT_ABBREV_RELATIVE
            );

            return timeAgo.toString();

        } catch (ParseException e) {
            Log.e("MessageAdapter", "Error parsing date: " + dateString, e);
            try {

                long timestamp = Long.parseLong(dateString);
                long now = System.currentTimeMillis();

                CharSequence timeAgo = DateUtils.getRelativeTimeSpanString(
                        timestamp,
                        now,
                        DateUtils.MINUTE_IN_MILLIS,
                        DateUtils.FORMAT_ABBREV_RELATIVE
                );

                return timeAgo.toString();
            } catch (NumberFormatException e2) {
                return "Just now";
            }
        }
    }

    static class MessageViewHolder extends RecyclerView.ViewHolder {
        TextView textViewTitle, textViewContent, textViewCategory, textViewDate;
        ImageView imageViewThumbnail, imageViewPublished;
        CheckBox checkboxSelect;

        public MessageViewHolder(@NonNull View itemView) {
            super(itemView);
            textViewTitle = itemView.findViewById(R.id.textViewTitle);
            textViewContent = itemView.findViewById(R.id.textViewContent);
            textViewCategory = itemView.findViewById(R.id.textViewCategory);
            textViewDate = itemView.findViewById(R.id.textViewDate);
            imageViewThumbnail = itemView.findViewById(R.id.imageViewThumbnail);
            imageViewPublished = itemView.findViewById(R.id.imageViewPublished);
            checkboxSelect = itemView.findViewById(R.id.checkboxSelect);
        }
    }
}