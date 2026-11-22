package com.mafoaka.store;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@ControllerAdvice
class UploadAdvice {
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    String tooBig() { return "redirect:/products/new?toolarge"; }
}
