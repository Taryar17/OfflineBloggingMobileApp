package uk.wlv.offlinebloggingapp.database;

import android.annotation.SuppressLint;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import uk.wlv.offlinebloggingapp.Message;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "offlineBlogging.db";
    private static final int DATABASE_VERSION = 2;

    // Table Name
    public static final String TABLE_MESSAGES = "messages";

    // Messages Table Columns
    public static final String COLUMN_ID = "_id";
    public static final String COLUMN_TITLE = "title";
    public static final String COLUMN_CONTENT = "content";
    public static final String COLUMN_CATEGORY = "category";
    public static final String COLUMN_IMAGE = "image";
    public static final String COLUMN_CREATED_AT = "created_at";
    public static final String COLUMN_UPDATED_AT = "updated_at";
    public static final String COLUMN_IS_PUBLISHED = "is_published";
    public static final String COLUMN_PLATFORM = "platform";

    private static final String CREATE_MESSAGES_TABLE =
            "CREATE TABLE " + TABLE_MESSAGES + "(" +
                    COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT," +
                    COLUMN_TITLE + " TEXT," +
                    COLUMN_CONTENT + " TEXT," +
                    COLUMN_CATEGORY + " TEXT," +
                    COLUMN_IMAGE + " BLOB," +
                    COLUMN_CREATED_AT + " DATETIME DEFAULT CURRENT_TIMESTAMP," +
                    COLUMN_UPDATED_AT + " DATETIME DEFAULT CURRENT_TIMESTAMP," +
                    COLUMN_IS_PUBLISHED + " INTEGER DEFAULT 0," +
                    COLUMN_PLATFORM + " TEXT" +
                    ");";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }


    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(CREATE_MESSAGES_TABLE);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_MESSAGES);
        onCreate(db);
    }

    // Insert a new message
    public long insertMessage(Message message) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();

        values.put(COLUMN_TITLE, message.getTitle());
        values.put(COLUMN_CONTENT, message.getContent());
        values.put(COLUMN_CATEGORY, message.getCategory());
        values.put(COLUMN_IS_PUBLISHED, message.isPublished() ? 1 : 0);
        values.put(COLUMN_PLATFORM, message.getPlatform());

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        String currentTime = sdf.format(new Date());

        values.put(COLUMN_CREATED_AT, currentTime);
        values.put(COLUMN_UPDATED_AT, currentTime);


        if (message.getImage() != null) {
            Log.d("DatabaseHelper", "Inserting message with image");
            byte[] imageBytes = getBitmapAsByteArray(message.getImage());
            if (imageBytes != null) {
                values.put(COLUMN_IMAGE, imageBytes);
                Log.d("DatabaseHelper", "Image bytes length: " + imageBytes.length);
            } else {
                Log.d("DatabaseHelper", "Image bytes are null");
                values.putNull(COLUMN_IMAGE);
            }
        } else {
            Log.d("DatabaseHelper", "Inserting message without image");
            values.putNull(COLUMN_IMAGE);
        }

        long id = db.insert(TABLE_MESSAGES, null, values);
        db.close();
        Log.d("DatabaseHelper", "Message inserted with ID: " + id);
        return id;
    }

    // Get a single message by ID
    @SuppressLint("Range")
    public Message getMessage(long id) {
        Log.d("DatabaseHelper", "Getting message with ID: " + id);
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_MESSAGES,
                new String[]{
                        COLUMN_ID,
                        COLUMN_TITLE,
                        COLUMN_CONTENT,
                        COLUMN_CATEGORY,
                        COLUMN_IMAGE,
                        COLUMN_CREATED_AT,
                        COLUMN_UPDATED_AT,
                        COLUMN_IS_PUBLISHED,
                        COLUMN_PLATFORM
                },
                COLUMN_ID + "=?",
                new String[]{String.valueOf(id)},
                null, null, null, null);

        if (cursor == null || !cursor.moveToFirst()) {
            return null;
        }

        Message message = new Message();
        message.setId(cursor.getInt(cursor.getColumnIndex(COLUMN_ID)));
        message.setTitle(cursor.getString(cursor.getColumnIndex(COLUMN_TITLE)));
        message.setContent(cursor.getString(cursor.getColumnIndex(COLUMN_CONTENT)));
        message.setCategory(cursor.getString(cursor.getColumnIndex(COLUMN_CATEGORY)));


        byte[] imageBytes = cursor.getBlob(cursor.getColumnIndex(COLUMN_IMAGE));
        if (imageBytes != null) {
            Bitmap image = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
            message.setImage(image);
        }

        message.setCreatedAt(cursor.getString(cursor.getColumnIndex(COLUMN_CREATED_AT)));
        message.setUpdatedAt(cursor.getString(cursor.getColumnIndex(COLUMN_UPDATED_AT)));
        message.setPublished(cursor.getInt(cursor.getColumnIndex(COLUMN_IS_PUBLISHED)) == 1);
        message.setPlatform(cursor.getString(cursor.getColumnIndex(COLUMN_PLATFORM)));

        cursor.close();
        db.close();
        return message;
    }

    // Get all messages
    @SuppressLint("Range")
    public List<Message> getAllMessages() {
        List<Message> messages = new ArrayList<>();
        String selectQuery = "SELECT * FROM " + TABLE_MESSAGES + " ORDER BY " + COLUMN_CREATED_AT + " DESC";

        SQLiteDatabase db = this.getWritableDatabase();
        Cursor cursor = db.rawQuery(selectQuery, null);

        if (cursor.moveToFirst()) {
            do {
                Message message = new Message();
                message.setId(cursor.getInt(cursor.getColumnIndex(COLUMN_ID)));
                message.setTitle(cursor.getString(cursor.getColumnIndex(COLUMN_TITLE)));
                message.setContent(cursor.getString(cursor.getColumnIndex(COLUMN_CONTENT)));
                message.setCategory(cursor.getString(cursor.getColumnIndex(COLUMN_CATEGORY)));

                byte[] imageBytes = cursor.getBlob(cursor.getColumnIndex(COLUMN_IMAGE));
                if (imageBytes != null) {
                    Bitmap image = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
                    message.setImage(image);
                }

                message.setCreatedAt(cursor.getString(cursor.getColumnIndex(COLUMN_CREATED_AT)));
                message.setUpdatedAt(cursor.getString(cursor.getColumnIndex(COLUMN_UPDATED_AT)));
                message.setPublished(cursor.getInt(cursor.getColumnIndex(COLUMN_IS_PUBLISHED)) == 1);
                message.setPlatform(cursor.getString(cursor.getColumnIndex(COLUMN_PLATFORM)));

                messages.add(message);
            } while (cursor.moveToNext());
        }

        cursor.close();
        db.close();
        return messages;
    }

    // Search messages by text (title or content)
    @SuppressLint("Range")
    public List<Message> searchMessages(String searchText) {
        List<Message> messages = new ArrayList<>();

        if (searchText == null || searchText.trim().isEmpty()) {
            return messages;
        }

        SQLiteDatabase db = this.getReadableDatabase();

        String query = "SELECT * FROM " + TABLE_MESSAGES +
                " WHERE " + COLUMN_TITLE + " LIKE ? OR " + COLUMN_CONTENT + " LIKE ?" +
                " ORDER BY " + COLUMN_CREATED_AT + " DESC";

        String searchPattern = "%" + searchText + "%";
        Cursor cursor = db.rawQuery(query, new String[]{searchPattern, searchPattern});

        Log.d("DatabaseHelper", "Search query: " + searchText + ", pattern: " + searchPattern);
        Log.d("DatabaseHelper", "Search results count from cursor: " + cursor.getCount());

        if (cursor.moveToFirst()) {
            do {
                Message message = new Message();
                message.setId(cursor.getInt(cursor.getColumnIndex(COLUMN_ID)));
                message.setTitle(cursor.getString(cursor.getColumnIndex(COLUMN_TITLE)));
                message.setContent(cursor.getString(cursor.getColumnIndex(COLUMN_CONTENT)));
                message.setCategory(cursor.getString(cursor.getColumnIndex(COLUMN_CATEGORY)));

                byte[] imageBytes = cursor.getBlob(cursor.getColumnIndex(COLUMN_IMAGE));
                if (imageBytes != null) {
                    Bitmap image = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
                    message.setImage(image);
                }

                message.setCreatedAt(cursor.getString(cursor.getColumnIndex(COLUMN_CREATED_AT)));
                message.setUpdatedAt(cursor.getString(cursor.getColumnIndex(COLUMN_UPDATED_AT)));
                message.setPublished(cursor.getInt(cursor.getColumnIndex(COLUMN_IS_PUBLISHED)) == 1);
                message.setPlatform(cursor.getString(cursor.getColumnIndex(COLUMN_PLATFORM)));

                messages.add(message);
            } while (cursor.moveToNext());
        }

        cursor.close();
        db.close();
        return messages;
    }

    // Update a message
    public int updateMessage(Message message) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();

        values.put(COLUMN_TITLE, message.getTitle());
        values.put(COLUMN_CONTENT, message.getContent());
        values.put(COLUMN_CATEGORY, message.getCategory());
        values.put(COLUMN_UPDATED_AT, "CURRENT_TIMESTAMP");
        values.put(COLUMN_IS_PUBLISHED, message.isPublished() ? 1 : 0);
        values.put(COLUMN_PLATFORM, message.getPlatform());

        if (message.getImage() != null) {
            byte[] imageBytes = getBitmapAsByteArray(message.getImage());
            values.put(COLUMN_IMAGE, imageBytes);
            Log.d("DatabaseHelper", "Updating with new image");
        } else {
            values.putNull(COLUMN_IMAGE);
            Log.d("DatabaseHelper", "Setting image to null");
        }

        int rowsAffected = db.update(TABLE_MESSAGES, values, COLUMN_ID + " = ?",
                new String[]{String.valueOf(message.getId())});
        db.close();
        return rowsAffected;
    }


    // Delete a single message
    public void deleteMessage(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_MESSAGES, COLUMN_ID + " = ?", new String[]{String.valueOf(id)});
        db.close();
    }

    // Delete multiple messages
    public void deleteMultipleMessages(List<Long> messageIds) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.beginTransaction();
        try {
            for (long id : messageIds) {
                db.delete(TABLE_MESSAGES, COLUMN_ID + " = ?", new String[]{String.valueOf(id)});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
            db.close();
        }
    }

    // Get message count
    public int getMessagesCount() {
        String countQuery = "SELECT * FROM " + TABLE_MESSAGES;
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery(countQuery, null);
        int count = cursor.getCount();
        cursor.close();
        db.close();
        return count;
    }

    // Helper method to convert Bitmap to byte array
    private byte[] getBitmapAsByteArray(Bitmap bitmap) {
        if (bitmap == null) {
            Log.d("DatabaseHelper", "Bitmap is null, returning null");
            return null;
        }

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();


        Bitmap.CompressFormat format = Bitmap.CompressFormat.JPEG;
        int quality = 80;

        boolean success = bitmap.compress(format, quality, outputStream);

        if (success) {
            byte[] bytes = outputStream.toByteArray();
            Log.d("DatabaseHelper", "Bitmap compressed successfully, size: " + bytes.length + " bytes");
            return bytes;
        } else {
            Log.e("DatabaseHelper", "Failed to compress bitmap");
            return null;
        }
    }
}