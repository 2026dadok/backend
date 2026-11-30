package dongsim.dadok.library.shared.domain.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record AiReflectionResponse(
        Long reflectionId,
        String content,
        @JsonProperty("new_achievements") List<String> newAchievements
) {
}
