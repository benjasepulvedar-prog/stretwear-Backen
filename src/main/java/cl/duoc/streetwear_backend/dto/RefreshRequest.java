package cl.duoc.streetwear_backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshRequest(
        @NotBlank
        @Size(max = 2048)
        @Schema(description = "Refresh token devuelto por login o por la última renovación")
        String refreshToken) {
}
