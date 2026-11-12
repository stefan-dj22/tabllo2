package rs.tabllo.api;

import java.util.Map;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import rs.tabllo.application.TaskConflict;
import rs.tabllo.domain.DomainException;

@RestControllerAdvice
public class ApiErrors {
  @ExceptionHandler(DomainException.class)
  ResponseEntity<?> domain(DomainException ex) {
    return ResponseEntity.status(ex.status()).body(Map.of("message", ex.getMessage()));
  }

  @ExceptionHandler(TaskConflict.class)
  ResponseEntity<?> conflict(TaskConflict ex) {
    return ResponseEntity.status(409)
        .body(Map.of("message", ex.getMessage(), "current", ex.current()));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<?> duplicate(DataIntegrityViolationException ex) {
    LoggerFactory.getLogger(ApiErrors.class).debug("Constraint rejected change", ex);
    return ResponseEntity.status(409)
        .body(Map.of("message", "Podaci su već izmenjeni ili poziv već postoji. Osvežite prikaz."));
  }

  @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
  ResponseEntity<?> invalid(Exception ex) {
    return ResponseEntity.badRequest()
        .body(Map.of("message", "Proverite obavezna polja i unete vrednosti."));
  }
}
