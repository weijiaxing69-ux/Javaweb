package cn.edu.bjfu.senzhi.modules.fieldwork.service;

public class FieldworkException extends cn.edu.bjfu.senzhi.common.api.ApiException {
    public FieldworkException(int status, String message) { super(status,message); }
    public static FieldworkException bad(String message) { return new FieldworkException(400, message); }
    public static FieldworkException conflict(String message) { return new FieldworkException(409, message); }
}
