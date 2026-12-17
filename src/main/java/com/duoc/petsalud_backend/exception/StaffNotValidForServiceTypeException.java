package com.duoc.petsalud_backend.exception;

public class StaffNotValidForServiceTypeException extends IllegalArgumentException {

    public StaffNotValidForServiceTypeException(String message) {
        super(message);
    }
}
