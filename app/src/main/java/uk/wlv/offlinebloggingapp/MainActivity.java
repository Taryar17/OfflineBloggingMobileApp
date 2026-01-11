package uk.wlv.offlinebloggingapp;

import android.content.DialogInterface;
import android.content.Intent;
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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import java.util.List;

import uk.wlv.offlinebloggingapp.database.DatabaseHelper;

public class MainActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private LinearLayout emptyView;
    private MessageAdapter adapter;
    private DatabaseHelper databaseHelper;
    private Toolbar toolbar;
    private DriveUploadHelper driveUploadHelper;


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
        driveUploadHelper = new DriveUploadHelper(this);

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
                        Intent intent = new Intent(MainActivity.this, CreateEditMessageActivity.class);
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
    private void uploadSelectedMessages() {
        List<Message> selectedMessages = adapter.getSelectedMessages();

        if (selectedMessages.isEmpty()) {
            Toast.makeText(this, "No messages selected", Toast.LENGTH_SHORT).show();
            return;
        }

        showUploadOptionsDialog(selectedMessages);
    }
    private void showUploadOptionsDialog(List<Message> messages) {
        String[] options = {"Mark as Published", "Save to Google Drive", "Cancel"};

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Upload " + messages.size() + " Messages");
        builder.setItems(options, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                switch (which) {
                    case 0:
                        markAsPublished(messages);
                        break;
                    case 1:
                        saveToGoogleDrive(messages);
                        break;
                    case 2:
                        dialog.dismiss();
                        break;
                }
            }
        });
        builder.show();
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
    private void saveToGoogleDrive(List<Message> messages) {
        driveUploadHelper.uploadMessagesToDrive(messages, new DriveUploadHelper.UploadListener() {
            @Override
            public void onUploadSuccess(Uri fileUri, String fileName) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        // Mark all messages as backed up
                        for (Message message : messages) {
                            message.setPublished(true);
                            message.setPlatform("Google Drive");
                            databaseHelper.updateMessage(message);
                        }

                        adapter.clearSelection();
                        loadMessages();
                        updateToolbarTitle();
                        invalidateOptionsMenu();

                        Toast.makeText(MainActivity.this,
                                "Saved " + messages.size() + " messages to Drive: " + fileName,
                                Toast.LENGTH_LONG).show();
                    }
                });
            }

            @Override
            public void onUploadCancel() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(MainActivity.this,
                                "Save cancelled", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onUploadError(String error) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(MainActivity.this,
                                "Error: " + error, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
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
            uploadItem.setTitle("Upload (" + selectedCount + ")");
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
        }  else if (id == R.id.action_exit_selection) {
            exitSelectionMode();
            return true;
        } else if (id == R.id.action_upload_selected) {
            uploadSelectedMessages();
            return true;
        }

        return super.onOptionsItemSelected(item);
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