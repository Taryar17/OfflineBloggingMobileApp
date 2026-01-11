package uk.wlv.offlinebloggingapp;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.util.Log;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import android.Manifest;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.io.FileInputStream;
import java.io.OutputStream;

public class DriveUploadHelper {

    private static final String TAG = "DriveUploadHelper";
    private static final int REQUEST_CODE_SAVE_FILE = 3001;

    private Context context;
    private UploadListener listener;

    public interface UploadListener {
        void onUploadSuccess(Uri fileUri, String fileName);
        void onUploadCancel();
        void onUploadError(String error);
    }

    public DriveUploadHelper(Context context) {
        this.context = context;
    }

    public void uploadMessageToDrive(Message message, UploadListener listener) {
        this.listener = listener;

        try {
            // Create a file for the message
            File messageFile = createMessageFile(message);

            // Create content URI for the file
            Uri fileUri = FileProvider.getUriForFile(context,
                    context.getApplicationContext().getPackageName() + ".provider",
                    messageFile);

            saveFileToDrive(messageFile, fileUri, message.getTitle());

        } catch (Exception e) {
            Log.e(TAG, "Error preparing upload", e);
            if (listener != null) {
                listener.onUploadError("Error: " + e.getMessage());
            }
        }
    }

    public void uploadMessagesToDrive(java.util.List<Message> messages, UploadListener listener) {
        this.listener = listener;

        try {
            if (messages.size() == 1) {
                // Single message - upload normally
                uploadMessageToDrive(messages.get(0), listener);
            } else {
                // Multiple messages - create a zip or folder
                Toast.makeText(context,
                        "Creating backup file for " + messages.size() + " messages...",
                        Toast.LENGTH_SHORT).show();

                // Create a combined backup file
                File backupFile = createBackupFile(messages);
                Uri fileUri = FileProvider.getUriForFile(context,
                        context.getApplicationContext().getPackageName() + ".provider",
                        backupFile);

                saveFileToDrive(backupFile, fileUri, "Messages_Backup");
            }

        } catch (Exception e) {
            Log.e(TAG, "Error preparing batch upload", e);
            if (listener != null) {
                listener.onUploadError("Error: " + e.getMessage());
            }
        }
    }

    private File createMessageFile(Message message) throws IOException {
        // Create filename with timestamp
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        String fileName = "Message_" +
                (message.getTitle() != null ? message.getTitle().replaceAll("[^a-zA-Z0-9]", "_") : "Untitled") +
                "_" + timeStamp + ".txt";

        File storageDir = context.getCacheDir();
        File file = new File(storageDir, fileName);

        try (FileOutputStream fos = new FileOutputStream(file)) {
            String content = formatMessageForFile(message);
            fos.write(content.getBytes());
            fos.flush();
        }

        return file;
    }

    private File createBackupFile(java.util.List<Message> messages) throws IOException {
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        String fileName = "Messages_Backup_" + timeStamp + ".txt";

        File storageDir = context.getCacheDir();
        File file = new File(storageDir, fileName);

        try (FileOutputStream fos = new FileOutputStream(file)) {
            StringBuilder content = new StringBuilder();
            content.append("=== MESSAGES BACKUP ===\n");
            content.append("Total Messages: ").append(messages.size()).append("\n");
            content.append("Backup Date: ").append(new Date().toString()).append("\n");
            content.append("=================================\n\n");

            for (int i = 0; i < messages.size(); i++) {
                Message message = messages.get(i);
                content.append("MESSAGE ").append(i + 1).append(":\n");
                content.append("=================================\n");
                content.append(formatMessageForFile(message));
                content.append("\n=================================\n\n");
            }

            fos.write(content.toString().getBytes());
            fos.flush();
        }

        return file;
    }

    private String formatMessageForFile(Message message) {
        StringBuilder content = new StringBuilder();

        content.append("Title: ").append(message.getTitle() != null ? message.getTitle() : "Untitled").append("\n");
        content.append("Category: ").append(message.getCategory() != null ? message.getCategory() : "Uncategorized").append("\n");
        content.append("Created: ").append(message.getCreatedAt() != null ? message.getCreatedAt() : "Unknown").append("\n");
        content.append("Published: ").append(message.isPublished() ? "Yes" : "No").append("\n");
        content.append("Platform: ").append(message.getPlatform() != null ? message.getPlatform() : "None").append("\n");
        content.append("\n");
        content.append("Content:\n");
        content.append("--------\n");
        content.append(message.getContent() != null ? message.getContent() : "").append("\n");

        if (message.getImage() != null) {
            content.append("\n[This message includes an image]\n");
        }

        return content.toString();
    }

    private void saveFileToDrive(File file, Uri fileUri, String suggestedName) {
        try {

            String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
            String fileName = suggestedName + "_" + timeStamp + ".txt";

            boolean success = false;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                success = saveToDownloadsAndroid10(file, fileName);
            } else {

                success = saveToDownloadsLegacy(file, fileName);
            }

            if (success) {
                Toast.makeText(context,
                        "File saved to Downloads: " + fileName,
                        Toast.LENGTH_LONG).show();

                if (listener != null) {
                    Uri downloadsUri = Uri.parse("content://downloads/public_downloads");
                    listener.onUploadSuccess(downloadsUri, fileName);
                }
            } else {
                if (listener != null) {
                    listener.onUploadError("Failed to save file. Check storage permissions.");
                }
            }

        } catch (Exception e) {
            Log.e(TAG, "Error saving file", e);
            if (listener != null) {
                listener.onUploadError("Error: " + e.getMessage());
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.Q)
    private boolean saveToDownloadsAndroid10(File sourceFile, String fileName) {
        try {
            ContentResolver resolver = context.getContentResolver();
            ContentValues contentValues = new ContentValues();
            contentValues.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            contentValues.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
            contentValues.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);

            Uri collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            Uri fileUri = resolver.insert(collection, contentValues);

            if (fileUri != null) {
                try (OutputStream outputStream = resolver.openOutputStream(fileUri);
                     FileInputStream inputStream = new FileInputStream(sourceFile)) {

                    byte[] buffer = new byte[4096];
                    int bytesRead;
                    while ((bytesRead = inputStream.read(buffer)) != -1) {
                        outputStream.write(buffer, 0, bytesRead);
                    }
                    return true;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error saving to Downloads (Android 10+)", e);
        }
        return false;
    }

    private boolean saveToDownloadsLegacy(File sourceFile, String fileName) {
        try {
            // Check storage permission
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                // Request permission
                ActivityCompat.requestPermissions((Activity) context,
                        new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                        999);
                return false;
            }

            File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (!downloadsDir.exists()) {
                downloadsDir.mkdirs();
            }

            File destinationFile = new File(downloadsDir, fileName);

            try (FileInputStream inputStream = new FileInputStream(sourceFile);
                 FileOutputStream outputStream = new FileOutputStream(destinationFile)) {

                byte[] buffer = new byte[4096];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }
                return true;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error saving to Downloads (Legacy)", e);
        }
        return false;
    }

    public void handleActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        if (requestCode == REQUEST_CODE_SAVE_FILE) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                // saved successfully
                Uri uri = data.getData();
                String fileName = getFileName(uri);

                if (listener != null) {
                    listener.onUploadSuccess(uri, fileName);
                }
            } else if (resultCode == Activity.RESULT_CANCELED) {
                // User cancelled
                if (listener != null) {
                    listener.onUploadCancel();
                }
            }
        }
    }

    private String getFileName(Uri uri) {
        String result = null;
        if (uri.getScheme().equals("content")) {
            try {
                ContentResolver cr = context.getContentResolver();
                android.database.Cursor cursor = cr.query(uri, null, null, null, null);
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (nameIndex != -1) {
                        result = cursor.getString(nameIndex);
                    }
                    cursor.close();
                }
            } catch (Exception e) {
                Log.e(TAG, "Error getting filename", e);
            }
        }

        if (result == null) {
            result = uri.getPath();
            int cut = result.lastIndexOf('/');
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }

        return result;
    }
}