package org.example.client;

/**
 * Ответ VK с {@code error}.
 *
 * @see <a href="https://dev.vk.com/ru/reference/errors">Коды ошибок</a>
 */
public class VkApiException extends VkClientException {

    public static final int AUTHORIZATION_FAILED = 5;
    public static final int TOO_MANY_REQUESTS = 6;
    public static final int FLOOD_CONTROL = 9;
    public static final int INTERNAL_SERVER_ERROR = 10;
    public static final int ACCESS_DENIED = 15;
    public static final int USER_DEACTIVATED = 18;
    public static final int PRIVATE_PROFILE = 30;
    public static final int GROUPS_LIST_PRIVATE = 260;

    private final int errorCode;

    public VkApiException(String method, int errorCode, String errorMessage) {
        super("VK API Error [" + errorCode + "] in " + method + ": " + errorMessage);
        this.errorCode = errorCode;
    }

    public int errorCode() {
        return errorCode;
    }

    /** Данные скрыты приватностью или страница удалена. */
    public boolean isAccessError() {
        return errorCode == ACCESS_DENIED
                || errorCode == USER_DEACTIVATED
                || errorCode == PRIVATE_PROFILE
                || errorCode == GROUPS_LIST_PRIVATE;
    }

    /** Временная ошибка, можно повторить. */
    public boolean isTransient() {
        return errorCode == TOO_MANY_REQUESTS
                || errorCode == FLOOD_CONTROL
                || errorCode == INTERNAL_SERVER_ERROR;
    }
}
