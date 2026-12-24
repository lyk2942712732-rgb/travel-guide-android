package com.travelguide.app.model;

public class User {
    public long id;
    public String username;
    public String passwordHash;
    public String salt;
    public String nickname;
    public String avatarPath;
    public String bio;
    public long createdAt;

    public User() {
    }

    public User(long id, String username, String nickname, String avatarPath, String bio, long createdAt) {
        this.id = id;
        this.username = username;
        this.nickname = nickname;
        this.avatarPath = avatarPath;
        this.bio = bio;
        this.createdAt = createdAt;
    }
}
