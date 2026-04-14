package com.melanin.model.dto;

import lombok.Data;

@Data
public class PasswordUpdateRequest {
    private String userAccount;
    private String newPassword;
}
