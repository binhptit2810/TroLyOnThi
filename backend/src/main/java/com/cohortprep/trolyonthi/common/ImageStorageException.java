package com.cohortprep.trolyonthi.common;

public class ImageStorageException extends RuntimeException {
    public ImageStorageException() {
        super("Không thể truy cập kho ảnh bài giảng. Vui lòng thử lại sau.");
    }
}
