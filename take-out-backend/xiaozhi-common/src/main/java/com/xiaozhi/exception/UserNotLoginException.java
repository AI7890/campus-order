package com.xiaozhi.exception;

public class UserNotLoginException extends BaseException {

    public UserNotLoginException() {}

    public UserNotLoginException(String msg) {
        super(msg);
    }
}
