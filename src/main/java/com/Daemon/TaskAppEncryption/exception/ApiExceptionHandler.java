package com.Daemon.TaskAppEncryption.exception;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.ConcurrencyFailureException;
import java.util.Map;
@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<Map<String,String>> status(ResponseStatusException e) { return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",e.getReason()==null?"Request rejected":e.getReason())); }
    @ExceptionHandler(MethodArgumentNotValidException.class) public ResponseEntity<Map<String,String>> invalid(MethodArgumentNotValidException e) { return ResponseEntity.badRequest().body(Map.of("error","Invalid request fields")); }
    @ExceptionHandler(HttpMessageNotReadableException.class) public ResponseEntity<Map<String,String>> malformed(HttpMessageNotReadableException e) { return ResponseEntity.badRequest().body(Map.of("error","Malformed JSON")); }
    @ExceptionHandler({DataIntegrityViolationException.class,ConcurrencyFailureException.class}) public ResponseEntity<Map<String,String>> conflict(Exception e) { return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error","Data conflict; refresh and retry")); }
}
