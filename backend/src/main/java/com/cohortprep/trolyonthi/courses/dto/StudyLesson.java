package com.cohortprep.trolyonthi.courses.dto;

/** Internal projection for reading saved material. Never returned by the chat controller. */
public record StudyLesson(String sessionName, String chapterName, String content) {}
