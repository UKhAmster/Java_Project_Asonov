package org.example.dto;

import java.util.List;

public record FriendsResponse(int count, List<Friend> items) implements PagedResponse<Friend> {
}
