package com.cohortprep.trolyonthi.courses;

import java.time.Duration;
import java.time.Instant;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
public class LectureImageCleanup {
    private final LectureImageRepository images;

    public LectureImageCleanup(LectureImageRepository images) {
        this.images = images;
    }

    @Scheduled(cron = "0 15 3 * * *", zone = "Asia/Ho_Chi_Minh")
    public void removeAbandonedImages() {
        images.deleteUnusedBefore(Instant.now().minus(Duration.ofDays(7)));
    }
}
