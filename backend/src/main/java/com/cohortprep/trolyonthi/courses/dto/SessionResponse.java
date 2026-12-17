package com.cohortprep.trolyonthi.courses.dto;

import com.cohortprep.trolyonthi.courses.CourseSession;

public record SessionResponse(Long id, String name) {
    public static SessionResponse from(CourseSession session) {
        return new SessionResponse(session.getId(), session.getName());
    }
}
