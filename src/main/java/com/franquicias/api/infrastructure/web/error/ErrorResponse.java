package com.franquicias.api.infrastructure.web.error;

import java.time.Instant;
import java.util.List;

public record ErrorResponse(Instant timestamp, int status, String error, String message,
                            String path, List<String> details) {
}
