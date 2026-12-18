package org.example.dto;

import com.google.gson.annotations.SerializedName;

public record UserSearchResult(
        long id,
        @SerializedName("first_name") String firstName,
        @SerializedName("last_name") String lastName,
        City city,
        @SerializedName("is_closed") boolean isClosed,
        @SerializedName("can_access_closed") boolean canAccessClosed,
        String deactivated) {

    public boolean isOpenProfile() {
        return deactivated == null && !isClosed;
    }

    public String fullName() {
        return firstName + " " + lastName;
    }
}
