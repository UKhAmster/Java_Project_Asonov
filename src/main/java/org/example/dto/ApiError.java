package org.example.dto;

import com.google.gson.annotations.SerializedName;

/** Не {@code Error}, чтобы не путать с {@link java.lang.Error}. */
public record ApiError(
        @SerializedName("error_code") int errorCode,
        @SerializedName("error_msg") String errorMsg) {
}
