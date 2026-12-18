package org.example.dto;

import com.google.gson.annotations.SerializedName;

public record Post(
        long id,
        @SerializedName("owner_id") long ownerId,
        @SerializedName("from_id") long fromId,
        /* Unix time */
        long date,
        String text,
        @SerializedName("post_type") String postType,
        Counter likes,
        Counter reposts,
        Counter comments,
        Counter views) {

    public int likesCount() {
        return Counter.valueOf(likes);
    }

    public int repostsCount() {
        return Counter.valueOf(reposts);
    }

    public int commentsCount() {
        return Counter.valueOf(comments);
    }

    /** Лайки + репосты + комментарии. */
    public int activity() {
        return likesCount() + repostsCount() + commentsCount();
    }

    public int textLength() {
        return text == null ? 0 : text.length();
    }
}
