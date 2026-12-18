package ru.recipematcher.exception;

import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {
  private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

  @ExceptionHandler(InvalidRequestException.class)
  public ResponseEntity<ApiError> invalidRequest(InvalidRequestException exception) {
    return ResponseEntity.badRequest().body(new ApiError(exception.getMessage(), Map.of()));
  }

  @ExceptionHandler(RecipeNotFoundException.class)
  public ResponseEntity<ApiError> notFound(RecipeNotFoundException exception) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(new ApiError(exception.getMessage(), Map.of()));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiError> validation(MethodArgumentNotValidException exception) {
    Map<String, String> errors = new LinkedHashMap<>();
    exception
        .getBindingResult()
        .getFieldErrors()
        .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
    return ResponseEntity.badRequest().body(new ApiError("Проверьте поля запроса", errors));
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ApiError> constraintViolation(ConstraintViolationException exception) {
    return ResponseEntity.badRequest()
        .body(new ApiError("Идентификаторы должны быть положительными числами", Map.of()));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ApiError> malformedJson(HttpMessageNotReadableException exception) {
    return ResponseEntity.badRequest()
        .body(new ApiError("Не удалось прочитать JSON запроса", Map.of()));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ApiError> dataConflict(DataIntegrityViolationException exception) {
    LOG.warn("Database constraint rejected recipe change", exception);
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ApiError("Изменение нарушает целостность данных", Map.of()));
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<ApiError> unsupportedMediaType(
      HttpMediaTypeNotSupportedException exception) {
    return ResponseEntity.status(exception.getStatusCode())
        .headers(exception.getHeaders())
        .body(new ApiError("Неподдерживаемый тип содержимого запроса", Map.of()));
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<ApiError> unsupportedMethod(
      HttpRequestMethodNotSupportedException exception) {
    return ResponseEntity.status(exception.getStatusCode())
        .headers(exception.getHeaders())
        .body(new ApiError("Метод запроса не поддерживается", Map.of()));
  }

  public record ApiError(String message, Map<String, String> errors) {}

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ApiError> invalidPathVariable(
      MethodArgumentTypeMismatchException exception) {
    return ResponseEntity.badRequest()
        .body(new ApiError("Идентификатор должен быть целым положительным числом", Map.of()));
  }
}
