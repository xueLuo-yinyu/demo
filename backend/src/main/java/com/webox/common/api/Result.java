package com.webox.common.api;

public class Result<T> {
    private String code;
    private boolean success;
    private String msg;
    private T data;

    public Result() {
    }

    public Result(String code, boolean success, String msg, T data) {
        this.code = code;
        this.success = success;
        this.msg = msg;
        this.data = data;
    }

    public static <T> Result<T> success(T data) {
        return new Result<>("10000", true, "success", data);
    }

    public static <T> Result<T> success() {
        return success(null);
    }

    public static <T> Result<T> failed(String code, String msg) {
        return new Result<>(code, false, msg, null);
    }

    public static <T> Result<T> failed(String code, String msg, T data) {
        return new Result<>(code, false, msg, data);
    }

    public static <T> Result<T> failed(String msg) {
        return new Result<>("-1", false, msg, null);
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }
}
