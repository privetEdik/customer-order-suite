package org.example.customerorderservice.controllers;

import lombok.extern.slf4j.Slf4j;
import org.example.customerorderservice.exception.BadRequestException;
import org.example.customerorderservice.exception.ConflictException;
import org.example.customerorderservice.exception.NotFoundException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.sql.SQLException;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalAdvice {

    private static final String MESSAGE_KEY = "message";

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    Map<String, String> nf(NotFoundException e) {
        log.error(e.getMessage(), e);
        return Map.of(MESSAGE_KEY, e.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> cf(ConflictException e) {
        log.error(e.getMessage(), e);
        return Map.of(MESSAGE_KEY, e.getMessage());
    }

    @ExceptionHandler(BadRequestException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> br(BadRequestException e) {
        log.error(e.getMessage(), e);
        return Map.of(MESSAGE_KEY, e.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> dataIntegrity(DataIntegrityViolationException e) {
        log.error(e.getMessage(), e);
        for (Throwable throwable = e; throwable != null; throwable = throwable.getCause()) {
            if (throwable instanceof ConstraintViolationException cve) {
                String constraint = cve.getConstraintName();
                if (constraint != null && constraint.contains("uk_order_business_key")) {
                    return Map.of(MESSAGE_KEY, "Order with the same business key already exists");
                }
                break;
            }
            if (throwable instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                return Map.of(MESSAGE_KEY, "Unique constraint violation");
            }
        }
        return Map.of(MESSAGE_KEY, "Data integrity violation");
    }
}

