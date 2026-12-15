package com.taskflow;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestControllerAdvice public class ApiErrors {
 @ExceptionHandler(MethodArgumentNotValidException.class) ResponseEntity<?> badRequest(MethodArgumentNotValidException ex){return ResponseEntity.badRequest().body(Map.of("error","Invalid input"));}
}
