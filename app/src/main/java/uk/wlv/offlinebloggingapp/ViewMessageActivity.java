package uk.wlv.offlinebloggingapp;

import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.android.material.appbar.MaterialToolbar;

import java.io.File;
import java.io.FileOutputStream;

import uk.wlv.offlinebloggingapp.database.DatabaseHelper;

public class ViewMessageActivity extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private TextView textViewTitle, textViewCategory, textViewContent, textViewDate;
    private ImageView imageViewMessage;
    private Button btnEdit, btnShare;

    private DatabaseHelper databaseHelper;
    private Message currentMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_view_message);

        // Initialize database helper
        databaseHelper = new DatabaseHelper(this);

        // Initialize views
        initializeViews();

        // Setup toolbar
        setupToolbar();

        // Get message ID from intent
        long messageId = getIntent().getLongExtra("MESSAGE_ID", -1);
        if (messageId != -1) {
            loadMessage(messageId);
        } else {
            Toast.makeText(this, "Message not found", Toast.LENGTH_SHORT).show();
            finish();
        }

        // Setup button listeners
        setupButtonListeners();
    }

    private void initializeViews() {
        toolbar = findViewById(R.id.toolbar);
        textViewTitle = findViewById(R.id.textViewTitle);
        textViewCategory = findViewById(R.id.textViewCategory);
        textViewContent = findViewById(R.id.textViewContent);
        textViewDate = findViewById(R.id.textViewDate);
        imageViewMessage = findViewById(R.id.imageViewMessage);
        btnEdit = findViewById(R.id.btnEdit);
        btnShare = findViewById(R.id.btnShare);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }

        toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBackPressed();
            }
        });
    }

    private void loadMessage(long messageId) {
        currentMessage = databaseHelper.getMessage(messageId);
        if (currentMessage != null) {
            // Set title
            textViewTitle.setText(currentMessage.getTitle() != null ? currentMessage.getTitle() : "");

            // Set category - FIXED
            if (currentMessage.getCategory() != null && !currentMessage.getCategory().isEmpty()) {
                textViewCategory.setText(currentMessage.getCategory());
                textViewCategory.setVisibility(View.VISIBLE);
            } else {
                textViewCategory.setVisibility(View.GONE);
            }

            // Set content (full content, no truncation)
            textViewContent.setText(currentMessage.getContent() != null ? currentMessage.getContent() : "");

            // Set date - FIXED to show relative time
            String timeAgo = getTimeAgo(currentMessage.getCreatedAt());
            textViewDate.setText("Posted: " + timeAgo); // Changed from "Posted: " + timeAgo

            // Set image if exists
            if (currentMessage.getImage() != null) {
                imageViewMessage.setImageBitmap(currentMessage.getImage());
                imageViewMessage.setVisibility(View.VISIBLE);
            } else {
                imageViewMessage.setVisibility(View.GONE);
            }

            // Set toolbar title
            if (getSupportActionBar() != null) {
                getSupportActionBar().setTitle("View Message");
            }
        }
    }

    private void setupButtonListeners() {
        // Edit button
        btnEdit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (currentMessage != null) {
                    Intent intent = new Intent(ViewMessageActivity.this, CreateEditMessageActivity.class);
                    intent.putExtra("MESSAGE_ID", (long) currentMessage.getId());
                    startActivity(intent);
                }
            }
        });

        // Share button
        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (currentMessage != null) {
                    shareMessage();
                }
            }
        });
    }

    private void shareMessage() {
        if (currentMessage == null) return;

        // Use the same share logic from CreateEditMessageActivity
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        StringBuilder shareText = new StringBuilder();

        if (currentMessage.getTitle() != null) {
            shareText.append(currentMessage.getTitle()).append("\n\n");
        }
        if (currentMessage.getContent() != null) {
            shareText.append(currentMessage.getContent()).append("\n\n");
        }
        if (currentMessage.getCategory() != null && !currentMessage.getCategory().isEmpty()) {
            shareText.append("Category: ").append(currentMessage.getCategory()).append("\n");
        }

        if (currentMessage.getImage() != null) {
            shareIntent.setType("image/*");
            try {
                File tempFile = File.createTempFile("share_image_", ".jpg", getCacheDir());
                FileOutputStream fos = new FileOutputStream(tempFile);
                currentMessage.getImage().compress(Bitmap.CompressFormat.JPEG, 90, fos);
                fos.flush();
                fos.close();

                Uri imageUri = androidx.core.content.FileProvider.getUriForFile(this,
                        getApplicationContext().getPackageName() + ".provider",
                        tempFile);

                shareIntent.putExtra(Intent.EXTRA_STREAM, imageUri);
                shareIntent.putExtra(Intent.EXTRA_TEXT, shareText.toString());
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception e) {
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, shareText.toString());
            }
        } else {
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, shareText.toString());
        }

        shareIntent.putExtra(Intent.EXTRA_SUBJECT, currentMessage.getTitle() != null ?
                currentMessage.getTitle() : "Shared Message");

        startActivity(Intent.createChooser(shareIntent, "Share Message"));
    }


    private String getTimeAgo(String dateString) {
        // Use the same time ago logic from MessageAdapter
        try {
            java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault());
            java.util.Date date = format.parse(dateString);

            if (date == null) {
                return "Just now";
            }

            long timeInMillis = date.getTime();
            long now = System.currentTimeMillis();

            CharSequence timeAgo = android.text.format.DateUtils.getRelativeTimeSpanString(
                    timeInMillis,
                    now,
                    android.text.format.DateUtils.MINUTE_IN_MILLIS,
                    android.text.format.DateUtils.FORMAT_ABBREV_RELATIVE
            );

            return timeAgo.toString();
        } catch (Exception e) {
            return "Just now";
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_view_message, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.action_delete) {
            deleteMessage();
            return true;
        } else if (id == android.R.id.home) {
            onBackPressed();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void deleteMessage() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Delete Message")
                .setMessage("Are you sure you want to delete this message?")
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (currentMessage != null) {
                            databaseHelper.deleteMessage(currentMessage.getId());
                            Toast.makeText(ViewMessageActivity.this, "Message deleted", Toast.LENGTH_SHORT).show();
                            finish();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Refresh message data if returning from edit
        if (currentMessage != null) {
            loadMessage(currentMessage.getId());
        }
    }
}