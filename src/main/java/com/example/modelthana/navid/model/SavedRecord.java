package com.example.modelthana.navid.model;

import java.io.Serializable;

public record SavedRecord(String id, String operation, String subject, String location,
                          String date, String status, String details) implements Serializable {
    private static final long serialVersionUID = 1L;
}
