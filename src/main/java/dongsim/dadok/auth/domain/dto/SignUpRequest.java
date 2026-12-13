package dongsim.dadok.auth.domain.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;
import java.time.LocalTime;

// 요청: { "ID", "email", "password", "name", "birthdate": "yyyy-MM-dd", "goal_time": "HH:mm" }
public record SignUpRequest(
        @Schema(description = "사용자 아이디", example = "reader01", requiredMode = Schema.RequiredMode.REQUIRED)
        @JsonProperty("ID") @JsonAlias("userId")
        @NotBlank String userId,

        @Schema(description = "이메일", example = "test@test.com", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank @Email String email,

        @Schema(description = "비밀번호 (8자 이상, 영문, 숫자, 특수문자 포함)", example = "Password123!", requiredMode = Schema.RequiredMode.REQUIRED)
        @JsonProperty("password") @JsonAlias("passward")
        @NotBlank
        @Pattern(
                regexp = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[@$!%*#?&])[A-Za-z\\d@$!%*#?&]{8,}$",
                message = "비밀번호는 8자 이상, 영문, 숫자, 특수문자를 각각 최소 1개 이상 포함해야 합니다."
        )
        String password,

        @Schema(description = "이름", example = "홍길동", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank String name,

        @Schema(description = "생년월일 (yyyy-MM-dd)", example = "1995-05-05", requiredMode = Schema.RequiredMode.REQUIRED)
        @JsonProperty("birthdate") @JsonAlias("birthDate")
        @NotNull LocalDate birthDate,

        @Schema(description = "목표 독서 시간 (HH:mm)", example = "00:30", requiredMode = Schema.RequiredMode.REQUIRED)
        @JsonProperty("goal_time")
        @NotNull LocalTime goalTime
) {
    // 목표 독서 시간 (초)
    public Integer defaultTimerTime() {
        return goalTime.toSecondOfDay();
    }
}

