package uk.wlv.offlinebloggingapp;


import android.Manifest;
import android.app.Activity;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;


import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import uk.wlv.offlinebloggingapp.database.DatabaseHelper;

public class CreateEditMessageActivity extends AppCompatActivity {

    // UI Elements
    private EditText editTextTitle, editTextCategory, editTextContent;
    private ImageView imageViewPreview;
    private Button btnGallery, btnCamera, btnRemoveImage;
    private Button btnSave, btnCancel, btnShare;

    // Database Helper
    private DatabaseHelper databaseHelper;
    private Button btnUpload;

    // Message data
    private Message currentMessage;
    private Bitmap selectedImage;
    private String currentPhotoPath;
    private boolean isImageRemoved = false;
    private DriveUploadHelper driveUploadHelper;
    private static final int REQUEST_DRIVE_UPLOAD = 1004;

    private static final String FACEBOOK_PACKAGE = "com.facebook.katana";
    private static final String FACEBOOK_LITE_PACKAGE = "com.facebook.lite";

    private Button btnFacebookUpload;
    // Constants
    private static final int REQUEST_IMAGE_CAPTURE = 1;
    private static final int REQUEST_IMAGE_PICK = 2;
    private static final int REQUEST_CAMERA_PERMISSION = 100;
    private static final int REQUEST_STORAGE_PERMISSION = 101;
    private static final int REQUEST_MANAGE_STORAGE = 102;
    private static final String TAG = "CreateEditActivity";

    private static final int REQUEST_CAMERA_ACTIVITY = 1001;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_edit_message);

        Log.d(TAG, "onCreate: Activity started");

        // Initialize database helper
        databaseHelper = new DatabaseHelper(this);
        btnUpload = findViewById(R.id.btnUpload);
        driveUploadHelper = new DriveUploadHelper(this);
        initializeViews();

        // Check if we're editing an existing message
        long messageId = getIntent().getLongExtra("MESSAGE_ID", -1);
        Log.d(TAG, "Message ID from intent: " + messageId);

        if (messageId != -1) {
            currentMessage = databaseHelper.getMessage(messageId);
            Log.d(TAG, "Current message loaded: " + (currentMessage != null));

            if (currentMessage != null) {
                Log.d(TAG, "Message details - Title: " + currentMessage.getTitle() +
                        ", Content length: " + (currentMessage.getContent() != null ? currentMessage.getContent().length() : 0));
                loadMessageData();

                invalidateOptionsMenu();
            } else {
                Toast.makeText(this, "Message not found", Toast.LENGTH_SHORT).show();
                finish();
            }
        } else {
            // Creating new message
            Log.d(TAG, "Creating new message");
            currentMessage = new Message();
            currentMessage.setPublished(false);
            currentMessage.setPlatform("None");
            loadMessageData();
        }
        setupButtonListeners();
    }


    private void initializeViews() {
        editTextTitle = findViewById(R.id.editTextTitle);
        editTextCategory = findViewById(R.id.editTextCategory);
        editTextContent = findViewById(R.id.editTextContent);
        imageViewPreview = findViewById(R.id.imageViewPreview);
        btnGallery = findViewById(R.id.btnGallery);
        btnCamera = findViewById(R.id.btnCamera);
        btnRemoveImage = findViewById(R.id.btnRemoveImage);
        btnSave = findViewById(R.id.btnSave);
        btnCancel = findViewById(R.id.btnCancel);
        btnShare = findViewById(R.id.btnShare);
        btnFacebookUpload = findViewById(R.id.btnFacebookUpload);
    }

    private void loadMessageData() {
        Log.d(TAG, "loadMessageData called");
        Log.d(TAG, "Title: " + currentMessage.getTitle());
        Log.d(TAG, "Category: " + currentMessage.getCategory());
        Log.d(TAG, "Content: " + (currentMessage.getContent() != null ? "Length: " + currentMessage.getContent().length() : "null"));

        editTextTitle.setText(currentMessage.getTitle() != null ? currentMessage.getTitle() : "");
        editTextCategory.setText(currentMessage.getCategory() != null ? currentMessage.getCategory() : "");
        editTextContent.setText(currentMessage.getContent() != null ? currentMessage.getContent() : "");

        isImageRemoved = false;
        // Load image if exists
        if (currentMessage.getImage() != null) {
            Log.d(TAG, "Loading image from message");
            selectedImage = currentMessage.getImage();
            imageViewPreview.setImageBitmap(selectedImage);
            btnRemoveImage.setVisibility(View.VISIBLE);
        } else {
            Log.d(TAG, "No image in message");
            selectedImage = null;
            imageViewPreview.setImageResource(android.R.drawable.ic_menu_gallery);
            btnRemoveImage.setVisibility(View.GONE);
        }

        // Show share button for existing messages
        if (currentMessage.getId() > 0) {
            btnShare.setVisibility(View.VISIBLE);
            btnUpload.setVisibility(View.VISIBLE);
            btnFacebookUpload.setVisibility(View.VISIBLE);
        } else {
            btnShare.setVisibility(View.GONE);
            btnUpload.setVisibility(View.GONE);
            btnFacebookUpload.setVisibility(View.GONE);
        }
    }

    private void setupButtonListeners() {
        // Gallery button
        btnGallery.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "Gallery button clicked");
                pickImageFromGallery();
            }
        });
        btnFacebookUpload.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                uploadToFacebook();
            }
        });

        // Camera button
        btnCamera.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "Camera button clicked");
                takePhotoWithCamera();
            }
        });

        // Remove Image button
        btnRemoveImage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                removeSelectedImage();
            }
        });

        // Save button
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "Save button clicked");
                saveMessage();
            }
        });

        // Cancel button
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        // Share button
        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shareMessage();
            }
        });
        btnUpload.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                uploadToGoogleDrive();
            }
        });
    }

    private void uploadToGoogleDrive() {
        if (currentMessage == null) {
            Toast.makeText(this, "No message to upload", Toast.LENGTH_SHORT).show();
            return;
        }

        driveUploadHelper.uploadMessageToDrive(currentMessage, new DriveUploadHelper.UploadListener() {
            @Override
            public void onUploadSuccess(Uri fileUri, String fileName) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(CreateEditMessageActivity.this,
                                "Uploaded to Google Drive: " + fileName, Toast.LENGTH_LONG).show();

                        // Mark message as backed up
                        currentMessage.setPublished(true);
                        currentMessage.setPlatform("Google Drive");
                        databaseHelper.updateMessage(currentMessage);
                        loadMessageData();
                    }
                });
            }

            @Override
            public void onUploadCancel() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(CreateEditMessageActivity.this,
                                "Upload cancelled", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onUploadError(String error) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(CreateEditMessageActivity.this,
                                "Upload error: " + error, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }
    private void pickImageFromGallery() {
        Log.d(TAG, "pickImageFromGallery called");

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            openGallery();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager()) {
                openGallery();
            } else {

                try {
                    openGallery();
                } catch (SecurityException e) {
                    showStoragePermissionDialog();
                }
            }
        } else {

            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},
                        REQUEST_STORAGE_PERMISSION);
            } else {
                openGallery();
            }
        }
    }

    private void uploadToFacebook() {
        if (currentMessage == null) {
            Toast.makeText(this, "No message to upload", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!isFacebookAppInstalled()) {
            showFacebookInstallDialog();
            return;
        }
        String title = currentMessage.getTitle();
        String content = currentMessage.getContent();
        String category = currentMessage.getCategory();
        Bitmap image = currentMessage.getImage();

        StringBuilder shareText = new StringBuilder();
        if (title != null && !title.isEmpty()) {
            shareText.append(title).append("\n\n");
        }
        if (content != null && !content.isEmpty()) {
            shareText.append(content).append("\n\n");
        }
        if (category != null && !category.isEmpty()) {
            shareText.append("#").append(category.replace(" ", "")).append(" ");
        }
        shareText.append("\n\nUploaded from Offline Blogging App");


        Intent facebookIntent = createFacebookShareIntent(shareText.toString(), image);

        try {
            startActivity(facebookIntent);

            currentMessage.setPublished(true);
            currentMessage.setPlatform("Facebook");
            databaseHelper.updateMessage(currentMessage);

            Toast.makeText(this, "Opening Facebook...", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Error uploading to Facebook", e);
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();

            fallbackToRegularShare(shareText.toString(), image);
        }
    }

    private boolean isFacebookAppInstalled() {
        PackageManager pm = getPackageManager();
        try {
            pm.getPackageInfo(FACEBOOK_PACKAGE, PackageManager.GET_ACTIVITIES);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            try {
                pm.getPackageInfo(FACEBOOK_LITE_PACKAGE, PackageManager.GET_ACTIVITIES);
                return true;
            } catch (PackageManager.NameNotFoundException e2) {
                return false;
            }
        }
    }

    private void showFacebookInstallDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Facebook Not Installed")
                .setMessage("Facebook app is not installed. Would you like to install it?")
                .setPositiveButton("Install", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        openFacebookInPlayStore();
                    }
                })
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Share Anyway", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        shareMessage();
                    }
                })
                .show();
    }

    private void openFacebookInPlayStore() {
        try {
            Intent playStoreIntent = new Intent(Intent.ACTION_VIEW);
            playStoreIntent.setData(Uri.parse("market://details?id=" + FACEBOOK_PACKAGE));
            startActivity(playStoreIntent);
        } catch (Exception e) {
            // open browser
            Intent browserIntent = new Intent(Intent.ACTION_VIEW);
            browserIntent.setData(Uri.parse("https://play.google.com/store/apps/details?id=" + FACEBOOK_PACKAGE));
            startActivity(browserIntent);
        }
    }

    private Intent createFacebookShareIntent(String text, Bitmap image) {
        Intent intent = new Intent(Intent.ACTION_SEND);

        if (image != null) {
            // For image + text posts
            intent.setType("image/*");

            try {
                File tempFile = saveBitmapToTempFile(image, "facebook_share_");
                Uri imageUri = FileProvider.getUriForFile(this,
                        getApplicationContext().getPackageName() + ".provider",
                        tempFile);

                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

                intent.putExtra(Intent.EXTRA_STREAM, imageUri);
                intent.putExtra(Intent.EXTRA_TEXT, text);
                intent.setPackage(FACEBOOK_PACKAGE);
                intent.putExtra(Intent.EXTRA_TITLE, "Upload to Facebook");

            } catch (IOException e) {
                Log.e(TAG, "Error creating temp file for Facebook", e);
                intent.setType("text/plain");
                intent.putExtra(Intent.EXTRA_TEXT, text);
            }
        } else {
            // For text-only posts
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, text);
            intent.setPackage(FACEBOOK_PACKAGE);
        }

        intent.putExtra("com.facebook.platform.extra.APPLICATION_ID", "your_app_id_here");
        intent.putExtra("com.facebook.platform.extra.PLACE", "");

        return Intent.createChooser(intent, "Upload to Facebook");
    }

    private File saveBitmapToTempFile(Bitmap bitmap, String prefix) throws IOException {
        File tempFile = File.createTempFile(prefix, ".jpg", getCacheDir());
        FileOutputStream fos = new FileOutputStream(tempFile);
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos);
        fos.flush();
        fos.close();
        return tempFile;
    }

    private void fallbackToRegularShare(String text, Bitmap image) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);

        if (image != null) {
            shareIntent.setType("image/*");
            try {
                File tempFile = saveBitmapToTempFile(image, "share_");
                Uri imageUri = FileProvider.getUriForFile(this,
                        getApplicationContext().getPackageName() + ".provider",
                        tempFile);
                shareIntent.putExtra(Intent.EXTRA_STREAM, imageUri);
                shareIntent.putExtra(Intent.EXTRA_TEXT, text);
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (IOException e) {
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, text);
            }
        } else {
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, text);
        }
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Uploaded from Offline Blogging App");
        startActivity(Intent.createChooser(shareIntent, "Upload Message"));
    }


    private void showStoragePermissionDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Storage Permission")
                .setMessage("This app needs access to your storage to select images. " +
                        "Please grant permission in the next screen.")
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        requestManageStoragePermission();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }


    private void requestManageStoragePermission() {
        Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
        Uri uri = Uri.fromParts("package", getPackageName(), null);
        intent.setData(uri);
        startActivityForResult(intent, REQUEST_MANAGE_STORAGE);
    }

    private void openGallery() {
        try {
            Intent intent = new Intent(Intent.ACTION_PICK);
            intent.setType("image/*");

            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivityForResult(Intent.createChooser(intent, "Select Image"), REQUEST_IMAGE_PICK);
            } else {

                Intent fallbackIntent = new Intent(Intent.ACTION_GET_CONTENT);
                fallbackIntent.setType("image/*");
                fallbackIntent.addCategory(Intent.CATEGORY_OPENABLE);

                if (fallbackIntent.resolveActivity(getPackageManager()) != null) {
                    startActivityForResult(Intent.createChooser(fallbackIntent, "Select Image"), REQUEST_IMAGE_PICK);
                } else {
                    Toast.makeText(this, "No app available to select images", Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error opening gallery", e);
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void takePhotoWithCamera() {
        Log.d(TAG, "takePhotoWithCamera called");

        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            Toast.makeText(this, "This device has no camera", Toast.LENGTH_SHORT).show();
            return;
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA},
                    REQUEST_CAMERA_PERMISSION);
        } else {
            startCameraActivity();
        }
    }
    private void startCameraActivity() {
        Intent cameraIntent = new Intent(this, CameraActivity.class);
        startActivityForResult(cameraIntent, REQUEST_CAMERA_ACTIVITY);
    }


    private void openCamera() {
        try {
            Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            if (takePictureIntent.resolveActivity(getPackageManager()) != null) {
                File photoFile = null;
                try {
                    photoFile = createImageFile();
                    Log.d(TAG, "Photo file created: " + (photoFile != null));
                } catch (IOException ex) {
                    Log.e(TAG, "Error creating image file", ex);
                    Toast.makeText(this, "Error creating image file", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (photoFile != null) {
                    Uri photoURI = FileProvider.getUriForFile(this,
                            getApplicationContext().getPackageName() + ".provider",
                            photoFile);
                    Log.d(TAG, "Photo URI: " + photoURI);
                    takePictureIntent.putExtra(MediaStore.EXTRA_OUTPUT, photoURI);
                    takePictureIntent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    startActivityForResult(takePictureIntent, REQUEST_IMAGE_CAPTURE);
                }
            } else {
                showNoCameraAppDialog();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error opening camera", e);
            Toast.makeText(this, "Error opening camera: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    private void showNoCameraAppDialog() {
        new AlertDialog.Builder(this)
                .setTitle("No Camera App")
                .setMessage("No camera app found. Would you like to install one from Play Store?")
                .setPositiveButton("Yes", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            Intent playStoreIntent = new Intent(Intent.ACTION_VIEW);
                            playStoreIntent.setData(Uri.parse("market://details?id=com.google.android.GoogleCamera"));
                            startActivity(playStoreIntent);
                        } catch (Exception e) {
                            // open browser
                            Intent browserIntent = new Intent(Intent.ACTION_VIEW);
                            browserIntent.setData(Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.GoogleCamera"));
                            startActivity(browserIntent);
                        }
                    }
                })
                .setNegativeButton("No", null)
                .show();
    }

    private File createImageFile() throws IOException {
        // Create an image file name
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        String imageFileName = "JPEG_" + timeStamp + "_";
        File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);

        if (!storageDir.exists()) {
            storageDir.mkdirs();
        }

        File image = File.createTempFile(
                imageFileName,
                ".jpg",
                storageDir
        );


        currentPhotoPath = image.getAbsolutePath();
        Log.d(TAG, "Image path: " + currentPhotoPath);
        return image;
    }

    private void removeSelectedImage() {
        selectedImage = null;
        imageViewPreview.setImageResource(android.R.drawable.ic_menu_gallery);
        btnRemoveImage.setVisibility(View.GONE);

        isImageRemoved = true;
        Log.d(TAG, "Image removed, flag set: " + isImageRemoved);
    }

    private void saveMessage() {
        String title = editTextTitle.getText().toString().trim();
        String category = editTextCategory.getText().toString().trim();
        String content = editTextContent.getText().toString().trim();

        Log.d(TAG, "Saving message - Title: " + title + ", Content length: " + content.length());
        Log.d(TAG, "Current message ID: " + currentMessage.getId());
        Log.d(TAG, "Selected image is null? " + (selectedImage == null));
        Log.d(TAG, "Remove button visible? " + (btnRemoveImage.getVisibility() == View.VISIBLE));

        if (title.isEmpty()) {
            editTextTitle.setError("Title is required");
            editTextTitle.requestFocus();
            return;
        }

        if (content.isEmpty()) {
            editTextContent.setError("Content is required");
            editTextContent.requestFocus();
            return;
        }

        // Update message object
        currentMessage.setTitle(title);
        currentMessage.setCategory(category.isEmpty() ? "General" : category);
        currentMessage.setContent(content);


        if (isImageRemoved) {
            // User explicitly removed the image
            currentMessage.setImage(null);
            Log.d(TAG, "Image explicitly removed - setting to null");
        } else if (selectedImage != null) {
            // New image selected
            currentMessage.setImage(selectedImage);
            Log.d(TAG, "New image set");
        } else if (currentMessage.getId() > 0) {
            Message existing = databaseHelper.getMessage(currentMessage.getId());
            if (existing != null && existing.getImage() != null) {
                currentMessage.setImage(existing.getImage());
                Log.d(TAG, "Keeping existing image");
            } else {
                currentMessage.setImage(null);
                Log.d(TAG, "No existing image to keep");
            }
        } else {
            // New message, no image
            currentMessage.setImage(null);
            Log.d(TAG, "New message without image");
        }

        // Save to database
        long result;
        if (currentMessage.getId() > 0) {
            // Update existing message
            Log.d(TAG, "Updating existing message ID: " + currentMessage.getId());
            result = databaseHelper.updateMessage(currentMessage);
            Log.d(TAG, "Update result: " + result);

            if (result > 0) {
                Toast.makeText(this, "Message updated successfully", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Failed to update message", Toast.LENGTH_SHORT).show();
            }
        } else {
            Log.d(TAG, "Inserting new message");
            result = databaseHelper.insertMessage(currentMessage);
            Log.d(TAG, "Insert result: " + result);

            if (result != -1) {
                currentMessage.setId((int) result);
                Toast.makeText(this, "Message saved successfully", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Failed to save message", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        setResult(Activity.RESULT_OK);
        finish();
    }

    private void shareMessage() {
        if (currentMessage == null) {
            Toast.makeText(this, "No message to share", Toast.LENGTH_SHORT).show();
            return;
        }
        String title = currentMessage.getTitle();
        String content = currentMessage.getContent();
        String category = currentMessage.getCategory();

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        StringBuilder shareText = new StringBuilder();
        if (title != null) shareText.append(title).append("\n\n");
        if (content != null) shareText.append(content).append("\n\n");
        if (category != null && !category.isEmpty()) {
            shareText.append("Category: ").append(category).append("\n");
        }

        // Add image if exists
        if (currentMessage.getImage() != null) {
            shareIntent.setType("image/*");
            try {
                File tempFile = saveBitmapToTempFile(currentMessage.getImage());
                Uri imageUri = FileProvider.getUriForFile(this,
                        getApplicationContext().getPackageName() + ".provider",
                        tempFile);
                shareIntent.putExtra(Intent.EXTRA_STREAM, imageUri);
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                shareIntent.putExtra(Intent.EXTRA_TEXT, shareText.toString());
            } catch (IOException e) {
                Log.e(TAG, "Error sharing image", e);
                Toast.makeText(this, "Error sharing image", Toast.LENGTH_SHORT).show();
                // Fallback to text only
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, shareText.toString());
            }
        } else {
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, shareText.toString());
        }

        shareIntent.putExtra(Intent.EXTRA_SUBJECT, title != null ? title : "Shared Message");

        startActivity(Intent.createChooser(shareIntent, "Share Message"));
    }
    private File saveBitmapToTempFile(Bitmap bitmap) throws IOException {
        File tempFile = File.createTempFile("share_image_", ".jpg", getCacheDir());
        FileOutputStream fos = new FileOutputStream(tempFile);
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos);
        fos.flush();
        fos.close();
        return tempFile;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        Log.d(TAG, "onActivityResult: requestCode=" + requestCode + ", resultCode=" + resultCode);
        if (requestCode == REQUEST_DRIVE_UPLOAD || requestCode == 3001) {
            driveUploadHelper.handleActivityResult(requestCode, resultCode, data);
        }
        if (resultCode == Activity.RESULT_OK) {
            if (requestCode == REQUEST_IMAGE_PICK && data != null) {
                // Image picked from gallery
                Uri selectedImageUri = data.getData();
                Log.d(TAG, "Image picked from gallery: " + selectedImageUri);
                try {

                    selectedImage = getBitmapFromUri(selectedImageUri);
                    if (selectedImage != null) {
                        imageViewPreview.setImageBitmap(selectedImage);
                        btnRemoveImage.setVisibility(View.VISIBLE);
                        Toast.makeText(this, "Image loaded from gallery", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Failed to load image", Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Failed to load image", e);
                    Toast.makeText(this, "Error loading image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            } else if (requestCode == REQUEST_IMAGE_CAPTURE) {
                // Image captured from camera
                Log.d(TAG, "Image captured from camera, path: " + currentPhotoPath);
                if (currentPhotoPath != null) {
                    File imgFile = new File(currentPhotoPath);
                    if (imgFile.exists()) {
                        selectedImage = loadImageFromFile(imgFile);
                        if (selectedImage != null) {
                            imageViewPreview.setImageBitmap(selectedImage);
                            btnRemoveImage.setVisibility(View.VISIBLE);
                            Toast.makeText(this, "Photo captured successfully", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, "Failed to load captured image", Toast.LENGTH_SHORT).show();
                        }
                    }
                } else if (data != null && data.getExtras() != null) {
                    Bundle extras = data.getExtras();
                    Bitmap imageBitmap = (Bitmap) extras.get("data");
                    if (imageBitmap != null) {
                        selectedImage = imageBitmap;
                        imageViewPreview.setImageBitmap(selectedImage);
                        btnRemoveImage.setVisibility(View.VISIBLE);
                        Toast.makeText(this, "Photo captured (thumbnail)", Toast.LENGTH_SHORT).show();
                    }
                }
            } else if (requestCode == REQUEST_CAMERA_ACTIVITY && data != null) {
                String imagePath = data.getStringExtra("CAPTURED_IMAGE_PATH");
                if (imagePath != null) {
                    Log.d(TAG, "Image captured from CameraX: " + imagePath);
                    selectedImage = loadImageFromFile(new File(imagePath));
                    if (selectedImage != null) {
                        imageViewPreview.setImageBitmap(selectedImage);
                        btnRemoveImage.setVisibility(View.VISIBLE);
                        Toast.makeText(this, "Photo captured successfully", Toast.LENGTH_SHORT).show();
                    }
                }
            }

        }
    }
    private Bitmap getBitmapFromUri(Uri uri) throws IOException {
        InputStream inputStream = getContentResolver().openInputStream(uri);
        if (inputStream == null) {
            return null;
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        byte[] bytes = readBytes(inputStream);
        inputStream.close();

        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);

        options.inSampleSize = calculateInSampleSize(options, 1024, 1024);
        options.inJustDecodeBounds = false;

        // Decode with proper sampling
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
    }
    private byte[] readBytes(InputStream inputStream) throws IOException {
        ByteArrayOutputStream byteBuffer = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int len;
        while ((len = inputStream.read(buffer)) != -1) {
            byteBuffer.write(buffer, 0, len);
        }
        return byteBuffer.toByteArray();
    }

    private int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;
        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;

            while ((halfHeight / inSampleSize) >= reqHeight
                    && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }
    private void loadCapturedImage(String imagePath) {
        try {
            File imgFile = new File(imagePath);
            if (imgFile.exists()) {
                // Load image with proper orientation
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inPreferredConfig = Bitmap.Config.ARGB_8888;

                // get image dimensions without loading full bitmap
                BitmapFactory.Options sizeOptions = new BitmapFactory.Options();
                sizeOptions.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(imagePath, sizeOptions);

                int scale = 1;
                int maxSize = 1024;
                if (sizeOptions.outHeight > maxSize || sizeOptions.outWidth > maxSize) {
                    scale = Math.min(sizeOptions.outHeight / maxSize, sizeOptions.outWidth / maxSize);
                }

                options.inSampleSize = scale;
                selectedImage = BitmapFactory.decodeFile(imagePath, options);

                if (selectedImage != null) {
                    selectedImage = fixImageOrientation(imagePath, selectedImage);
                    imageViewPreview.setImageBitmap(selectedImage);
                    btnRemoveImage.setVisibility(View.VISIBLE);
                    Toast.makeText(this, "Photo captured successfully", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Failed to load captured image", Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading captured image", e);
            Toast.makeText(this, "Error loading image", Toast.LENGTH_SHORT).show();
        }
    }


    private Bitmap loadImageFromFile(File file) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), options);

            options.inSampleSize = calculateInSampleSize(options, 1024, 1024);
            options.inJustDecodeBounds = false;

            Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), options);

            return fixImageOrientation(file.getAbsolutePath(), bitmap);
        } catch (Exception e) {
            Log.e(TAG, "Error loading image from file", e);
            return null;
        }
    }

    private Bitmap fixImageOrientation(String imagePath, Bitmap bitmap) {
        try {
            ExifInterface exif = new ExifInterface(imagePath);
            int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL);

            Matrix matrix = new Matrix();
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    matrix.postRotate(90);
                    break;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    matrix.postRotate(180);
                    break;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    matrix.postRotate(270);
                    break;
                default:
                    return bitmap;
            }

            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(),
                    matrix, true);
        } catch (IOException e) {
            Log.e(TAG, "Error reading image orientation", e);
            return bitmap;
        }
    }
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        Log.d(TAG, "onRequestPermissionsResult: requestCode=" + requestCode);

        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            switch (requestCode) {
                case REQUEST_CAMERA_PERMISSION:
                    Log.d(TAG, "Camera permission granted");
                    startCameraActivity();
                    break;
                case REQUEST_STORAGE_PERMISSION:
                    Log.d(TAG, "Storage permission granted");
                    if (btnGallery.isPressed()) {
                        openGallery();
                    }
                    break;
            }
        } else {
            Toast.makeText(this, "Permission denied", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_create_edit, menu);
        MenuItem deleteItem = menu.findItem(R.id.action_delete);
        MenuItem publishItem = menu.findItem(R.id.action_publish);

        if (currentMessage != null && currentMessage.getId() > 0) {
            deleteItem.setVisible(true);
            publishItem.setVisible(true);
        } else {
            deleteItem.setVisible(false);
            publishItem.setVisible(false);
        }

        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.action_delete) {
            deleteMessage();
            return true;
        } else if (id == R.id.action_publish) {
            publishMessage();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void deleteMessage() {
        new AlertDialog.Builder(this)
                .setTitle("Delete Message")
                .setMessage("Are you sure you want to delete this message?")
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        databaseHelper.deleteMessage(currentMessage.getId());
                        Toast.makeText(CreateEditMessageActivity.this, "Message deleted", Toast.LENGTH_SHORT).show();
                        setResult(Activity.RESULT_OK);
                        finish();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void publishMessage() {

        currentMessage.setPublished(true);
        databaseHelper.updateMessage(currentMessage);
        Toast.makeText(this, "Message marked as published", Toast.LENGTH_SHORT).show();

        Toast.makeText(this, "Social media integration coming soon!", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (selectedImage != null && !selectedImage.isRecycled()) {
            selectedImage.recycle();
            selectedImage = null;
        }
    }
}