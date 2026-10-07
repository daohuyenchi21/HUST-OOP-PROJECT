package com.smartexam.web;

public final class WebException extends RuntimeException {
    private final int status;
    public WebException(int status,String message){super(message);this.status=status;}
    public int status(){return status;}
}
