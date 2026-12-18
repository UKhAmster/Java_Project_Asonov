package org.example.dto;

import com.google.gson.annotations.SerializedName;

public record Friend(
        long id,
        @SerializedName("first_name") String firstName,
        @SerializedName("last_name") String lastName,
        City city,
        @SerializedName("is_closed") boolean isClosed,
        @SerializedName("can_access_closed") boolean canAccessClosed,
        String deactivated) {

    public boolean isDeactivated() {
        return deactivated != null;
    }

    public boolean isOpenProfile() {
        return !isDeactivated() && !isClosed;
    }
}
