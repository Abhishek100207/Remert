package com.example.remert;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "user_table")
public class User {
    @PrimaryKey
    public int uid = 1; // We only have one user, so ID is always 1

    public String name;
    public String age;
    public String gender;
    public String mobile;
    public String email;
    public String imageUri; // We will save the image path as a string

    // Constructor
    public User(String name, String age, String gender, String mobile, String email, String imageUri) {
        this.name = name;
        this.age = age;
        this.gender = gender;
        this.mobile = mobile;
        this.email = email;
        this.imageUri = imageUri;
    }
}