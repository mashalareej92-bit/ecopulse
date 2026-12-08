package com.ecopulse.reports;

/** The uploaded photo is not a JPEG or PNG (checked by its bytes). GlobalExceptionHandler maps it to 415. */
public class UnsupportedFileTypeException extends RuntimeException {

    public UnsupportedFileTypeException() {
        super("Photo must be a JPEG or PNG image");
    }
}
