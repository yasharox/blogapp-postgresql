
package com.yash0x.blogapp.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.ModelAndView;

import java.util.HashMap;
import java.util.Map;

@ControllerAdvice  // tells Spring: This class provides common functionality to multiple controllers.
public class GlobalExceptionHandler {

    // Handle validation errors.
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseBody
    public ResponseEntity<Map<String, String>> handleValidationErrors(
            MethodArgumentNotValidException ex) {

        Map<String, String> errors = new HashMap<>();

        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.put(error.getField(), error.getDefaultMessage()));

        return ResponseEntity.badRequest().body(errors);
    }

    // Handle resources that do not exist.
    @ExceptionHandler(ResourceNotFoundException.class)
    public ModelAndView handleResourceNotFound(
            ResourceNotFoundException exception) {

        ModelAndView modelAndView = new ModelAndView("error");

        modelAndView.addObject("message", exception.getMessage());

        modelAndView.setStatus(HttpStatus.NOT_FOUND);

        return modelAndView;
    }

    // Handle invalid input and duplicate email requests.
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseBody
    public ResponseEntity<Map<String, String>> handleBadRequest(
            IllegalArgumentException ex) {

        Map<String, String> error = new HashMap<>();
        error.put("error", ex.getMessage());

        return ResponseEntity.badRequest().body(error);
    }

    // Handle database constraint conflicts.
    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseBody
    public ResponseEntity<Map<String, String>> handleDatabaseConflict(
            DataIntegrityViolationException ex) {

        Map<String, String> error = new HashMap<>();
        error.put("error",
                "Operation conflicts with existing database records.");

        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    // Handle malformed JSON or unreadable request bodies.
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseBody
    public ResponseEntity<Map<String, String>> handleInvalidRequest(
            HttpMessageNotReadableException ex) {

        Map<String, String> error = new HashMap<>();
        error.put("error", "Invalid or malformed request body.");

        return ResponseEntity.badRequest().body(error);
    }
}
