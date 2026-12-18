package org.example.dto;

import java.util.List;

public record GroupsResponse(int count, List<Group> items) implements PagedResponse<Group> {
}
