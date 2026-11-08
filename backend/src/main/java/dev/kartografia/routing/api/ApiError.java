package dev.kartografia.routing.api;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Error body. `code` is stable and meant for programs; `message` is English text for people reading logs.")
public record ApiError(int status, String code, String message) {
}
