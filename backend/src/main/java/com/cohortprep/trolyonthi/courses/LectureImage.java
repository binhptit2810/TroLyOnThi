package com.cohortprep.trolyonthi.courses;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "lecture_images")
public class LectureImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chapter_id", nullable = false)
    private Chapter chapter;

    @Column(name = "content_type", nullable = false, length = 64)
    private String contentType;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "size_bytes", nullable = false)
    private Integer sizeBytes;

    @Lob
    @Column(name = "image_data", columnDefinition = "MEDIUMBLOB")
    private byte[] imageData;

    @Column(name = "object_key", length = 128)
    private String objectKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LectureImage() {
    }

    public LectureImage(Chapter chapter, String contentType, String fileName, byte[] imageData) {
        this.chapter = chapter;
        this.contentType = contentType;
        this.fileName = fileName;
        this.imageData = imageData;
        this.sizeBytes = imageData.length;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Chapter getChapter() {
        return chapter;
    }

    public String getContentType() {
        return contentType;
    }

    public String getFileName() {
        return fileName;
    }

    public Integer getSizeBytes() {
        return sizeBytes;
    }

    public byte[] getImageData() {
        return imageData;
    }

    public String getObjectKey() {
        return objectKey;
    }

    void moveToObject(String key) {
        this.objectKey = java.util.Objects.requireNonNull(key);
        this.imageData = null;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
