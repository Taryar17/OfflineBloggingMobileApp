package uk.wlv.offlinebloggingapp;

import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.OnBackPressedDispatcher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import uk.wlv.offlinebloggingapp.database.DatabaseHelper;

public class MainActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private LinearLayout emptyView;
    private MessageAdapter adapter;
    private DatabaseHelper databaseHelper;
    private Toolbar toolbar;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        OnBackPressedCallback callback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (adapter.isSelectionMode()) {
                    exitSelectionMode();
                } else {
                    setEnabled(false);
                    requireActivity().onBackPressed();
                }
            }
        };

        getOnBackPressedDispatcher().addCallback(this, callback);

        // Initialize views
        toolbar = findViewById(R.id.toolbar);
        recyclerView = findViewById(R.id.recyclerView);
        emptyView = findViewById(R.id.emptyView);
        FloatingActionButton fabAdd = findViewById(R.id.fabAdd);

        setupBackPressedHandler();

        // Setup toolbar
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Offline Blogging App");
            getSupportActionBar().setDisplayHomeAsUpEnabled(false);
        }

        // Initialize database helper
        databaseHelper = new DatabaseHelper(this);

        // Setup RecyclerView
        adapter = new MessageAdapter(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        loadMessages();

        adapter.setOnItemClickListener(new MessageAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(int position) {
                if (!adapter.isSelectionMode()) {
                    Message message = adapter.getItemAt(position);
                    if (message != null) {
                        Log.d("MainActivity", "Opening message ID: " + message.getId());
                        // CHANGE: Open ViewMessageActivity instead of CreateEditMessageActivity
                        Intent intent = new Intent(MainActivity.this, ViewMessageActivity.class);
                        intent.putExtra("MESSAGE_ID", (long) message.getId());
                        startActivity(intent);
                    }
                }
            }

            @Override
            public void onItemLongClick(int position) {
                invalidateOptionsMenu();
            }

            @Override
            public void onSelectionChanged(int selectedCount) {
                updateToolbarTitle();
                invalidateOptionsMenu();
            }
        });

        // FAB click listener
        fabAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, CreateEditMessageActivity.class);
                startActivity(intent);
            }
        });
    }


    private void setupBackPressedHandler() {
        OnBackPressedCallback callback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (adapter.isSelectionMode()) {
                    exitSelectionMode();
                } else {
                    setEnabled(false);
                    requireActivity().onBackPressed();
                }
            }
        };

        getOnBackPressedDispatcher().addCallback(this, callback);

    }
    private void exitSelectionMode() {
        adapter.exitSelectionMode();
        updateToolbarTitle();
        invalidateOptionsMenu();
    }


        @Override
    protected void onResume() {
        super.onResume();
        loadMessages();
            if (adapter.isSelectionMode()) {
                adapter.clearSelection();
                updateToolbarTitle();
                invalidateOptionsMenu();
            }
    }

    private void loadMessages() {
        List<Message> messages = databaseHelper.getAllMessages();
        adapter.setMessages(messages);

        if (messages.isEmpty()) {
            recyclerView.setVisibility(View.GONE);
            emptyView.setVisibility(View.VISIBLE);
        } else {
            recyclerView.setVisibility(View.VISIBLE);
            emptyView.setVisibility(View.GONE);
        }
    }

    private void markAsPublished(List<Message> messages) {
        for (Message message : messages) {
            message.setPublished(true);
            databaseHelper.updateMessage(message);
        }

        adapter.clearSelection();
        loadMessages();
        Toast.makeText(this, messages.size() + " messages marked as published",
                Toast.LENGTH_SHORT).show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem deleteItem = menu.findItem(R.id.action_delete_selected);
        MenuItem uploadItem = menu.findItem(R.id.action_upload_selected);
        MenuItem selectAllItem = menu.findItem(R.id.action_select_all);
        MenuItem exitSelectionItem = menu.findItem(R.id.action_exit_selection);

        if (adapter.isSelectionMode()) {
            deleteItem.setVisible(true);
            uploadItem.setVisible(true);
            selectAllItem.setVisible(true);
            exitSelectionItem.setVisible(true);

            int selectedCount = adapter.getSelectedMessages().size();
            deleteItem.setTitle("Delete (" + selectedCount + ")");
            uploadItem.setTitle("Facebook (" + selectedCount + ")");
        } else {
            deleteItem.setVisible(false);
            uploadItem.setVisible(false);
            selectAllItem.setVisible(false);
            exitSelectionItem.setVisible(false);
        }

        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == android.R.id.home) {
            if (adapter.isSelectionMode()) {
                exitSelectionMode();
                return true;
            } else {
                getOnBackPressedDispatcher().onBackPressed();
                return true;
            }
        }

        if (id == R.id.action_search) {
            showSearchDialog();
            return true;
        } else if (id == R.id.action_delete_selected) {
            deleteSelectedMessages();
            return true;
        } else if (id == R.id.action_select_all) {
            adapter.selectAll();
            updateToolbarTitle();
            invalidateOptionsMenu();
            return true;
        } else if (id == R.id.action_upload_selected) {
            // Facebook upload
            uploadSelectedToFacebook();
            return true;
        } else if (id == R.id.action_exit_selection) {
            exitSelectionMode();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void uploadSelectedToFacebook() {
        List<Message> selectedMessages = adapter.getSelectedMessages();

        if (selectedMessages.isEmpty()) {
            Toast.makeText(this, "No messages selected", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show options for how to upload
        showFacebookUploadOptions(selectedMessages);
    }

    private void showFacebookUploadOptions(List<Message> messages) {
        String[] options;

        // Count images
        int imageCount = 0;
        for (Message msg : messages) {
            if (msg.getImage() != null) {
                imageCount++;
            }
        }

        if (messages.size() == 1) {
            options = new String[]{
                    "Share this message" + (imageCount > 0 ? " (with image)" : ""),
                    "Cancel"
            };
        } else {
            options = new String[]{
                    "Combine all into one post" + (imageCount > 0 ? " (" + imageCount + " images)" : ""),
                    "Share first message only",
                    "Cancel"
            };
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Upload to Facebook");
        builder.setItems(options, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                if (messages.size() == 1) {
                    if (which == 0) {
                        uploadSingleToFacebook(messages.get(0));
                    }
                } else {
                    switch (which) {
                        case 0: // Combine all
                            combineAndUploadToFacebook(messages);
                            break;
                        case 1: // Share first only
                            uploadSingleToFacebook(messages.get(0));
                            break;
                        case 2: // Cancel
                            break;
                    }
                }
            }
        });
        builder.show();
    }

    private void combineAndUploadToFacebook(List<Message> messages) {
        // Combine all messages into one text
        StringBuilder combinedText = new StringBuilder();
        combinedText.append("📚 ").append(messages.size()).append(" Messages Combined\n\n");

        for (int i = 0; i < messages.size(); i++) {
            Message msg = messages.get(i);
            combinedText.append("────── ✦ ──────\n");
            combinedText.append("Message ").append(i + 1).append(":\n\n");

            if (msg.getTitle() != null && !msg.getTitle().isEmpty()) {
                combinedText.append("📌 ").append(msg.getTitle()).append("\n\n");
            }

            if (msg.getContent() != null && !msg.getContent().isEmpty()) {
                combinedText.append(msg.getContent()).append("\n\n");
            }

            if (msg.getCategory() != null && !msg.getCategory().isEmpty()) {
                combinedText.append("#").append(msg.getCategory().replace(" ", ""));
            }

            combinedText.append("\n\n");
        }

        combinedText.append("Shared from Offline Blogging App");

        // Collect ALL images from messages
        List<Bitmap> allImages = new ArrayList<>();
        for (Message msg : messages) {
            if (msg.getImage() != null) {
                allImages.add(msg.getImage());
            }
        }

        // Upload to Facebook with multiple images
        uploadToFacebook(combinedText.toString(), allImages, messages, true);
    }

    private void uploadSingleToFacebook(Message message) {
        // Build text from single message
        StringBuilder shareText = new StringBuilder();

        if (message.getTitle() != null && !message.getTitle().isEmpty()) {
            shareText.append("📌 ").append(message.getTitle()).append("\n\n");
        }

        if (message.getContent() != null && !message.getContent().isEmpty()) {
            shareText.append(message.getContent()).append("\n\n");
        }

        if (message.getCategory() != null && !message.getCategory().isEmpty()) {
            shareText.append("#").append(message.getCategory().replace(" ", ""));
        }

        shareText.append("\n\nShared from Offline Blogging App");

        // Collect image (if any)
        List<Bitmap> images = new ArrayList<>();
        if (message.getImage() != null) {
            images.add(message.getImage());
        }

        // Upload to Facebook
        uploadToFacebook(shareText.toString(), images, Arrays.asList(message), false);
    }

    private void uploadToFacebook(String text, List<Bitmap> images, List<Message> messages, boolean isCombined) {
        // Check if Facebook is installed
        if (!isFacebookAppInstalled()) {
            showFacebookNotInstalledDialog(text, images, messages);
            return;
        }

        // Create Facebook share intent
        Intent facebookIntent = createFacebookShareIntent(text, images);

        try {
            // Start Facebook activity
            startActivity(facebookIntent);

            // Show message
            if (isCombined) {
                Toast.makeText(this, "Opening Facebook with combined post...", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Opening Facebook...", Toast.LENGTH_SHORT).show();
            }

            // Mark messages as published
            markMessagesAsPublished(messages, "Facebook");

            // Clear selection
            adapter.clearSelection();
            updateToolbarTitle();
            invalidateOptionsMenu();

        } catch (Exception e) {
            Log.e("MainActivity", "Error sharing to Facebook", e);
            Toast.makeText(this, "Error opening Facebook", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean isFacebookAppInstalled() {
        PackageManager pm = getPackageManager();
        try {
            pm.getPackageInfo("com.facebook.katana", PackageManager.GET_ACTIVITIES);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private void showFacebookNotInstalledDialog(String text, List<Bitmap> images, List<Message> messages) {
        new AlertDialog.Builder(this)
                .setTitle("Facebook Not Installed")
                .setMessage("Facebook app is not installed on your device. Would you like to install it or share using another app?")
                .setPositiveButton("Install Facebook", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        // Open Play Store
                        try {
                            Intent intent = new Intent(Intent.ACTION_VIEW);
                            intent.setData(Uri.parse("market://details?id=com.facebook.katana"));
                            startActivity(intent);
                        } catch (Exception e) {
                            Intent intent = new Intent(Intent.ACTION_VIEW);
                            intent.setData(Uri.parse("https://play.google.com/store/apps/details?id=com.facebook.katana"));
                            startActivity(intent);
                        }
                    }
                })
                .setNegativeButton("Upload Anyway", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        // Fallback to regular share
                        fallbackToRegularShare(text, images, messages);
                    }
                })
                .setNeutralButton("Cancel", null)
                .show();
    }

    private Intent createFacebookShareIntent(String text, List<Bitmap> images) {
        Intent intent = new Intent();

        if (images != null && !images.isEmpty()) {
            // Save images to temp files
            ArrayList<Uri> imageUris = new ArrayList<>();

            try {
                for (int i = 0; i < images.size(); i++) {
                    Bitmap image = images.get(i);
                    File tempFile = File.createTempFile("facebook_image_" + i + "_", ".jpg", getCacheDir());
                    FileOutputStream fos = new FileOutputStream(tempFile);
                    image.compress(Bitmap.CompressFormat.JPEG, 90, fos);
                    fos.flush();
                    fos.close();

                    Uri imageUri = FileProvider.getUriForFile(this,
                            getApplicationContext().getPackageName() + ".provider",
                            tempFile);

                    imageUris.add(imageUri);
                }

                if (imageUris.size() == 1) {
                    // Single image
                    intent.setAction(Intent.ACTION_SEND);
                    intent.setType("image/*");
                    intent.putExtra(Intent.EXTRA_STREAM, imageUris.get(0));
                    intent.putExtra(Intent.EXTRA_TEXT, text);
                } else {
                    // Multiple images
                    intent.setAction(Intent.ACTION_SEND_MULTIPLE);
                    intent.setType("image/*");
                    intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, imageUris);
                    intent.putExtra(Intent.EXTRA_TEXT, text);
                }

                // Grant temporary permission
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

                // Target Facebook specifically
                intent.setPackage("com.facebook.katana");

            } catch (IOException e) {
                Log.e("MainActivity", "Error creating temp files", e);
                // Fallback to text only
                intent.setAction(Intent.ACTION_SEND);
                intent.setType("text/plain");
                intent.putExtra(Intent.EXTRA_TEXT, text);
                intent.setPackage("com.facebook.katana");
            }
        } else {
            // Text-only posts
            intent.setAction(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, text);
            intent.setPackage("com.facebook.katana");
        }

        // Ensure it's a wall post
        intent.putExtra("com.facebook.platform.extra.APPLICATION_ID", "");

        return Intent.createChooser(intent, "Share to Facebook");
    }
    private void fallbackToRegularShare(String text, List<Bitmap> images, List<Message> messages) {
        Intent shareIntent = new Intent();

        if (images != null && !images.isEmpty()) {
            // Save images to temp files
            ArrayList<Uri> imageUris = new ArrayList<>();

            try {
                for (int i = 0; i < images.size(); i++) {
                    Bitmap image = images.get(i);
                    File tempFile = File.createTempFile("share_image_" + i + "_", ".jpg", getCacheDir());
                    FileOutputStream fos = new FileOutputStream(tempFile);
                    image.compress(Bitmap.CompressFormat.JPEG, 90, fos);
                    fos.flush();
                    fos.close();

                    Uri imageUri = FileProvider.getUriForFile(this,
                            getApplicationContext().getPackageName() + ".provider",
                            tempFile);

                    imageUris.add(imageUri);
                }

                if (imageUris.size() == 1) {
                    // Single image
                    shareIntent.setAction(Intent.ACTION_SEND);
                    shareIntent.setType("image/*");
                    shareIntent.putExtra(Intent.EXTRA_STREAM, imageUris.get(0));
                    shareIntent.putExtra(Intent.EXTRA_TEXT, text);
                } else {
                    // Multiple images
                    shareIntent.setAction(Intent.ACTION_SEND_MULTIPLE);
                    shareIntent.setType("image/*");
                    shareIntent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, imageUris);
                    shareIntent.putExtra(Intent.EXTRA_TEXT, text);
                }

                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            } catch (IOException e) {
                shareIntent.setAction(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, text);
            }
        } else {
            shareIntent.setAction(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, text);
        }

        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Shared from Offline Blogging App");

        // Start share activity
        startActivity(Intent.createChooser(shareIntent, "Share Message"));

        // Mark as published
        markMessagesAsPublished(messages, "Shared");
    }
    private void markMessagesAsPublished(List<Message> messages, String platform) {
        for (Message message : messages) {
            message.setPublished(true);
            message.setPlatform(platform);
            databaseHelper.updateMessage(message);
        }

        Toast.makeText(this,
                messages.size() + " message(s) marked as published",
                Toast.LENGTH_SHORT).show();
    }
    private AppCompatActivity requireActivity() {
        return this;
    }

    private void showSearchDialog() {
        Intent intent = new Intent(MainActivity.this, SearchActivity.class);
        startActivity(intent);
    }

    private void deleteSelectedMessages() {
        List<Long> selectedIds = adapter.getSelectedMessageIds();

        if (selectedIds.isEmpty()) {
            Toast.makeText(this, "No messages selected", Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Delete Messages")
                .setMessage("Are you sure you want to delete " + selectedIds.size() + " messages?")
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        databaseHelper.deleteMultipleMessages(selectedIds);
                        adapter.clearSelection();
                        loadMessages();
                        updateToolbarTitle();
                        invalidateOptionsMenu();
                        Toast.makeText(MainActivity.this,
                                "Deleted " + selectedIds.size() + " messages",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
    }
    private void updateToolbarTitle() {
        if (adapter.isSelectionMode()) {
            int selectedCount = adapter.getSelectedMessages().size();
            toolbar.setTitle(selectedCount + " selected");

            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                getSupportActionBar().setHomeAsUpIndicator(android.R.drawable.ic_menu_close_clear_cancel);
            }
        } else {
            toolbar.setTitle("Offline Blogging App");

            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(false);
            }
        }
    }
}