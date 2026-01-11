package uk.wlv.offlinebloggingapp;

import android.graphics.Bitmap;

public class Message {
    private int id;
    private String title;
    private String content;
    private String category;
    private Bitmap image;
    private String createdAt;
    private String updatedAt;
    private boolean isPublished;
    private String platform;

    // Default constructor
    public Message() {
    }

    // Constructor
    public Message(String title, String content, String category, Bitmap image,
                   boolean isPublished, String platform) {
        this.title = title;
        this.content = content;
        this.category = category;
        this.image = image;
        this.isPublished = isPublished;
        this.platform = platform;
    }

    // Getters and Setters
    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public Bitmap getImage() {
        return image;
    }

    public void setImage(Bitmap image) {
        this.image = image;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }

    public boolean isPublished() {
        return isPublished;
    }

    public void setPublished(boolean published) {
        isPublished = published;
    }

    public String getPlatform() {
        return platform;
    }

    public void setPlatform(String platform) {
        this.platform = platform;
    }
}