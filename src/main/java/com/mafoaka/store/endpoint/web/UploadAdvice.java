package com.mafoaka.store.endpoint.web;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@ControllerAdvice(basePackages = "com.mafoaka.store.endpoint.web")
class UploadAdvice {
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    String tooBig() { return "redirect:/products/new?toolarge"; }
}
