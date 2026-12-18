package org.example.dto;

import com.google.gson.annotations.SerializedName;

public record User(
        long id,
        @SerializedName("first_name") String firstName,
        @SerializedName("last_name") String lastName,
        @SerializedName("photo_200") String photo200,
        City city,
        @SerializedName("is_closed") boolean isClosed,
        @SerializedName("can_access_closed") boolean canAccessClosed,
        String deactivated) {

    public String fullName() {
        return firstName + " " + lastName;
    }
}
