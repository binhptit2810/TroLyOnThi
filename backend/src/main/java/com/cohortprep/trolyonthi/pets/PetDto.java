package com.cohortprep.trolyonthi.pets;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public final class PetDto {
    private PetDto() {}

    public record Settings(
            @NotBlank @Size(max = 20) @Pattern(regexp = "[^\\p{Cc}\\p{Cf}]+") String name,
            @NotNull @Pattern(regexp = "bird|cat|dog|rabbit|bear") String species,
            @NotNull @Pattern(regexp = "blue|mint|orange|purple|pink") String coat,
            @NotNull @Pattern(regexp = "glasses|bow|hat|none") String accessory,
            @NotNull @Pattern(regexp = "top|bottom|left|right") String edge,
            @NotNull @Min(0) @Max(100) Integer percent,
            @NotNull Boolean visible) {}

    public record Profile(boolean onboarding, Settings pet) {}

    public record Turn(@NotBlank @Size(max = 1000) String question,
                       @NotBlank @Size(max = 4000) String answer) {}

    public record Chat(@NotBlank @Size(max = 64) String model,
                       @NotBlank @Size(max = 1000) String question,
                       @Positive Long courseId, @Positive Long chapterId,
                       @NotNull @Size(max = 3) List<@NotNull @Valid Turn> history,
                       @Positive Long studyCourseId, String consentVersion) {
        public Chat(String model, String question, Long courseId, Long chapterId, List<Turn> history, Long studyCourseId) {
            this(model, question, courseId, chapterId, history, studyCourseId, null);
        }
    }

    public record StudyLink(Long courseId, Long chapterId, String title, String detail) {}

    public record StudyCourse(Long id, String name) {}

    public record Reply(String answer, List<StudyLink> links, StudyCourse studyCourse) {}
}
