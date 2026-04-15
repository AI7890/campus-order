package com.xiaozhi.exception;

/**
 * 套餐启用失败异常
     */
public class SetDishEnableFailedException extends BaseException {

    public SetDishEnableFailedException() {}

    public SetDishEnableFailedException(String msg) {
        super(msg);
    }
}
