package org.example.dto;

import java.util.List;

public record WallResponse(int count, List<Post> items) implements PagedResponse<Post> {
}
