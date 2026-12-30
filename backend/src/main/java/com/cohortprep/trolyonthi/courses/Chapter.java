package com.cohortprep.trolyonthi.courses;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@org.hibernate.annotations.SQLRestriction("deleted_at is null")
@Table(name = "chapters")
public class Chapter {
    @jakarta.persistence.Version
    private long version;
    private boolean autoSaved;

    public long getVersion() { return version; }
    public boolean isAutoSaved() { return autoSaved; }
    public void setAutoSaved(boolean value) { autoSaved = value; }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private CourseSession session;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "position", nullable = false)
    private Integer position;

    @Column(name = "lecture_content", columnDefinition = "MEDIUMTEXT")
    private String lectureContent;

    @Column(name = "lecture_updated_at")
    private Instant lectureUpdatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Chapter() {
    }

    public Chapter(Course course, CourseSession session, String name, Integer position) {
        this.course = course;
        this.session = session;
        this.name = name;
        this.position = position;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Course getCourse() {
        return course;
    }

    public CourseSession getSession() { return session; }

    public void moveTo(CourseSession session) { this.session = session; }

    public String getName() {
        return name;
    }

    public void rename(String newName) {
        this.name = newName;
    }

    public Integer getPosition() {
        return position;
    }

    public String getLectureContent() {
        return lectureContent;
    }

    public Instant getLectureUpdatedAt() {
        return lectureUpdatedAt;
    }

    public boolean hasLectureContent() {
        return LectureHtmlSanitizer.hasMeaningfulContent(lectureContent);
    }

    public int getLectureCharCount() {
        return LectureHtmlSanitizer.extractPlainText(lectureContent).length();
    }

    public void updateLectureContent(String rawContent) {
        String sanitized = LectureHtmlSanitizer.sanitize(rawContent);
        if (sanitized == null) {
            this.lectureContent = null;
            this.lectureUpdatedAt = null;
        } else {
            this.lectureContent = sanitized;
            this.lectureUpdatedAt = Instant.now();
        }
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
