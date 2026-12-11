package com.example.desk2app;

public class Desk2AppException extends RuntimeException {
    public final int status;
    public final String errorCode;

    public Desk2AppException(int status, String errorCode) {
        super("desk2app: " + status + " " + errorCode);
        this.status = status;
        this.errorCode = errorCode;
    }
}
