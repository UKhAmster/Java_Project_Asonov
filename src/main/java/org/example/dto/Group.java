package org.example.dto;

import com.google.gson.annotations.SerializedName;

public record Group(
        long id,
        String name,
        @SerializedName("screen_name") String screenName,
        /* 0 открытое, 1 закрытое, 2 частное */
        @SerializedName("is_closed") int isClosed,
        String type,
        /* null у заблокированных */
        @SerializedName("members_count") Integer membersCount,
        City city,
        String deactivated) {
}
