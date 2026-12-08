package com.anonfeedback.form;

import org.springframework.stereotype.Component;

import com.anonfeedback.common.ApiException;
import com.anonfeedback.common.ErrorCode;
import com.anonfeedback.support.TokenHasher;

@Component
public class AdminAccess {

    private final FormRepository formRepository;

    public AdminAccess(FormRepository formRepository) {
        this.formRepository = formRepository;
    }

    public Form require(String adminToken) {
        if (adminToken == null || adminToken.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_ADMIN_TOKEN, "Missing or invalid admin token");
        }
        return formRepository.findByAdminTokenHash(TokenHasher.hash(adminToken))
                .orElseThrow(() -> new ApiException(
                        ErrorCode.INVALID_ADMIN_TOKEN, "Missing or invalid admin token"));
    }
}
